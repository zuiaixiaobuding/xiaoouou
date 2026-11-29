package com.example.xiaoouou.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.xiaoouou.data.entity.ReminderItem
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderItemDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reminderItem: ReminderItem): Long

    @Update
    suspend fun update(reminderItem: ReminderItem)

    @Delete
    suspend fun delete(reminderItem: ReminderItem)

    @Query("SELECT * FROM reminder_items WHERE deleted = 0 ORDER BY dueDate ASC")
    fun observeAll(): Flow<List<ReminderItem>>

    @Query("SELECT * FROM reminder_items WHERE childId = :childId AND deleted = 0 ORDER BY dueDate ASC")
    fun observeByChild(childId: Long): Flow<List<ReminderItem>>

    @Query("SELECT * FROM reminder_items WHERE status = :status AND deleted = 0 ORDER BY dueDate ASC")
    fun observeByStatus(status: String): Flow<List<ReminderItem>>

    // ---------- 同步 ----------

    @Query("SELECT * FROM reminder_items")
    suspend fun allForSync(): List<ReminderItem>

    @Query("SELECT syncId FROM reminder_items")
    suspend fun allSyncIds(): List<String>

    @Query("SELECT * FROM reminder_items WHERE syncId = :syncId LIMIT 1")
    suspend fun bySyncId(syncId: String): ReminderItem?

    @Query("UPDATE reminder_items SET deleted = 1 WHERE syncId = :syncId")
    suspend fun markDeleted(syncId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(reminderItem: ReminderItem): Long
}
