package com.example.xiaoouou.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.xiaoouou.data.entity.HealthRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface HealthDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(healthRecord: HealthRecord): Long

    @Delete
    suspend fun delete(healthRecord: HealthRecord)

    @Query("SELECT * FROM health_records WHERE childId = :childId AND deleted = 0 ORDER BY timestamp DESC")
    fun observeByChild(childId: Long): Flow<List<HealthRecord>>

    @Query(
        "SELECT * FROM health_records WHERE childId = :childId AND type = :type AND deleted = 0 " +
            "ORDER BY timestamp DESC"
    )
    fun observeByChildAndType(childId: Long, type: String): Flow<List<HealthRecord>>

    @Query("SELECT * FROM health_records WHERE childId = :childId AND deleted = 0 ORDER BY timestamp DESC")
    suspend fun listByChild(childId: Long): List<HealthRecord>

    // ---------- 同步 ----------

    @Query("SELECT * FROM health_records")
    suspend fun allForSync(): List<HealthRecord>

    @Query("SELECT syncId FROM health_records")
    suspend fun allSyncIds(): List<String>

    @Query("SELECT * FROM health_records WHERE syncId = :syncId LIMIT 1")
    suspend fun bySyncId(syncId: String): HealthRecord?

    @Query("UPDATE health_records SET deleted = 1 WHERE syncId = :syncId")
    suspend fun markDeleted(syncId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(healthRecord: HealthRecord): Long
}
