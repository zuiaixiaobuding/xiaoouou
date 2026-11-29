package com.example.xiaoouou.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "reminder_items",
    foreignKeys = [
        ForeignKey(
            entity = Child::class,
            parentColumns = ["id"],
            childColumns = ["childId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("childId"), Index("dueDate")]
)
class ReminderItem(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val childId: Long,
    val type: String,
    val title: String,
    val dueDate: Long,
    val status: String,
    val sourceNote: String? = null,
    /** 提前多少分钟提醒；0 表示到点才提醒。 */
    val advanceMinutes: Int = 0,

    /** 跨设备同步去重用（不能用自增 id）。 */
    val syncId: String = java.util.UUID.randomUUID().toString(),

    /** 软删除（tombstone）：由同步 op 传播，物理行保留，界面按 deleted=0 过滤。 */
    @androidx.room.ColumnInfo(name = "deleted", defaultValue = "0")
    val deleted: Boolean = false,
)
