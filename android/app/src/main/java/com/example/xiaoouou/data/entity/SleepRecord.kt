package com.example.xiaoouou.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 睡眠记录。
 *
 * 采用「入睡打点 → 清醒打点」两段式：
 * - [startTime] 入睡时刻；[endTime] 为 0 表示仍在睡（进行中）。
 * - [durationMinutes] 是派生值，便于统计时直接求和，同时在 endTime 未填时保持为 0。
 * - [note] 用于区分睡眠类型（如「小睡」「夜觉」「清醒」）。
 */
@Entity(
    tableName = "sleep_records",
    foreignKeys = [
        ForeignKey(
            entity = Child::class,
            parentColumns = ["id"],
            childColumns = ["childId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("childId"), Index("timestamp")]
)
class SleepRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val childId: Long,
    val timestamp: Long,
    val durationMinutes: Int,
    /** 入睡时刻，旧数据等于 timestamp。 */
    val startTime: Long = 0L,
    /** 清醒时刻，0 表示进行中。 */
    val endTime: Long = 0L,
    /** 类型：小睡 / 夜觉 / 清醒。 */
    val note: String? = null,

    /** 跨设备同步去重用（不能用自增 id）。 */
    val syncId: String = java.util.UUID.randomUUID().toString(),

    /** 软删除（tombstone）：由同步 op 传播，物理行保留，界面按 deleted=0 过滤。 */
    @androidx.room.ColumnInfo(name = "deleted", defaultValue = "0")
    val deleted: Boolean = false,
) {
    fun isOngoing(): Boolean = endTime <= 0L
}
