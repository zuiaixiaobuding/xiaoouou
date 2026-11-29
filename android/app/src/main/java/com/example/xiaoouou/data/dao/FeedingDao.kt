package com.example.xiaoouou.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.xiaoouou.data.entity.Feeding
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray

@Dao
interface FeedingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(feeding: Feeding): Long

    @Delete
    suspend fun delete(feeding: Feeding)

    @Query("SELECT * FROM feedings WHERE deleted = 0 ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<Feeding>>

    @Query("SELECT * FROM feedings WHERE childId = :childId AND deleted = 0 ORDER BY timestamp DESC")
    fun observeByChild(childId: Long): Flow<List<Feeding>>

    @Query(
        "SELECT * FROM feedings WHERE childId = :childId AND deleted = 0 " +
            "AND timestamp BETWEEN :start AND :end ORDER BY timestamp DESC"
    )
    fun observeRange(childId: Long, start: Long, end: Long): Flow<List<Feeding>>

    @Query("SELECT * FROM feedings WHERE childId = :childId AND deleted = 0 ORDER BY timestamp DESC LIMIT 1")
    fun observeLatest(childId: Long): Flow<Feeding?>

    // ---------- 同步相关 ----------

    /** 含软删除的物理行：op 录制要看到 tombstone。 */
    @Query("SELECT * FROM feedings")
    suspend fun allForSync(): List<Feeding>

    @Query("SELECT syncId FROM feedings")
    suspend fun allSyncIds(): List<String>

    @Query("SELECT * FROM feedings WHERE syncId = :syncId LIMIT 1")
    suspend fun bySyncId(syncId: String): Feeding?

    @Query("UPDATE feedings SET deleted = 1 WHERE syncId = :syncId")
    suspend fun markDeleted(syncId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(feeding: Feeding): Long

    /**
     * 旧版（v2 协议）对端发来的整条记录合并。
     *
     * 新版走 op 同步，这里只作为兼容旧手机的只读导入：
     * syncId 已存在就整条跳过，绝不覆盖。
     */
    @Transaction
    suspend fun mergeRecords(remoteJson: String): Int {
        val remote = JSONArray(remoteJson)
        if (remote.length() == 0) return 0

        val local = allSyncIds().toHashSet()
        var added = 0
        for (i in 0 until remote.length()) {
            val o = remote.optJSONObject(i) ?: continue
            val syncId = o.optString("syncId").takeIf { it.isNotBlank() } ?: continue
            if (local.contains(syncId)) continue

            val feeding = Feeding(
                childId = o.optLong("childId", 1L),
                timestamp = o.optLong("timestamp", 0L),
                type = o.optString("type", "bottle"),
                amountMl = if (o.isNull("amountMl")) null else o.optInt("amountMl"),
                leftDurationSec = if (o.isNull("leftDurationSec")) null else o.optInt("leftDurationSec"),
                rightDurationSec = if (o.isNull("rightDurationSec")) null else o.optInt("rightDurationSec"),
                startTime = o.optLong("startTime", 0L),
                endTime = o.optLong("endTime", 0L),
                lastSwitchAt = o.optLong("lastSwitchAt", 0L),
                pausedAt = o.optLong("pausedAt", 0L),
                elapsedSec = o.optInt("elapsedSec", 0),
                milkType = o.optString("milkType").takeIf { it.isNotBlank() && it != "null" },
                syncId = syncId
            )
            if (insertIgnore(feeding) != -1L) added++
            local.add(syncId)
        }
        return added
    }
}
