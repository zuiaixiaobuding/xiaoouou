package com.example.xiaoouou.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.xiaoouou.data.entity.DiaryEntry
import kotlinx.coroutines.flow.Flow

@Dao
interface DiaryEntryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(diaryEntry: DiaryEntry): Long

    @Delete
    suspend fun delete(diaryEntry: DiaryEntry)

    @Query("SELECT * FROM diary_entries WHERE deleted = 0 ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<DiaryEntry>>

    @Query("SELECT * FROM diary_entries WHERE childId = :childId AND deleted = 0 ORDER BY timestamp DESC")
    fun observeByChild(childId: Long): Flow<List<DiaryEntry>>

    @Query(
        "SELECT * FROM diary_entries WHERE childId = :childId AND deleted = 0 " +
            "AND timestamp BETWEEN :start AND :end ORDER BY timestamp DESC"
    )
    fun observeRange(childId: Long, start: Long, end: Long): Flow<List<DiaryEntry>>

    @Query("SELECT * FROM diary_entries WHERE childId = :childId AND deleted = 0 ORDER BY timestamp DESC LIMIT 1")
    fun observeLatest(childId: Long): Flow<DiaryEntry?>

    // ---------- 同步 ----------

    @Query("SELECT * FROM diary_entries")
    suspend fun allForSync(): List<DiaryEntry>

    @Query("SELECT syncId FROM diary_entries")
    suspend fun allSyncIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(diaryEntry: DiaryEntry): Long

    @Query("SELECT * FROM diary_entries WHERE syncId = :syncId LIMIT 1")
    suspend fun bySyncId(syncId: String): DiaryEntry?

    @Query("UPDATE diary_entries SET deleted = 1 WHERE syncId = :syncId")
    suspend fun markDeleted(syncId: String)

    /** 同步收到图片/视频后，把本机保存路径写回这条日记。 */
    @Query("UPDATE diary_entries SET mediaPaths = :paths WHERE syncId = :syncId")
    suspend fun updateMediaPaths(syncId: String, paths: String?)
}
