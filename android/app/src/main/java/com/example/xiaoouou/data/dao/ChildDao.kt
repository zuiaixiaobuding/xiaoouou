package com.example.xiaoouou.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.xiaoouou.data.entity.Child
import kotlinx.coroutines.flow.Flow

@Dao
interface ChildDao {
    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun insert(child: Child): Long

    @Update
    suspend fun update(child: Child)

    @Delete
    suspend fun delete(child: Child)

    @Query("SELECT * FROM children ORDER BY birthDate ASC")
    fun observeAll(): Flow<List<Child>>

    @Query("SELECT * FROM children WHERE id = :id")
    fun observeById(id: Long): Flow<Child?>

    @Query("SELECT * FROM children ORDER BY id ASC LIMIT 1")
    suspend fun getFirst(): Child?
}
