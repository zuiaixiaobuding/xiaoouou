package com.example.xiaoouou.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.xiaoouou.data.entity.DiaperRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface DiaperRecordDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(diaperRecord: DiaperRecord): Long

    @Delete
    suspend fun delete(diaperRecord: DiaperRecord)

    @Query("SELECT * FROM diaper_records WHERE deleted = 0 ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<DiaperRecord>>

    @Query("SELECT * FROM diaper_records WHERE childId = :childId AND deleted = 0 ORDER BY timestamp DESC")
    fun observeByChild(childId: Long): Flow<List<DiaperRecord>>

    @Query(
        "SELECT * FROM diaper_records WHERE childId = :childId AND deleted = 0 " +
            "AND timestamp BETWEEN :start AND :end ORDER BY timestamp DESC"
    )
    fun observeRange(childId: Long, start: Long, end: Long): Flow<List<DiaperRecord>>

    @Query("SELECT * FROM diaper_records WHERE childId = :childId AND deleted = 0 ORDER BY timestamp DESC LIMIT 1")
    fun observeLatest(childId: Long): Flow<DiaperRecord?>

    // ---------- 同步 ----------

    @Query("SELECT * FROM diaper_records")
    suspend fun allForSync(): List<DiaperRecord>

    @Query("SELECT syncId FROM diaper_records")
    suspend fun allSyncIds(): List<String>

    @Query("SELECT * FROM diaper_records WHERE syncId = :syncId LIMIT 1")
    suspend fun bySyncId(syncId: String): DiaperRecord?

    @Query("UPDATE diaper_records SET deleted = 1 WHERE syncId = :syncId")
    suspend fun markDeleted(syncId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(diaperRecord: DiaperRecord): Long

    /** 同步收到照片后，把本机保存路径写回这条便便记录。 */
    @Query("UPDATE diaper_records SET photoPath = :path WHERE syncId = :syncId")
    suspend fun updatePhotoPath(syncId: String, path: String?)
}
