// 文件路径：app/src/main/java/com/example/xiaoouou/sync/SyncRepository.kt
package com.example.xiaoouou.sync

import android.util.Log
import androidx.room.withTransaction
import com.example.xiaoouou.data.BabyDatabase
import com.example.xiaoouou.data.entity.DiaryEntry
import com.example.xiaoouou.data.entity.DiaperRecord
import com.example.xiaoouou.data.entity.Feeding
import com.example.xiaoouou.data.entity.HealthRecord
import com.example.xiaoouou.data.entity.ReminderItem
import com.example.xiaoouou.data.entity.SleepRecord
import com.example.xiaoouou.data.entity.Weight
import org.json.JSONArray
import org.json.JSONObject

/**
 * 局域网同步的「打包 / 合并」。
 *
 * 覆盖面：喂奶、睡眠、便便、成长、日记、提醒（含疫苗/体检/洗澡/喂药）、健康。
 * 每一条都带 syncId，去重只认 syncId —— 不用时间戳（同一分钟可能各记一次），
 * 也不用自增 id（两台手机各自自增会撞车）。
 */
class SyncRepository(private val db: BabyDatabase) {

    companion object {
        private const val TAG = "SyncRepository"
        private const val PAYLOAD_VERSION = 1
    }

    private val feedingDao = db.feedingDao()
    private val sleepDao = db.sleepDao()
    private val diaperDao = db.diaperRecordDao()
    private val weightDao = db.weightDao()
    private val diaryDao = db.diaryEntryDao()
    private val reminderDao = db.reminderItemDao()
    private val healthDao = db.healthDao()

    /** 把本地数据打包成 JSON。[include] 是这次勾选要同步的内容。 */
    suspend fun exportJson(include: Set<String> = SyncContent.ALL): String = try {
        val root = JSONObject()
        root.put("version", PAYLOAD_VERSION)
        // 告诉对方我们的协议版本（老版本没有这个字段，自然按老协议走）
        root.put("protocol", 2)

        if (SyncContent.FEEDING in include) {
            // 「计时中」是这台手机自己的状态，不同步：否则对方会多出一个正在跑的计时
            root.put("feedings", JSONArray().apply {
                feedingDao.allForSync().filter { !it.isOngoing() }.forEach { put(it.toJson()) }
            })
        }
        if (SyncContent.SLEEP in include) {
            root.put("sleeps", JSONArray().apply {
                sleepDao.allForSync().forEach { put(it.toJson()) }
            })
        }
        if (SyncContent.DIAPER in include) {
            root.put("diapers", JSONArray().apply {
                diaperDao.allForSync().forEach { put(it.toJson()) }
            })
        }
        if (SyncContent.WEIGHT in include) {
            root.put("weights", JSONArray().apply {
                weightDao.allForSync().forEach { put(it.toJson()) }
            })
        }
        if (SyncContent.DIARY in include) {
            root.put("diary", JSONArray().apply {
                diaryDao.allForSync().forEach { put(it.toJson()) }
            })
        }
        if (SyncContent.REMINDER in include) {
            root.put("reminders", JSONArray().apply {
                reminderDao.allForSync().forEach { put(it.toJson()) }
            })
        }
        if (SyncContent.HEALTH in include) {
            root.put("health", JSONArray().apply {
                healthDao.allForSync().forEach { put(it.toJson()) }
            })
        }
        root.toString()
    } catch (t: Throwable) {
        Log.e(TAG, "exportJson failed", t)
        "{\"version\":$PAYLOAD_VERSION,\"protocol\":2}"
    }

    /**
     * 本机要随同步一起发出去的媒体文件（日记照片/视频 + 便便照片）。
     *
     * 数据库里存的是本机绝对路径，对方机器上没有，所以媒体必须单独走文件传输，
     * 只把「文件名」写进 JSON 当对应关系。没勾选「图片/视频」时不发。
     */
    suspend fun collectMediaFiles(include: Set<String> = SyncContent.ALL): List<java.io.File> {
        val result = ArrayList<java.io.File>()
        if (SyncContent.MEDIA !in include) return result
        try {
            if (SyncContent.DIARY in include) {
                diaryDao.allForSync().forEach { entry ->
                    entry.mediaPaths?.split("|")?.forEach { p ->
                        val path = p.trim()
                        if (path.isNotEmpty()) result.add(java.io.File(path))
                    }
                }
            }
            if (SyncContent.DIAPER in include) {
                diaperDao.allForSync().forEach { d ->
                    d.photoPath?.trim()?.takeIf { it.isNotEmpty() }?.let {
                        result.add(java.io.File(it))
                    }
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "collectMediaFiles failed", t)
        }
        return result
    }

    /**
     * 媒体落盘之后，把本机路径写回对应的日记 / 便便记录。
     *
     * 对应关系是「syncId → 文件名列表」：[remoteJson] 里带着对方记录引用了哪些文件，
     * [mapping] 是文件名 → 本机路径。已经在本机的记录也会补上缺失的图。
     *
     * @return 补上媒体的记录数
     */
    suspend fun applyIncomingMedia(remoteJson: String, mapping: Map<String, String>): Int {
        if (mapping.isEmpty()) return 0
        val root = try {
            JSONObject(remoteJson)
        } catch (t: Throwable) {
            Log.w(TAG, "applyIncomingMedia parse failed", t)
            return 0
        }
        var applied = 0
        root.optJSONArray("diary")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val syncId = o.syncIdOrNull() ?: continue
                val names = o.optString("mediaNames").takeIf { it.isNotBlank() } ?: continue
                val incoming = names.split("|")
                    .mapNotNull { mapping[it.trim()] }
                    .filter { it.isNotBlank() }
                if (incoming.isEmpty()) continue
                val local = diaryDao.bySyncId(syncId) ?: continue
                val existing = local.mediaPaths?.split("|")
                    ?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
                val merged = (existing + incoming).distinct()
                if (merged.size == existing.size) continue
                diaryDao.updateMediaPaths(syncId, merged.joinToString("|"))
                applied++
            }
        }
        root.optJSONArray("diapers")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val syncId = o.syncIdOrNull() ?: continue
                val name = o.optString("photoName").takeIf { it.isNotBlank() } ?: continue
                val path = mapping[name.trim()] ?: continue
                val local = diaperDao.bySyncId(syncId) ?: continue
                if (local.photoPath == path) continue
                diaperDao.updatePhotoPath(syncId, path)
                applied++
            }
        }
        Log.d(TAG, "applyIncomingMedia: $applied records updated")
        return applied
    }

    /** 合并对方的数据，返回新增总条数。整个操作在一个事务里。 */
    suspend fun merge(remoteJson: String): Int {
        val root = try {
            JSONObject(remoteJson)
        } catch (t: Throwable) {
            Log.e(TAG, "parse remote json failed", t)
            return 0
        }
        var added = 0
        db.withTransaction {
            added += mergeArray(root.optJSONArray("feedings")) { o ->
                val syncId = o.syncIdOrNull() ?: return@mergeArray false
                if (feedingDao.allSyncIds().contains(syncId)) return@mergeArray false
                // 对方的「计时中」不能搬过来：本机没在计时，搬过来只会多出一个
                // 跑了几十小时的「正在喂奶中」。按「到此为止」收尾。
                val rawStart = o.optLong("startTime", 0L)
                val rawEnd = o.optLong("endTime", 0L)
                feedingDao.insertIgnore(
                    Feeding(
                        childId = o.optLong("childId", 1L),
                        timestamp = o.optLong("timestamp", 0L),
                        type = o.optString("type", "bottle"),
                        amountMl = o.optIntOrNull("amountMl"),
                        leftDurationSec = o.optIntOrNull("leftDurationSec"),
                        rightDurationSec = o.optIntOrNull("rightDurationSec"),
                        startTime = rawStart,
                        endTime = if (rawStart > 0L && rawEnd <= 0L) rawStart else rawEnd,
                        lastSwitchAt = o.optLong("lastSwitchAt", 0L),
                        pausedAt = o.optLong("pausedAt", 0L),
                        elapsedSec = o.optInt("elapsedSec", 0),
                        milkType = o.optStringOrNull("milkType"),
                        syncId = syncId
                    )
                ) != -1L
            }
            added += mergeArray(root.optJSONArray("sleeps")) { o ->
                val syncId = o.syncIdOrNull() ?: return@mergeArray false
                if (sleepDao.allSyncIds().contains(syncId)) return@mergeArray false
                val rawStart = o.optLong("startTime", 0L)
                val rawEnd = o.optLong("endTime", 0L)
                sleepDao.insertIgnore(
                    SleepRecord(
                        childId = o.optLong("childId", 1L),
                        timestamp = o.optLong("timestamp", 0L),
                        durationMinutes = o.optInt("durationMinutes", 0),
                        startTime = rawStart,
                        // 同上：对方还在睡的进行中记录，导入时按「已经醒来」处理
                        endTime = if (rawStart > 0L && rawEnd <= 0L) rawStart else rawEnd,
                        note = o.optStringOrNull("note"),
                        syncId = syncId
                    )
                ) != -1L
            }
            added += mergeArray(root.optJSONArray("diapers")) { o ->
                val syncId = o.syncIdOrNull() ?: return@mergeArray false
                if (diaperDao.allSyncIds().contains(syncId)) return@mergeArray false
                diaperDao.insertIgnore(
                    DiaperRecord(
                        childId = o.optLong("childId", 1L),
                        timestamp = o.optLong("timestamp", 0L),
                        type = o.optString("type", "小便"),
                        stoolColor = o.optStringOrNull("stoolColor"),
                        stoolAmount = o.optStringOrNull("stoolAmount"),
                        stoolConsistency = o.optStringOrNull("stoolConsistency"),
                        // 照片路径先置空：媒体阶段落盘后再按 syncId 写回来
                        photoPath = null,
                        syncId = syncId
                    )
                ) != -1L
            }
            added += mergeArray(root.optJSONArray("weights")) { o ->
                val syncId = o.syncIdOrNull() ?: return@mergeArray false
                if (weightDao.allSyncIds().contains(syncId)) return@mergeArray false
                weightDao.insertIgnore(
                    Weight(
                        childId = o.optLong("childId", 1L),
                        timestamp = o.optLong("timestamp", 0L),
                        weightKg = o.optDouble("weightKg", 0.0).toFloat(),
                        heightCm = if (o.has("heightCm") && !o.isNull("heightCm")) {
                            o.optDouble("heightCm").toFloat()
                        } else null,
                        syncId = syncId
                    )
                ) != -1L
            }
            added += mergeArray(root.optJSONArray("diary")) { o ->
                val syncId = o.syncIdOrNull() ?: return@mergeArray false
                if (diaryDao.allSyncIds().contains(syncId)) return@mergeArray false
                diaryDao.insertIgnore(
                    DiaryEntry(
                        childId = o.optLong("childId", 1L),
                        timestamp = o.optLong("timestamp", 0L),
                        textContent = o.optStringOrNull("textContent"),
                        // 图片/视频先置空，媒体阶段落盘后按 syncId 写回本机路径
                        mediaPaths = null,
                        isMilestone = o.optBoolean("isMilestone", false),
                        syncId = syncId
                    )
                ) != -1L
            }
            added += mergeArray(root.optJSONArray("reminders")) { o ->
                val syncId = o.syncIdOrNull() ?: return@mergeArray false
                if (reminderDao.allSyncIds().contains(syncId)) return@mergeArray false
                reminderDao.insertIgnore(
                    ReminderItem(
                        childId = o.optLong("childId", 1L),
                        type = o.optString("type", "疫苗"),
                        title = o.optString("title", ""),
                        dueDate = o.optLong("dueDate", 0L),
                        status = o.optString("status", "pending"),
                        sourceNote = o.optStringOrNull("sourceNote"),
                        advanceMinutes = o.optInt("advanceMinutes", 0),
                        syncId = syncId
                    )
                ) != -1L
            }
            added += mergeArray(root.optJSONArray("health")) { o ->
                val syncId = o.syncIdOrNull() ?: return@mergeArray false
                if (healthDao.allSyncIds().contains(syncId)) return@mergeArray false
                healthDao.insertIgnore(
                    HealthRecord(
                        childId = o.optLong("childId", 1L),
                        timestamp = o.optLong("timestamp", 0L),
                        type = o.optString("type", "体温"),
                        value = o.optDouble("value", 0.0).toFloat(),
                        note = o.optStringOrNull("note"),
                        syncId = syncId
                    )
                ) != -1L
            }
        }
        Log.d(TAG, "merge done, added=$added")
        return added
    }

    /** 遍历数组，单条失败不影响其余。 */
    private suspend inline fun mergeArray(
        array: JSONArray?,
        crossinline handle: suspend (JSONObject) -> Boolean
    ): Int {
        if (array == null) return 0
        var count = 0
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            try {
                if (handle(o)) count++
            } catch (t: Throwable) {
                Log.w(TAG, "skip one record: ${t.message}")
            }
        }
        return count
    }

    // ---------------- 序列化辅助 ----------------

    private fun JSONObject.syncIdOrNull(): String? =
        optString("syncId").takeIf { it.isNotBlank() && it != "null" }

    private fun JSONObject.optStringOrNull(key: String): String? = when {
        !has(key) || isNull(key) -> null
        else -> optString(key).takeIf { it.isNotBlank() && it != "null" }
    }

    private fun JSONObject.optIntOrNull(key: String): Int? = when {
        !has(key) || isNull(key) -> null
        else -> optInt(key)
    }

    private fun Feeding.toJson(): JSONObject = JSONObject().apply {
        put("syncId", syncId)
        put("childId", childId)
        put("timestamp", timestamp)
        put("type", type)
        put("amountMl", amountMl ?: JSONObject.NULL)
        put("leftDurationSec", leftDurationSec ?: JSONObject.NULL)
        put("rightDurationSec", rightDurationSec ?: JSONObject.NULL)
        put("startTime", startTime)
        put("endTime", endTime)
        put("lastSwitchAt", lastSwitchAt)
        put("pausedAt", pausedAt)
        put("elapsedSec", elapsedSec)
        put("milkType", milkType ?: JSONObject.NULL)
    }

    private fun SleepRecord.toJson(): JSONObject = JSONObject().apply {
        put("syncId", syncId)
        put("childId", childId)
        put("timestamp", timestamp)
        put("durationMinutes", durationMinutes)
        put("startTime", startTime)
        put("endTime", endTime)
        put("note", note ?: JSONObject.NULL)
    }

    private fun DiaperRecord.toJson(): JSONObject = JSONObject().apply {
        put("syncId", syncId)
        put("childId", childId)
        put("timestamp", timestamp)
        put("type", type)
        put("stoolColor", stoolColor ?: JSONObject.NULL)
        put("stoolAmount", stoolAmount ?: JSONObject.NULL)
        put("stoolConsistency", stoolConsistency ?: JSONObject.NULL)
        // 只发文件名；照片本体在媒体阶段单独传
        put("photoName", photoPath?.let { java.io.File(it).name } ?: "")
    }

    private fun Weight.toJson(): JSONObject = JSONObject().apply {
        put("syncId", syncId)
        put("childId", childId)
        put("timestamp", timestamp)
        put("weightKg", weightKg.toDouble())
        put("heightCm", heightCm?.toDouble() ?: JSONObject.NULL)
    }

    private fun DiaryEntry.toJson(): JSONObject = JSONObject().apply {
        put("syncId", syncId)
        put("childId", childId)
        put("timestamp", timestamp)
        put("textContent", textContent ?: JSONObject.NULL)
        put("isMilestone", isMilestone)
        // 只发文件名（对方机器没有本机路径）；图片/视频本体走媒体阶段
        put(
            "mediaNames",
            mediaPaths
                ?.split("|")
                ?.map { java.io.File(it.trim()).name }
                ?.filter { it.isNotBlank() }
                ?.joinToString("|")
                ?: ""
        )
    }

    private fun ReminderItem.toJson(): JSONObject = JSONObject().apply {
        put("syncId", syncId)
        put("childId", childId)
        put("type", type)
        put("title", title)
        put("dueDate", dueDate)
        put("status", status)
        put("sourceNote", sourceNote ?: JSONObject.NULL)
        put("advanceMinutes", advanceMinutes)
    }

    private fun HealthRecord.toJson(): JSONObject = JSONObject().apply {
        put("syncId", syncId)
        put("childId", childId)
        put("timestamp", timestamp)
        put("type", type)
        put("value", value.toDouble())
        put("note", note ?: JSONObject.NULL)
    }
}
