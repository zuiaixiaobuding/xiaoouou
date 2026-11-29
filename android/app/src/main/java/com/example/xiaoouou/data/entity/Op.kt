package com.example.xiaoouou.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 同步操作日志里的**一条字段级操作**。
 *
 * 设计要点（对等模型，无主设备）：
 * - 每条 op 只改一个字段，天然做字段级冲突裁决；
 * - 冲突比较 `(lamport, deviceId)`，大者胜；相同时 deviceId 字典序大者胜；
 * - `ops` 表里同一 `(entity, recordSyncId, field)` 只保留当前胜出的那条，
 *   所以表的大小约等于"活着的记录 × 字段数"，不会无限膨胀；
 * - 删除不写真实删除，写 `field = "__deleted"`、`value = "1"` 的 tombstone。
 */
@Entity(
    tableName = "ops",
    primaryKeys = ["opId"],
    indices = [Index("entity", "recordSyncId"), Index("lamport")]
)
data class Op(
    val opId: String,
    /** 记录类型：feeding / sleep / diaper / weight / diary / reminder / health */
    val entity: String,
    /** 记录身份：就是那条记录的 syncId */
    val recordSyncId: String,
    /** 字段名；特殊值 __deleted（软删）、__child（宝宝归属） */
    val field: String,
    /** 字段值的字符串形式；null 表示清空该字段 */
    val value: String?,
    val lamport: Long,
    val deviceId: String,
    /** 仅用于展示与 60 秒重复判定，不参与冲突裁决 */
    val wallTs: Long
)

/**
 * 录制基线：每台手机记住"上次已经为哪条记录的哪些字段发过 op"。
 *
 * 有了它，不必在每个写入口手工记 op：启动/同步前扫一遍表，
 * 和基线比对，差异就生成本地 op。删除则表现为"基线里有、表里没有"。
 */
@Entity(tableName = "op_baseline", primaryKeys = ["entity", "recordSyncId"])
data class OpBaseline(
    val entity: String,
    val recordSyncId: String,
    /** 记录字段的 JSON 串（不含本机绝对路径，只含文件名） */
    val json: String
)

/** 设备身份与本机 Lamport 时钟（单行表）。 */
@Entity(tableName = "sync_meta")
data class SyncMeta(
    @PrimaryKey val id: Int = 1,
    val lamport: Long = 0,
    /** 安装时生成的 UUID，冲突裁决的二级比较键 */
    val deviceId: String = ""
)
