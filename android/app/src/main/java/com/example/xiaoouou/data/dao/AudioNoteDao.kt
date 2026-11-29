package com.example.xiaoouou.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.xiaoouou.data.entity.AudioNote
import kotlinx.coroutines.flow.Flow

@Dao
interface AudioNoteDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(audioNote: AudioNote): Long

    @Delete
    suspend fun delete(audioNote: AudioNote)

    @Query("SELECT * FROM audio_notes ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<AudioNote>>

    @Query("SELECT * FROM audio_notes WHERE childId = :childId ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(childId: Long, limit: Int): Flow<List<AudioNote>>
}
