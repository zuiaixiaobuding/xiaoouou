package com.example.xiaoouou.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.xiaoouou.data.entity.SleepRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface SleepDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(sleepRecord: SleepRecord): Long

    @Delete
    suspend fun delete(sleepRecord: SleepRecord)

    @Query("SELECT * FROM sleep_records WHERE deleted = 0 ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<SleepRecord>>

    @Query("SELECT * FROM sleep_records WHERE childId = :childId AND deleted = 0 ORDER BY timestamp DESC")
    fun observeByChild(childId: Long): Flow<List<SleepRecord>>

    @Query(
        "SELECT * FROM sleep_records WHERE childId = :childId AND deleted = 0 " +
            "AND timestamp BETWEEN :start AND :end ORDER BY timestamp DESC"
    )
    fun observeRange(childId: Long, start: Long, end: Long): Flow<List<SleepRecord>>

    @Query(
        "SELECT SUM(durationMinutes) FROM sleep_records WHERE childId = :childId " +
            "AND deleted = 0 AND timestamp BETWEEN :start AND :end"
    )
    suspend fun sumMinutes(childId: Long, start: Long, end: Long): Int?

    // ---------- 同步 ----------

    @Query("SELECT * FROM sleep_records")
    suspend fun allForSync(): List<SleepRecord>

    @Query("SELECT syncId FROM sleep_records")
    suspend fun allSyncIds(): List<String>

    @Query("SELECT * FROM sleep_records WHERE syncId = :syncId LIMIT 1")
    suspend fun bySyncId(syncId: String): SleepRecord?

    @Query("UPDATE sleep_records SET deleted = 1 WHERE syncId = :syncId")
    suspend fun markDeleted(syncId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(sleepRecord: SleepRecord): Long
}
