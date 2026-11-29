package com.example.xiaoouou.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "audio_notes",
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
class AudioNote(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val childId: Long,
    val timestamp: Long,
    val audioPath: String,
    val durationSec: Int
)
