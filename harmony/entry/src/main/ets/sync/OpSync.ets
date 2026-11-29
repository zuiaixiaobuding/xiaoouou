import { AppDb } from '../data/Db';
import {
  FieldMap, Op, OP_CHILD, OP_DELETED, SyncMeta, childKey, newSyncId
} from '../model/Models';

/**
 * 字段级 op 同步（鸿蒙版，与 Android v2.4.x 同一套模型，JSON 格式互通）。
 *
 * - 本地写入照旧进业务表；`OpReconciler` 比对基线生成 op；
 * - 对端 op 按 (lamport, deviceId) 做字段级 LWW；
 * - 删除是 tombstone（field=__deleted），列表按 deleted=0 过滤；
 * - 媒体只同步文件名，路径各端自己算。
 */

interface TableSpec {
  entity: string;
  table: string;
  syncCols: string[];
  intCols: string[];
  floatCols: string[];
  /** 媒体列（本机路径）与其同步字段（文件名） */
  mediaCol: string | null;
  mediaField: string | null;
}

const SPECS: TableSpec[] = [
  {
    entity: 'feeding', table: 'feedings',
    syncCols: ['timestamp', 'type', 'amountMl', 'leftDurationSec', 'rightDurationSec',
      'startTime', 'endTime', 'lastSwitchAt', 'pausedAt', 'elapsedSec', 'milkType'],
    intCols: ['timestamp', 'amountMl', 'leftDurationSec', 'rightDurationSec',
      'startTime', 'endTime', 'lastSwitchAt', 'pausedAt', 'elapsedSec'],
    floatCols: [], mediaCol: null, mediaField: null
  },
  {
    entity: 'sleep', table: 'sleep_records',
    syncCols: ['timestamp', 'durationMinutes', 'startTime', 'endTime', 'note'],
    intCols: ['timestamp', 'durationMinutes', 'startTime', 'endTime'],
    floatCols: [], mediaCol: null, mediaField: null
  },
  {
    entity: 'diaper', table: 'diaper_records',
    syncCols: ['timestamp', 'type', 'stoolColor', 'stoolAmount', 'stoolConsistency'],
    intCols: ['timestamp'], floatCols: [],
    mediaCol: 'photoPath', mediaField: 'photoName'
  },
  {
    entity: 'weight', table: 'weights',
    syncCols: ['timestamp', 'weightKg', 'heightCm'],
    intCols: ['timestamp'], floatCols: ['weightKg', 'heightCm'],
    mediaCol: null, mediaField: null
  },
  {
    entity: 'diary', table: 'diary_entries',
    syncCols: ['timestamp', 'textContent', 'isMilestone'],
    intCols: ['timestamp', 'isMilestone'], floatCols: [],
    mediaCol: 'mediaPaths', mediaField: 'mediaNames'
  },
  {
    entity: 'reminder', table: 'reminder_items',
    syncCols: ['type', 'title', 'dueDate', 'status', 'sourceNote', 'advanceMinutes'],
    intCols: ['dueDate', 'advanceMinutes'], floatCols: [],
    mediaCol: null, mediaField: null
  },
  {
    entity: 'health', table: 'health_records',
    syncCols: ['timestamp', 'type', 'value', 'note'],
    intCols: ['timestamp'], floatCols: ['value'],
    mediaCol: null, mediaField: null
  }
];

function specOf(entity: string): TableSpec | null {
  for (const s of SPECS) {
    if (s.entity === entity) {
      return s;
    }
  }
  return null;
}

function encode(v: string | number | null): string | null {
  if (v === null) {
    return null;
  }
  if (typeof v === 'number') {
    return `${v}`;
  }
  // 字符串带引号存储，便于和数字区分（与 Android 端一致）
  return JSON.stringify(v);
}

function decode(raw: string | null): string | number | null {
  if (raw === null) {
    return null;
  }
  try {
    const v = JSON.parse(raw) as string | number;
    return v;
  } catch (e) {
    return raw;
  }
}

function fileNameOf(path: string): string {
  const parts = path.split('/');
  return parts.length > 0 ? parts[parts.length - 1] : path;
}

/** Lamport 时钟 + 设备身份（单行 sync_meta）。 */
export class OpClock {
  private db: AppDb;

  constructor(db: AppDb) {
    this.db = db;
  }

  async meta(): Promise<SyncMeta> {
    const rows = await this.db.rows('SELECT id, lamport, deviceId FROM sync_meta WHERE id = 1');
    if (rows.length === 0) {
      await this.db.exec('INSERT OR IGNORE INTO sync_meta (id, lamport, deviceId) VALUES (1, 0, ?)',
        [newSyncId()]);
      return { id: 1, lamport: 0, deviceId: newSyncId() };
    }
    const m: SyncMeta = {
      id: rows[0]['id'] as number,
      lamport: rows[0]['lamport'] as number,
      deviceId: rows[0]['deviceId'] as string
    };
    if (m.deviceId === '') {
      m.deviceId = newSyncId();
      await this.db.exec('UPDATE sync_meta SET deviceId = ? WHERE id = 1', [m.deviceId]);
    }
    return m;
  }

  async deviceId(): Promise<string> {
    return (await this.meta()).deviceId;
  }

  async current(): Promise<number> {
    return (await this.meta()).lamport;
  }

  async reserve(n: number): Promise<number> {
    const m = await this.meta();
    const first = m.lamport + 1;
    await this.db.exec('UPDATE sync_meta SET lamport = ? WHERE id = 1', [m.lamport + Math.max(1, n)]);
    return first;
  }

  async observe(lamport: number): Promise<void> {
    const m = await this.meta();
    if (lamport > m.lamport) {
      await this.db.exec('UPDATE sync_meta SET lamport = ? WHERE id = 1', [lamport]);
    }
  }
}

interface Snapshot {
  syncId: string;
  childKey: string;
  deleted: number;
  fields: FieldMap;
}

/** 把本地变更录成 op。启动、同步前后各跑一次即可（漏跑下次也会补上）。 */
export class OpReconciler {
  private db: AppDb;
  private clock: OpClock;

  constructor(db: AppDb, clock: OpClock) {
    this.db = db;
    this.clock = clock;
  }

  private async snapshots(spec: TableSpec): Promise<Snapshot[]> {
    const rows = await this.db.rows(`SELECT * FROM ${spec.table}`);
    const children = await this.db.children();
    const out: Snapshot[] = [];
    for (const r of rows) {
      const childId = r['childId'] as number;
      let ck = '宝宝|0';
      for (const c of children) {
        if (c.id === childId) {
          ck = childKey(c.nickname, c.birthDate);
        }
      }
      const fields: FieldMap = new Map<string, string | null>();
      fields.set(OP_CHILD, encode(ck));
      for (const col of spec.syncCols) {
        const v = r[col];
        fields.set(col, encode(v === undefined ? null : (v as string | number | null)));
      }
      if (spec.mediaCol !== null && spec.mediaField !== null) {
        const raw = r[spec.mediaCol];
        if (typeof raw === 'string' && raw.length > 0) {
          const names = raw.split('|').map((p) => fileNameOf(p)).join('|');
          fields.set(spec.mediaField, encode(names));
        } else {
          fields.set(spec.mediaField, null);
        }
      }
      fields.set(OP_DELETED, encode(r['deleted'] as number));
      out.push({
        syncId: r['syncId'] as string,
        childKey: ck,
        deleted: r['deleted'] as number,
        fields: fields
      });
    }
    return out;
  }

  async reconcile(): Promise<number> {
    const deviceId = await this.clock.deviceId();
    let emitted = 0;
    for (const spec of SPECS) {
      const baseRows = await this.db.rows(
        'SELECT recordSyncId, json FROM op_baseline WHERE entity = ?', [spec.entity]);
      const baseline: Map<string, Map<string, string | null>> = new Map();
      for (const b of baseRows) {
        baseline.set(b['recordSyncId'] as string,
          new Map(Object.entries(JSON.parse(b['json'] as string) as Record<string, string | null>)));
      }

      const snaps = await this.snapshots(spec);
      for (const snap of snaps) {
        const prev = baseline.get(snap.syncId);
        const changed: Array<string[]> = [];
        if (prev === undefined) {
          snap.fields.forEach((v, k) => changed.push([k, v === null ? '' : v]));
        } else {
          snap.fields.forEach((v, k) => {
            const old = prev.get(k);
            if (old === undefined ? v !== null : old !== v) {
              changed.push([k, v === null ? '' : v]);
            }
          });
        }
        if (changed.length === 0) {
          continue;
        }
        const first = await this.clock.reserve(changed.length);
        let i = 0;
        for (const pair of changed) {
          const field = pair[0];
          const value = pair[1] === '' ? null : pair[1];
          await this.db.exec('DELETE FROM ops WHERE entity = ? AND recordSyncId = ? AND field = ?',
            [spec.entity, snap.syncId, field]);
          await this.db.exec(
            `INSERT INTO ops (opId, entity, recordSyncId, field, value, lamport, deviceId, wallTs)
             VALUES (?, ?, ?, ?, ?, ?, ?, ?)`,
            [newSyncId(), spec.entity, snap.syncId, field, value, first + i, deviceId, Date.now()]);
          i++;
        }
        const obj: Record<string, string | null> = {};
        snap.fields.forEach((v, k) => { obj[k] = v; });
        await this.db.exec(
          'INSERT OR REPLACE INTO op_baseline (entity, recordSyncId, json) VALUES (?, ?, ?)',
          [spec.entity, snap.syncId, JSON.stringify(obj)]);
        emitted += changed.length;
      }

      // 基线里有、表里没有 → 本地删了这条，写 tombstone
      for (const [syncId] of baseline) {
        let alive = false;
        for (const s of snaps) {
          if (s.syncId === syncId) {
            alive = true;
            break;
          }
        }
        if (alive) {
          continue;
        }
        const lamport = await this.clock.reserve(1);
        await this.db.exec('DELETE FROM ops WHERE entity = ? AND recordSyncId = ? AND field = ?',
          [spec.entity, syncId, OP_DELETED]);
        await this.db.exec(
          `INSERT INTO ops (opId, entity, recordSyncId, field, value, lamport, deviceId, wallTs)
           VALUES (?, ?, ?, ?, ?, ?, ?, ?)`,
          [newSyncId(), spec.entity, syncId, OP_DELETED, '1', lamport, deviceId, Date.now()]);
        emitted++;
      }
    }
    return emitted;
  }
}

/** 对端 op 合并：字段级 LWW + 物化回业务表。 */
export class OpMerger {
  private db: AppDb;
  private clock: OpClock;

  constructor(db: AppDb, clock: OpClock) {
    this.db = db;
    this.clock = clock;
  }

  private wins(a: Op, b: Op): boolean {
    if (a.lamport !== b.lamport) {
      return a.lamport > b.lamport;
    }
    return a.deviceId > b.deviceId;
  }

  async apply(incoming: Op[]): Promise<number> {
    let accepted = 0;
    const touched: string[] = [];
    for (const op of incoming) {
      await this.clock.observe(op.lamport);
      const cur = await this.db.rows(
        'SELECT * FROM ops WHERE entity = ? AND recordSyncId = ? AND field = ? LIMIT 1',
        [op.entity, op.recordSyncId, op.field]);
      if (cur.length > 0) {
        const existing: Op = {
          opId: cur[0]['opId'] as string,
          entity: cur[0]['entity'] as string,
          recordSyncId: cur[0]['recordSyncId'] as string,
          field: cur[0]['field'] as string,
          value: (cur[0]['value'] as string | null),
          lamport: cur[0]['lamport'] as number,
          deviceId: cur[0]['deviceId'] as string,
          wallTs: cur[0]['wallTs'] as number
        };
        if (!this.wins(op, existing)) {
          continue;
        }
      }
      await this.db.exec('DELETE FROM ops WHERE entity = ? AND recordSyncId = ? AND field = ?',
        [op.entity, op.recordSyncId, op.field]);
      await this.db.exec(
        `INSERT INTO ops (opId, entity, recordSyncId, field, value, lamport, deviceId, wallTs)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?)`,
        [op.opId, op.entity, op.recordSyncId, op.field, op.value, op.lamport, op.deviceId, op.wallTs]);
      accepted++;
      const key = `${op.entity}|${op.recordSyncId}`;
      if (!touched.includes(key)) {
        touched.push(key);
      }
    }
    for (const key of touched) {
      const parts = key.split('|');
      await this.materialize(parts[0], parts[1]);
    }
    return accepted;
  }

  private async resolveChild(ck: string): Promise<number> {
    const idx = ck.indexOf('|');
    const nickname = idx > 0 ? ck.substring(0, idx) : '宝宝';
    const birth = idx > 0 ? Number.parseInt(ck.substring(idx + 1)) : 0;
    const list = await this.db.children();
    for (const c of list) {
      if (c.nickname === nickname && c.birthDate === birth) {
        return c.id;
      }
    }
    await this.db.exec('INSERT INTO children (nickname, birthDate, gender) VALUES (?, ?, ?)',
      [nickname, birth > 0 ? birth : Date.now(), '未知']);
    const again = await this.db.children();
    return again[again.length - 1].id;
  }

  private async materialize(entity: string, syncId: string): Promise<void> {
    const spec = specOf(entity);
    if (spec === null) {
      return;
    }
    const ops = await this.db.rows(
      'SELECT * FROM ops WHERE entity = ? AND recordSyncId = ?', [entity, syncId]);
    if (ops.length === 0) {
      return;
    }
    let deleted = 0;
    let ck = '宝宝|0';
    const fields: FieldMap = new Map();
    for (const o of ops) {
      const f = o['field'] as string;
      const v = (o['value'] as string | null);
      if (f === OP_DELETED) {
        deleted = (decode(v) as number) === 1 ? 1 : 0;
      } else if (f === OP_CHILD) {
        ck = `${decode(v)}`;
      } else {
        fields.set(f, v);
      }
    }
    const childId = await this.resolveChild(ck);

    const existing = await this.db.rows(
      `SELECT * FROM ${spec.table} WHERE syncId = ? LIMIT 1`, [syncId]);
    const cols: string[] = ['childId', 'syncId', 'deleted'];
    const args: Array<number | string | null> = [childId, syncId, deleted];
    for (const col of spec.syncCols) {
      cols.push(col);
      args.push(decode(fields.get(col) === undefined ? null : fields.get(col) as string));
    }
    if (spec.mediaCol !== null && spec.mediaField !== null) {
      const raw = fields.get(spec.mediaField);
      const names = raw === undefined || raw === null ? '' : `${decode(raw)}`;
      let localPath: string | null = null;
      if (names.length > 0) {
        // 只认本机已有同名文件，绝不写对方路径
        const wanted = names.split('|');
        localPath = wanted.length > 0 ? await this.localFind(wanted[0]) : null;
      }
      cols.push(spec.mediaCol);
      args.push(localPath);
    }

    const placeholder = cols.map((c) => '?').join(', ');
    if (existing.length > 0) {
      const sets = cols.filter((c) => c !== 'syncId').map((c) => `${c} = ?`).join(', ');
      const setArgs: Array<number | string | null> = [];
      for (let i = 0; i < cols.length; i++) {
        if (cols[i] !== 'syncId') {
          setArgs.push(args[i]);
        }
      }
      setArgs.push(syncId);
      await this.db.exec(`UPDATE ${spec.table} SET ${sets} WHERE syncId = ?`, setArgs);
    } else {
      await this.db.exec(`INSERT INTO ${spec.table} (${cols.join(', ')}) VALUES (${placeholder})`, args);
    }

    const obj: Record<string, string | null> = {};
    fields.forEach((v, k) => { obj[k] = v; });
    obj[OP_CHILD] = encode(ck);
    obj[OP_DELETED] = encode(deleted);
    await this.db.exec(
      'INSERT OR REPLACE INTO op_baseline (entity, recordSyncId, json) VALUES (?, ?, ?)',
      [entity, syncId, JSON.stringify(obj)]);
  }

  /** 在媒体目录里按文件名找本机路径（媒体阶段落盘后调用）。 */
  private async localFind(name: string): Promise<string | null> {
    // TODO: 接入 fs 与媒体库（photoAccessHelper），当前只回填已存在的同名文件
    return null;
  }
}

/** 同步网关：导出/应用 op 包（JSON 与 Android 端完全一致，可跨平台互通）。 */
export class OpGateway {
  private db: AppDb;
  private clock: OpClock;
  private reconciler: OpReconciler;
  private merger: OpMerger;

  constructor(db: AppDb) {
    this.db = db;
    this.clock = new OpClock(db);
    this.reconciler = new OpReconciler(db, this.clock);
    this.merger = new OpMerger(db, this.clock);
  }

  async reconcile(): Promise<number> {
    return await this.reconciler.reconcile();
  }

  async exportOps(entities: string[]): Promise<string> {
    await this.reconcile();
    const all = await this.db.rows('SELECT * FROM ops');
    const ops: Op[] = [];
    for (const r of all) {
      const e = r['entity'] as string;
      if (entities.length > 0 && !entities.includes(e)) {
        continue;
      }
      ops.push({
        opId: r['opId'] as string,
        entity: e,
        recordSyncId: r['recordSyncId'] as string,
        field: r['field'] as string,
        value: (r['value'] as string | null),
        lamport: r['lamport'] as number,
        deviceId: r['deviceId'] as string,
        wallTs: r['wallTs'] as number
      });
    }
    return JSON.stringify({
      proto: 3,
      device: await this.clock.deviceId(),
      lamport: await this.clock.current(),
      ops: ops
    });
  }

  async applyOps(json: string): Promise<number> {
    const root = JSON.parse(json) as Record<string, Object>;
    const arr = root['ops'] as Op[];
    if (arr === undefined || arr === null) {
      return 0;
    }
    return await this.merger.apply(arr);
  }
}
