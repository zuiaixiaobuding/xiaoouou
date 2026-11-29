package com.example.xiaoouou.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.xiaoouou.data.entity.Weight
import kotlinx.coroutines.flow.Flow

@Dao
interface WeightDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(weight: Weight): Long

    @Delete
    suspend fun delete(weight: Weight)

    @Query("SELECT * FROM weights WHERE deleted = 0 ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<Weight>>

    @Query("SELECT * FROM weights WHERE childId = :childId AND deleted = 0 ORDER BY timestamp DESC")
    fun observeByChild(childId: Long): Flow<List<Weight>>

    @Query(
        "SELECT * FROM weights WHERE childId = :childId AND deleted = 0 " +
            "AND timestamp BETWEEN :start AND :end ORDER BY timestamp DESC"
    )
    fun observeRange(childId: Long, start: Long, end: Long): Flow<List<Weight>>

    @Query("SELECT * FROM weights WHERE childId = :childId AND deleted = 0 ORDER BY timestamp DESC LIMIT 1")
    fun observeLatest(childId: Long): Flow<Weight?>

    @Query("SELECT MAX(weightKg) FROM weights WHERE childId = :childId AND deleted = 0")
    suspend fun getMaxWeight(childId: Long): Float?

    // ---------- 同步 ----------

    @Query("SELECT * FROM weights")
    suspend fun allForSync(): List<Weight>

    @Query("SELECT syncId FROM weights")
    suspend fun allSyncIds(): List<String>

    @Query("SELECT * FROM weights WHERE syncId = :syncId LIMIT 1")
    suspend fun bySyncId(syncId: String): Weight?

    @Query("UPDATE weights SET deleted = 1 WHERE syncId = :syncId")
    suspend fun markDeleted(syncId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(weight: Weight): Long
}
