package com.example.xiaoouou.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "diaper_records",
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
class DiaperRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val childId: Long,
    val timestamp: Long,
    val type: String,
    val stoolColor: String? = null,
    val stoolAmount: String? = null,
    val stoolConsistency: String? = null,
    /** 大便照片（复制到应用私有目录后的路径） */
    val photoPath: String? = null,

    /** 跨设备同步去重用（不能用自增 id）。 */
    val syncId: String = java.util.UUID.randomUUID().toString(),

    /** 软删除（tombstone）：由同步 op 传播，物理行保留，界面按 deleted=0 过滤。 */
    @androidx.room.ColumnInfo(name = "deleted", defaultValue = "0")
    val deleted: Boolean = false,
)
