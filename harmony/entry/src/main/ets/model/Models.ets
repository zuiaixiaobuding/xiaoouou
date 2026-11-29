/**
 * 数据模型（对应 Android 版 Room 实体，字段一一对应，方便两端同步互通）。
 *
 * 同步模型：字段级 op + Lamport 时钟 + deviceId 字典序，见 sync/OpSync.ets。
 */

export interface Child {
  id: number;
  nickname: string;
  birthDate: number; // 毫秒
  gender: string;
}

export interface Feeding {
  id: number;
  childId: number;
  timestamp: number;
  type: string;            // left / right / breast / bottle / pump
  amountMl: number | null;
  leftDurationSec: number | null;
  rightDurationSec: number | null;
  startTime: number;
  endTime: number;
  lastSwitchAt: number;
  pausedAt: number;
  elapsedSec: number;
  milkType: string | null; // breastmilk / formula
  syncId: string;
  deleted: number;         // 0/1 软删除
}

export interface SleepRecord {
  id: number;
  childId: number;
  timestamp: number;
  durationMinutes: number;
  startTime: number;
  endTime: number;
  note: string | null;
  syncId: string;
  deleted: number;
}

export interface DiaperRecord {
  id: number;
  childId: number;
  timestamp: number;
  type: string;
  stoolColor: string | null;
  stoolAmount: string | null;
  stoolConsistency: string | null;
  photoPath: string | null;
  syncId: string;
  deleted: number;
}

export interface Weight {
  id: number;
  childId: number;
  timestamp: number;
  weightKg: number;
  heightCm: number | null;
  syncId: string;
  deleted: number;
}

export interface DiaryEntry {
  id: number;
  childId: number;
  timestamp: number;
  textContent: string | null;
  mediaPaths: string | null;
  isMilestone: number;
  syncId: string;
  deleted: number;
}

export interface ReminderItem {
  id: number;
  childId: number;
  type: string;
  title: string;
  dueDate: number;
  status: string;
  sourceNote: string | null;
  advanceMinutes: number;
  syncId: string;
  deleted: number;
}

export interface HealthRecord {
  id: number;
  childId: number;
  timestamp: number;
  type: string;
  value: number;
  note: string | null;
  syncId: string;
  deleted: number;
}

export interface Op {
  opId: string;
  entity: string;
  recordSyncId: string;
  field: string;
  value: string | null;
  lamport: number;
  deviceId: string;
  wallTs: number;
}

export interface OpBaseline {
  entity: string;
  recordSyncId: string;
  json: string;
}

export interface SyncMeta {
  id: number;
  lamport: number;
  deviceId: string;
}

/** 记录 → 字段表（用于录制 op）。媒体只放文件名，不放本机路径。 */
export type FieldMap = Map<string, string | null>;

export const OP_DELETED: string = '__deleted';
export const OP_CHILD: string = '__child';

export function childKey(nickname: string, birthDate: number): string {
  return `${nickname}|${birthDate}`;
}

export function newSyncId(): string {
  // 与 Android 端一致：32 位十六进制
  const bytes = new Uint8Array(16);
  crypto.getRandomValues(bytes);
  let out = '';
  for (let i = 0; i < bytes.length; i++) {
    out += bytes[i].toString(16).padStart(2, '0');
  }
  return out;
}
