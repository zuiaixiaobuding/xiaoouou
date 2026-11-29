import { relationalStore } from '@kit.ArkData';
import { common } from '@kit.AbilityKit';
import {
  Child, Feeding, SleepRecord, DiaperRecord, Weight, DiaryEntry,
  ReminderItem, HealthRecord
} from '../model/Models';

/**
 * 本地数据库（对应 Android v14 结构）。
 *
 * 与 Android 完全一致的表：children / feedings / sleep_records / diaper_records /
 * weights / diary_entries / reminder_items / health_records / ops / op_baseline / sync_meta。
 * 每张业务表都带 deleted（软删除）与 syncId（跨设备身份）。
 */
const DDL: string[] = [
  `CREATE TABLE IF NOT EXISTS children (
     id INTEGER PRIMARY KEY AUTOINCREMENT,
     nickname TEXT NOT NULL,
     birthDate INTEGER NOT NULL,
     gender TEXT NOT NULL DEFAULT '未知')`,
  `CREATE TABLE IF NOT EXISTS feedings (
     id INTEGER PRIMARY KEY AUTOINCREMENT,
     childId INTEGER NOT NULL,
     timestamp INTEGER NOT NULL,
     type TEXT NOT NULL,
     amountMl INTEGER,
     leftDurationSec INTEGER,
     rightDurationSec INTEGER,
     startTime INTEGER NOT NULL DEFAULT 0,
     endTime INTEGER NOT NULL DEFAULT 0,
     lastSwitchAt INTEGER NOT NULL DEFAULT 0,
     pausedAt INTEGER NOT NULL DEFAULT 0,
     elapsedSec INTEGER NOT NULL DEFAULT 0,
     syncId TEXT NOT NULL,
     milkType TEXT,
     deleted INTEGER NOT NULL DEFAULT 0)`,
  `CREATE TABLE IF NOT EXISTS sleep_records (
     id INTEGER PRIMARY KEY AUTOINCREMENT,
     childId INTEGER NOT NULL,
     timestamp INTEGER NOT NULL,
     durationMinutes INTEGER NOT NULL,
     startTime INTEGER NOT NULL DEFAULT 0,
     endTime INTEGER NOT NULL DEFAULT 0,
     note TEXT,
     syncId TEXT NOT NULL,
     deleted INTEGER NOT NULL DEFAULT 0)`,
  `CREATE TABLE IF NOT EXISTS diaper_records (
     id INTEGER PRIMARY KEY AUTOINCREMENT,
     childId INTEGER NOT NULL,
     timestamp INTEGER NOT NULL,
     type TEXT NOT NULL,
     stoolColor TEXT,
     stoolAmount TEXT,
     stoolConsistency TEXT,
     photoPath TEXT,
     syncId TEXT NOT NULL,
     deleted INTEGER NOT NULL DEFAULT 0)`,
  `CREATE TABLE IF NOT EXISTS weights (
     id INTEGER PRIMARY KEY AUTOINCREMENT,
     childId INTEGER NOT NULL,
     timestamp INTEGER NOT NULL,
     weightKg REAL NOT NULL,
     heightCm REAL,
     syncId TEXT NOT NULL,
     deleted INTEGER NOT NULL DEFAULT 0)`,
  `CREATE TABLE IF NOT EXISTS diary_entries (
     id INTEGER PRIMARY KEY AUTOINCREMENT,
     childId INTEGER NOT NULL,
     timestamp INTEGER NOT NULL,
     textContent TEXT,
     mediaPaths TEXT,
     isMilestone INTEGER NOT NULL DEFAULT 0,
     syncId TEXT NOT NULL,
     deleted INTEGER NOT NULL DEFAULT 0)`,
  `CREATE TABLE IF NOT EXISTS reminder_items (
     id INTEGER PRIMARY KEY AUTOINCREMENT,
     childId INTEGER NOT NULL,
     type TEXT NOT NULL,
     title TEXT NOT NULL,
     dueDate INTEGER NOT NULL,
     status TEXT NOT NULL,
     sourceNote TEXT,
     advanceMinutes INTEGER NOT NULL DEFAULT 0,
     syncId TEXT NOT NULL,
     deleted INTEGER NOT NULL DEFAULT 0)`,
  `CREATE TABLE IF NOT EXISTS health_records (
     id INTEGER PRIMARY KEY AUTOINCREMENT,
     childId INTEGER NOT NULL,
     timestamp INTEGER NOT NULL,
     type TEXT NOT NULL,
     value REAL NOT NULL DEFAULT 0,
     note TEXT,
     syncId TEXT NOT NULL,
     deleted INTEGER NOT NULL DEFAULT 0)`,
  `CREATE TABLE IF NOT EXISTS ops (
     opId TEXT PRIMARY KEY,
     entity TEXT NOT NULL,
     recordSyncId TEXT NOT NULL,
     field TEXT NOT NULL,
     value TEXT,
     lamport INTEGER NOT NULL,
     deviceId TEXT NOT NULL,
     wallTs INTEGER NOT NULL)`,
  `CREATE INDEX IF NOT EXISTS idx_ops_record ON ops (entity, recordSyncId)`,
  `CREATE INDEX IF NOT EXISTS idx_ops_lamport ON ops (lamport)`,
  `CREATE TABLE IF NOT EXISTS op_baseline (
     entity TEXT NOT NULL,
     recordSyncId TEXT NOT NULL,
     json TEXT NOT NULL,
     PRIMARY KEY (entity, recordSyncId))`,
  `CREATE TABLE IF NOT EXISTS sync_meta (
     id INTEGER PRIMARY KEY,
     lamport INTEGER NOT NULL DEFAULT 0,
     deviceId TEXT NOT NULL DEFAULT '')`,
  `INSERT OR IGNORE INTO sync_meta (id, lamport, deviceId) VALUES (1, 0, '')`
];

export class AppDb {
  private static instance: AppDb | null = null;
  private store: relationalStore.RdbStore | null = null;

  static get(): AppDb {
    if (AppDb.instance === null) {
      AppDb.instance = new AppDb();
    }
    return AppDb.instance;
  }

  async init(context: common.UIAbilityContext): Promise<void> {
    if (this.store !== null) {
      return;
    }
    const cfg: relationalStore.StoreConfig = {
      name: 'baby.db',
      securityLevel: relationalStore.SecurityLevel.S1
    };
    this.store = await relationalStore.getRdbStore(context, cfg);
    for (const sql of DDL) {
      await this.store.executeSql(sql);
    }
  }

  private rdb(): relationalStore.RdbStore {
    if (this.store === null) {
      throw new Error('AppDb 未初始化');
    }
    return this.store;
  }

  async exec(sql: string, args: Array<relationalStore.ValueType> = []): Promise<void> {
    await this.rdb().executeSql(sql, args);
  }

  async insert(sql: string, args: Array<relationalStore.ValueType>): Promise<number> {
    return await this.rdb().executeSql(sql, args);
  }

  /** 通用查询：返回行对象数组（行内字段按名字取值）。 */
  async rows(sql: string, args: Array<relationalStore.ValueType> = []): Promise<Array<Record<string, relationalStore.ValueType>>> {
    const rs = await this.rdb().querySql(sql, args);
    const out: Array<Record<string, relationalStore.ValueType>> = [];
    try {
      while (rs.goToNextRow()) {
        const row: Record<string, relationalStore.ValueType> = {};
        for (let i = 0; i < rs.columnCount; i++) {
          row[rs.getColumnName(i)] = rs.getValue(i);
        }
        out.push(row);
      }
    } finally {
      rs.close();
    }
    return out;
  }

  // ---------------- 业务查询（界面用） ----------------

  async children(): Promise<Child[]> {
    const list = await this.rows('SELECT * FROM children ORDER BY id ASC');
    return list.map((r) => ({
      id: r['id'] as number,
      nickname: r['nickname'] as string,
      birthDate: r['birthDate'] as number,
      gender: r['gender'] as string
    }));
  }

  async currentChildId(): Promise<number> {
    const all = await this.children();
    return all.length > 0 ? all[0].id : 1;
  }

  /** 今天各类汇总（口径与 Android 一致：按结束时刻归属）。 */
  async todaySummary(childId: number): Promise<string> {
    const start = new Date();
    start.setHours(0, 0, 0, 0);
    const dayStart = start.getTime();
    const dayEnd = dayStart + 86400000;

    const f = await this.rows(
      `SELECT COUNT(*) AS c, IFNULL(SUM(amountMl), 0) AS ml FROM feedings
       WHERE childId = ? AND deleted = 0 AND type <> 'pump'
       AND IFNULL(NULLIF(endTime, 0), timestamp) BETWEEN ? AND ?`,
      [childId, dayStart, dayEnd]
    );
    const p = await this.rows(
      `SELECT COUNT(*) AS c, IFNULL(SUM(amountMl), 0) AS ml FROM feedings
       WHERE childId = ? AND deleted = 0 AND type = 'pump'
       AND IFNULL(NULLIF(endTime, 0), timestamp) BETWEEN ? AND ?`,
      [childId, dayStart, dayEnd]
    );
    const s = await this.rows(
      `SELECT IFNULL(SUM(durationMinutes), 0) AS m FROM sleep_records
       WHERE childId = ? AND deleted = 0
       AND IFNULL(NULLIF(endTime, 0), timestamp) BETWEEN ? AND ?`,
      [childId, dayStart, dayEnd]
    );
    const feedCount = f.length > 0 ? (f[0]['c'] as number) : 0;
    const feedMl = f.length > 0 ? (f[0]['ml'] as number) : 0;
    const pumpCount = p.length > 0 ? (p[0]['c'] as number) : 0;
    const pumpMl = p.length > 0 ? (p[0]['ml'] as number) : 0;
    const sleepMin = s.length > 0 ? (s[0]['m'] as number) : 0;
    return `今天已喂 ${feedCount} 次 · ${feedMl}ml；挤奶 ${pumpCount} 次 · ${pumpMl}ml；睡眠 ${sleepMin} 分钟`;
  }

  /** 距上次喂奶（不含挤奶），返回毫秒；没有记录返回 -1。 */
  async sinceLastFeeding(childId: number): Promise<number> {
    const list = await this.rows(
      `SELECT IFNULL(NULLIF(endTime, 0), timestamp) AS at FROM feedings
       WHERE childId = ? AND deleted = 0 AND type <> 'pump'
       ORDER BY at DESC LIMIT 1`,
      [childId]
    );
    if (list.length === 0) {
      return -1;
    }
    return Date.now() - (list[0]['at'] as number);
  }

  async feedingsToday(childId: number): Promise<Feeding[]> {
    const start = new Date();
    start.setHours(0, 0, 0, 0);
    const rows = await this.rows(
      `SELECT * FROM feedings WHERE childId = ? AND deleted = 0
       AND timestamp BETWEEN ? AND ? ORDER BY timestamp DESC`,
      [childId, start.getTime(), start.getTime() + 86400000]
    );
    return rows.map((r) => this.toFeeding(r));
  }

  toFeeding(r: Record<string, relationalStore.ValueType>): Feeding {
    return {
      id: r['id'] as number,
      childId: r['childId'] as number,
      timestamp: r['timestamp'] as number,
      type: r['type'] as string,
      amountMl: (r['amountMl'] as number | null),
      leftDurationSec: (r['leftDurationSec'] as number | null),
      rightDurationSec: (r['rightDurationSec'] as number | null),
      startTime: r['startTime'] as number,
      endTime: r['endTime'] as number,
      lastSwitchAt: r['lastSwitchAt'] as number,
      pausedAt: r['pausedAt'] as number,
      elapsedSec: r['elapsedSec'] as number,
      milkType: (r['milkType'] as string | null),
      syncId: r['syncId'] as string,
      deleted: r['deleted'] as number
    };
  }

  async diaryList(childId: number): Promise<DiaryEntry[]> {
    const rows = await this.rows(
      `SELECT * FROM diary_entries WHERE childId = ? AND deleted = 0
       ORDER BY timestamp DESC LIMIT 100`,
      [childId]
    );
    return rows.map((r) => ({
      id: r['id'] as number,
      childId: r['childId'] as number,
      timestamp: r['timestamp'] as number,
      textContent: (r['textContent'] as string | null),
      mediaPaths: (r['mediaPaths'] as string | null),
      isMilestone: r['isMilestone'] as number,
      syncId: r['syncId'] as string,
      deleted: r['deleted'] as number
    }));
  }

  async timeline(childId: number): Promise<Array<Record<string, relationalStore.ValueType>>> {
    return await this.rows(
      `SELECT 'feeding' AS kind, id, timestamp,
              CASE type WHEN 'pump' THEN '挤奶 ' || IFNULL(amountMl, 0) || 'ml'
                        WHEN 'bottle' THEN '瓶喂 ' || IFNULL(amountMl, 0) || 'ml'
                        ELSE '亲喂' END AS title
       FROM feedings WHERE childId = ? AND deleted = 0
       UNION ALL
       SELECT 'sleep' AS kind, id, timestamp, '睡眠 ' || durationMinutes || '分钟' AS title
       FROM sleep_records WHERE childId = ? AND deleted = 0
       UNION ALL
       SELECT 'diaper' AS kind, id, timestamp, type AS title
       FROM diaper_records WHERE childId = ? AND deleted = 0
       ORDER BY timestamp DESC LIMIT 200`,
      [childId, childId, childId]
    );
  }
}
