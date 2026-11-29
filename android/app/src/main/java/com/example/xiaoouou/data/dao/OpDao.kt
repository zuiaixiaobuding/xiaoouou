package com.example.xiaoouou.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.xiaoouou.data.entity.Op
import com.example.xiaoouou.data.entity.OpBaseline
import com.example.xiaoouou.data.entity.SyncMeta

@Dao
interface OpDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(op: Op): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(ops: List<Op>)

    @Query("SELECT * FROM ops WHERE entity = :entity AND recordSyncId = :syncId")
    suspend fun forRecord(entity: String, syncId: String): List<Op>

    @Query("SELECT * FROM ops WHERE entity = :entity AND recordSyncId = :syncId AND field = :field LIMIT 1")
    suspend fun find(entity: String, syncId: String, field: String): Op?

    @Query("SELECT * FROM ops")
    suspend fun all(): List<Op>

    @Query("SELECT COUNT(*) FROM ops")
    suspend fun count(): Int

    @Query("DELETE FROM ops WHERE entity = :entity AND recordSyncId = :syncId AND field = :field")
    suspend fun deleteField(entity: String, syncId: String, field: String)
}

@Dao
interface BaselineDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(baseline: OpBaseline)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putAll(list: List<OpBaseline>)

    @Query("SELECT * FROM op_baseline WHERE entity = :entity")
    suspend fun byEntity(entity: String): List<OpBaseline>

    @Query("SELECT * FROM op_baseline")
    suspend fun all(): List<OpBaseline>

    @Query("DELETE FROM op_baseline WHERE entity = :entity AND recordSyncId = :syncId")
    suspend fun remove(entity: String, syncId: String)
}

@Dao
interface SyncMetaDao {
    @Query("SELECT * FROM sync_meta WHERE id = 1")
    suspend fun get(): SyncMeta?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(meta: SyncMeta)
}
