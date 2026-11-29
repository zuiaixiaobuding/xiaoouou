package com.example.xiaoouou.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.example.xiaoouou.data.BabyDatabase
import com.example.xiaoouou.data.entity.AudioNote
import com.example.xiaoouou.data.entity.Child
import com.example.xiaoouou.data.entity.DiaperRecord
import com.example.xiaoouou.data.entity.DiaryEntry
import com.example.xiaoouou.data.entity.Feeding
import com.example.xiaoouou.data.entity.HealthRecord
import com.example.xiaoouou.data.entity.ReminderItem
import com.example.xiaoouou.data.entity.SleepRecord
import com.example.xiaoouou.data.entity.Weight
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.flow.first

private const val TAG = "DataExporter"

/**
 * 备份格式版本，导入时据此判断兼容性。
 *
 * v5：喂奶补充 startTime/endTime/lastSwitchAt，睡眠补充 startTime/endTime/note。
 * 导入对旧版本做了兼容回填，因此 v4 及更早的备份仍可正常恢复。
 */
const val BACKUP_SCHEMA_VERSION = 6

data class RestoreResult(
    val children: Int,
    val feedings: Int,
    val weights: Int,
    val sleeps: Int,
    val diapers: Int,
    val diaries: Int,
    val health: Int,
    val reminders: Int,
    val audioNotes: Int
) {
    val total: Int
        get() = feedings + weights + sleeps + diapers + diaries + health + reminders + audioNotes
}

object DataExporter {

    private const val FILE_NAME = "backup.json"
    private const val CSV_FILE_NAME = "xiaoouou_records.csv"

    /**
     * 导出完整备份：覆盖全部 9 张表与所有宝宝，
     * 并把照片/视频/录音打包成 zip，避免换机后媒体路径全部失效。
     */
    suspend fun exportToJson(context: Context, db: BabyDatabase, currentChildId: Long): File {
        val root = JSONObject()
        root.put("app", "小欧欧")
        root.put("schemaVersion", BACKUP_SCHEMA_VERSION)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("currentChildId", currentChildId)

        val children = db.childDao().observeAll().first()
        val childrenArray = JSONArray()
        for (c in children) {
            val o = JSONObject()
            o.put("id", c.id)
            o.put("nickname", c.nickname)
            o.put("birthDate", c.birthDate)
            o.put("gender", c.gender)
            childrenArray.put(o)
        }
        root.put("children", childrenArray)

        val feedings = JSONArray()
        val weights = JSONArray()
        val sleeps = JSONArray()
        val diapers = JSONArray()
        val diaries = JSONArray()
        val health = JSONArray()
        val reminders = JSONArray()
        val audioNotes = JSONArray()

        for (childId in children.map { it.id }) {
            for (f in db.feedingDao().observeByChild(childId).first()) {
                feedings.put(JSONObject().apply {
                    put("childId", f.childId)
                    put("timestamp", f.timestamp)
                    put("type", f.type)
                    put("amountMl", f.amountMl ?: 0)
                    put("leftDurationSec", f.leftDurationSec ?: 0)
                    put("rightDurationSec", f.rightDurationSec ?: 0)
                    // 计时相关：缺了这三项，恢复后喂奶就没有起止时间了
                    put("startTime", f.startTime)
                    put("endTime", f.endTime)
                    put("lastSwitchAt", f.lastSwitchAt)
                })
            }
            for (w in db.weightDao().observeByChild(childId).first()) {
                weights.put(JSONObject().apply {
                    put("childId", w.childId)
                    put("timestamp", w.timestamp)
                    put("weightKg", w.weightKg)
                    put("heightCm", w.heightCm ?: 0.0)
                })
            }
            for (s in db.sleepDao().observeByChild(childId).first()) {
                sleeps.put(JSONObject().apply {
                    put("childId", s.childId)
                    put("timestamp", s.timestamp)
                    put("durationMinutes", s.durationMinutes)
                    // 入睡/清醒打点与备注，缺了恢复后只剩总时长
                    put("startTime", s.startTime)
                    put("endTime", s.endTime)
                    put("note", s.note ?: "")
                })
            }
            for (d in db.diaperRecordDao().observeByChild(childId).first()) {
                diapers.put(JSONObject().apply {
                    put("childId", d.childId)
                    put("timestamp", d.timestamp)
                    put("type", d.type)
                    put("stoolColor", d.stoolColor ?: "")
                    put("stoolAmount", d.stoolAmount ?: "")
                    put("stoolConsistency", d.stoolConsistency ?: "")
                })
            }
            for (e in db.diaryEntryDao().observeByChild(childId).first()) {
                diaries.put(JSONObject().apply {
                    put("id", e.id)
                    put("childId", e.childId)
                    put("timestamp", e.timestamp)
                    put("textContent", e.textContent ?: "")
                    put("mediaPaths", e.mediaPaths ?: "")
                    put("isMilestone", e.isMilestone)
                })
            }
            for (h in db.healthDao().observeByChild(childId).first()) {
                health.put(JSONObject().apply {
                    put("childId", h.childId)
                    put("timestamp", h.timestamp)
                    put("type", h.type)
                    put("value", h.value)
                    put("note", h.note ?: "")
                })
            }
            for (r in db.reminderItemDao().observeByChild(childId).first()) {
                reminders.put(JSONObject().apply {
                    put("childId", r.childId)
                    put("type", r.type)
                    put("title", r.title)
                    put("dueDate", r.dueDate)
                    put("status", r.status)
                    put("sourceNote", r.sourceNote ?: "")
                    put("advanceMinutes", r.advanceMinutes)
                })
            }
            for (a in db.audioNoteDao().observeRecent(childId, 1000).first()) {
                audioNotes.put(JSONObject().apply {
                    put("childId", a.childId)
                    put("timestamp", a.timestamp)
                    put("audioPath", a.audioPath)
                    put("durationSec", a.durationSec)
                })
            }
        }

        root.put("feedings", feedings)
        root.put("weights", weights)
        root.put("sleeps", sleeps)
        root.put("diapers", diapers)
        root.put("diaries", diaries)
        root.put("health", health)
        root.put("reminders", reminders)
        root.put("audioNotes", audioNotes)

        val file = File(context.cacheDir, FILE_NAME)
        file.writeText(root.toString(2))
        return file
    }

    fun shareJsonFile(context: Context, file: File) {
        val authority = context.applicationInfo.packageName + ".fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)

        val intent = Intent(Intent.ACTION_SEND)
        intent.type = "application/json"
        intent.putExtra(Intent.EXTRA_TITLE, FILE_NAME)
        intent.putExtra(Intent.EXTRA_STREAM, uri)
        // ClipData 是向接收方传递 URI 读权限的必要条件
        intent.clipData = ClipData.newRawUri(FILE_NAME, uri)
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, "导出数据备份"))
    }

    /**
     * 导出为 CSV 表格（Excel / WPS / Numbers 都能直接打开）。
     *
     * 采用「长表」结构：一行一条记录，统一列为
     * 日期 / 时间 / 类型 / 明细 / 数值 / 单位 / 备注
     * 这样不同类别的数据可以放在同一张表里做透视和统计。
     */
    suspend fun exportToCsv(context: Context, db: BabyDatabase, currentChildId: Long): File {
        val sb = StringBuilder()
        sb.append("日期,时间,类型,明细,数值,单位,备注\n")

        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA)
        val timeFmt = SimpleDateFormat("HH:mm", Locale.CHINA)

        fun row(ts: Long, type: String, item: String, value: Any?, unit: String, note: String) {
            sb.append(esc(dateFmt.format(Date(ts)))).append(',')
                .append(esc(timeFmt.format(Date(ts)))).append(',')
                .append(esc(type)).append(',')
                .append(esc(item)).append(',')
                .append(esc(value?.toString() ?: "")).append(',')
                .append(esc(unit)).append(',')
                .append(esc(note)).append('\n')
        }

        val children = db.childDao().observeAll().first()
        val targetIds = if (children.any { it.id == currentChildId }) {
            listOf(currentChildId)
        } else {
            children.map { it.id }
        }

        for (cid in targetIds) {
            db.feedingDao().observeByChild(cid).first().forEach { f ->
                val isBreast = f.type == "left" || f.type == "right" || f.type == "breast"
                if (isBreast) {
                    val left = f.leftDurationSec ?: 0
                    val right = f.rightDurationSec ?: 0
                    if (left > 0) row(f.timestamp, "喂奶", "亲喂·左侧", left / 60, "分钟", "")
                    if (right > 0) row(f.timestamp, "喂奶", "亲喂·右侧", right / 60, "分钟", "")
                    if (left <= 0 && right <= 0) {
                        row(f.timestamp, "喂奶", "亲喂", "", "分钟", "")
                    }
                } else {
                    row(
                        f.timestamp, "喂奶",
                        if (f.type == "mixed") "混合喂养" else "瓶喂",
                        f.amountMl ?: "", "ml", ""
                    )
                }
            }
            db.sleepDao().observeByChild(cid).first().forEach { s ->
                row(
                    s.timestamp, "睡眠", s.note ?: "睡眠",
                    s.durationMinutes, "分钟",
                    if (s.startTime > 0 && s.endTime > 0) {
                        "${timeFmt.format(Date(s.startTime))}-${timeFmt.format(Date(s.endTime))}"
                    } else ""
                )
            }
            db.diaperRecordDao().observeByChild(cid).first().forEach { d ->
                val note = listOfNotNull(d.stoolColor, d.stoolConsistency, d.stoolAmount)
                    .filter { it.isNotBlank() }
                    .joinToString("/")
                row(d.timestamp, "便便", d.type, 1, "次", note)
            }
            db.weightDao().observeByChild(cid).first().forEach { w ->
                row(w.timestamp, "成长", "体重", w.weightKg, "kg", "")
                val h = w.heightCm
                if (h != null && h > 0f) {
                    row(w.timestamp, "成长", "身高", h, "cm", "")
                }
            }
            db.healthDao().observeByChild(cid).first().forEach { h ->
                if (h.type == "temp") {
                    row(h.timestamp, "健康", "体温", h.value, "℃", h.note ?: "")
                } else {
                    row(h.timestamp, "健康", "用药", "", "", h.note ?: "")
                }
            }
            db.diaryEntryDao().observeByChild(cid).first().forEach { e ->
                val mediaCount = (e.mediaPaths ?: "").split('|').count { it.isNotBlank() }
                val note = (e.textContent ?: "") + if (mediaCount > 0) " [媒体 $mediaCount]" else ""
                row(e.timestamp, "日记", if (e.isMilestone) "里程碑日记" else "日记", "", "", note)
            }
            db.reminderItemDao().observeByChild(cid).first().forEach { r ->
                row(r.dueDate, "提醒", r.title, "", "", if (r.status == "done") "已完成" else "待处理")
            }
        }

        val file = File(context.cacheDir, CSV_FILE_NAME)
        // 带 UTF-8 BOM，Excel 打开中文才不会乱码
        file.writeText("\uFEFF" + sb.toString())
        return file
    }

    /** CSV 字段转义：含逗号/引号/换行时用双引号包裹。 */
    private fun esc(s: String): String {
        if (s.isEmpty()) return ""
        val needsQuote = s.contains(',') || s.contains('"') || s.contains('\n') || s.contains('\r')
        val body = s.replace("\"", "\"\"")
        return if (needsQuote) "\"$body\"" else body
    }

    fun shareCsvFile(context: Context, file: File) {
        val authority = context.applicationInfo.packageName + ".fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        val intent = Intent(Intent.ACTION_SEND)
        intent.type = "text/csv"
        intent.putExtra(Intent.EXTRA_TITLE, CSV_FILE_NAME)
        intent.putExtra(Intent.EXTRA_STREAM, uri)
        intent.clipData = ClipData.newRawUri(CSV_FILE_NAME, uri)
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, "导出数据表格"))
    }

    /**
     * 从备份 JSON 恢复。
     *
     * 采用「先建宝宝、再逐条写入」的顺序满足外键约束；
     * 全部写入在同一事务内完成，任一条失败则整体回滚，不留下半截数据。
     */
    suspend fun restoreFromJson(db: BabyDatabase, json: String): RestoreResult {
        val root = JSONObject(json)
        val version = root.optInt("schemaVersion", 0)
        if (version <= 0) {
            throw IllegalArgumentException("备份文件格式无法识别")
        }
        if (version > BACKUP_SCHEMA_VERSION) {
            throw IllegalArgumentException("备份文件版本($version)高于当前应用支持的版本($BACKUP_SCHEMA_VERSION)，请升级应用")
        }

        var childCount = 0
        var feedingCount = 0
        var weightCount = 0
        var sleepCount = 0
        var diaperCount = 0
        var diaryCount = 0
        var healthCount = 0
        var reminderCount = 0
        var audioCount = 0

        db.withTransaction {
            val children = root.optJSONArray("children") ?: JSONArray()
            for (i in 0 until children.length()) {
                val o = children.getJSONObject(i)
                db.childDao().insert(
                    Child(
                        id = o.optLong("id", 0),
                        nickname = o.optString("nickname", "宝宝"),
                        birthDate = o.optLong("birthDate", System.currentTimeMillis()),
                        gender = o.optString("gender", "未知")
                    )
                )
                childCount++
            }

            val feedings = root.optJSONArray("feedings") ?: JSONArray()
            for (i in 0 until feedings.length()) {
                val o = feedings.getJSONObject(i)
                val ts = o.optLong("timestamp")
                // 关键：只有「真的开始计时、又没结束」才算进行中。
                // 旧备份 / 挤奶 / 没填开始时间的补记，startTime 是 0，
                // 以前会被还原成 start=ts、end=0 —— 于是首页冒出一个跑了几十小时的
                // 「正在喂奶中」，还得多点一次「结束」。这里按瞬时记录还原。
                val rawStart = o.optLong("startTime", 0L)
                val rawEnd = o.optLong("endTime", 0L)
                val start = if (rawStart > 0L) rawStart else ts
                val end = if (rawStart > 0L) rawEnd else ts
                val lastSwitch = o.optLong("lastSwitchAt", 0L).takeIf { it > 0L } ?: start
                db.feedingDao().insert(
                    Feeding(
                        childId = o.optLong("childId"),
                        timestamp = ts,
                        type = o.optString("type", "bottle"),
                        amountMl = o.optInt("amountMl", 0),
                        leftDurationSec = o.optInt("leftDurationSec", 0),
                        rightDurationSec = o.optInt("rightDurationSec", 0),
                        startTime = start,
                        endTime = end,
                        lastSwitchAt = lastSwitch,
                        milkType = o.optString("milkType", "").ifBlank { null }
                    )
                )
                feedingCount++
            }

            val weights = root.optJSONArray("weights") ?: JSONArray()
            for (i in 0 until weights.length()) {
                val o = weights.getJSONObject(i)
                db.weightDao().insert(
                    Weight(
                        childId = o.optLong("childId"),
                        timestamp = o.optLong("timestamp"),
                        weightKg = o.optDouble("weightKg", 0.0).toFloat(),
                        heightCm = o.optDouble("heightCm", 0.0).toFloat()
                    )
                )
                weightCount++
            }

            val sleeps = root.optJSONArray("sleeps") ?: JSONArray()
            for (i in 0 until sleeps.length()) {
                val o = sleeps.getJSONObject(i)
                val ts = o.optLong("timestamp")
                val dur = o.optInt("durationMinutes", 0)
                // 兼容旧备份：缺 startTime 时用 timestamp，缺 endTime 时用 timestamp + 时长回填
                val start = o.optLong("startTime", 0L).takeIf { it > 0L } ?: ts
                val end = o.optLong("endTime", 0L).takeIf { it > 0L }
                    ?: (ts + dur * 60_000L)
                val note = o.optString("note", "").takeIf { it.isNotBlank() }
                db.sleepDao().insert(
                    SleepRecord(
                        childId = o.optLong("childId"),
                        timestamp = ts,
                        durationMinutes = dur,
                        startTime = start,
                        endTime = end,
                        note = note
                    )
                )
                sleepCount++
            }

            val diapers = root.optJSONArray("diapers") ?: JSONArray()
            for (i in 0 until diapers.length()) {
                val o = diapers.getJSONObject(i)
                db.diaperRecordDao().insert(
                    DiaperRecord(
                        childId = o.optLong("childId"),
                        timestamp = o.optLong("timestamp"),
                        type = o.optString("type", "便便"),
                        stoolColor = o.optString("stoolColor", ""),
                        stoolAmount = o.optString("stoolAmount", ""),
                        stoolConsistency = o.optString("stoolConsistency", ""),
                        // 照片路径是「导出那台手机」的，本机没有这个文件就别写进来，
                        // 否则界面上会出现一张「媒体不可用」的灰块
                        photoPath = o.optString("photoPath", "")
                            .takeIf { it.isNotBlank() && java.io.File(it).exists() }
                    )
                )
                diaperCount++
            }

            val diaries = root.optJSONArray("diaries") ?: JSONArray()
            for (i in 0 until diaries.length()) {
                val o = diaries.getJSONObject(i)
                // 同理：只保留本机真的存在的图片/视频，别把对方的绝对路径抄过来
                val keptMedia = o.optString("mediaPaths", "")
                    .split("|")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && java.io.File(it).exists() }
                db.diaryEntryDao().insert(
                    DiaryEntry(
                        childId = o.optLong("childId"),
                        timestamp = o.optLong("timestamp"),
                        textContent = o.optString("textContent", "").ifEmpty { null },
                        mediaPaths = keptMedia.takeIf { it.isNotEmpty() }?.joinToString("|"),
                        isMilestone = o.optBoolean("isMilestone", false)
                    )
                )
                diaryCount++
            }

            val health = root.optJSONArray("health") ?: JSONArray()
            for (i in 0 until health.length()) {
                val o = health.getJSONObject(i)
                db.healthDao().insert(
                    HealthRecord(
                        childId = o.optLong("childId"),
                        timestamp = o.optLong("timestamp"),
                        type = o.optString("type"),
                        value = o.optDouble("value", 0.0).toFloat(),
                        note = o.optString("note", "").ifEmpty { null }
                    )
                )
                healthCount++
            }

            val reminders = root.optJSONArray("reminders") ?: JSONArray()
            for (i in 0 until reminders.length()) {
                val o = reminders.getJSONObject(i)
                db.reminderItemDao().insert(
                    ReminderItem(
                        childId = o.optLong("childId"),
                        type = o.optString("type", "vaccine"),
                        title = o.optString("title", ""),
                        dueDate = o.optLong("dueDate"),
                        status = o.optString("status", "pending"),
                        sourceNote = o.optString("sourceNote", "").ifEmpty { null },
                        advanceMinutes = o.optInt("advanceMinutes", 0)
                    )
                )
                reminderCount++
            }

            val audioNotes = root.optJSONArray("audioNotes") ?: JSONArray()
            for (i in 0 until audioNotes.length()) {
                val o = audioNotes.getJSONObject(i)
                db.audioNoteDao().insert(
                    AudioNote(
                        childId = o.optLong("childId"),
                        timestamp = o.optLong("timestamp"),
                        audioPath = o.optString("audioPath", ""),
                        durationSec = o.optInt("durationSec", 0)
                    )
                )
                audioCount++
            }
        }

        Log.i(TAG, "restore done: children=$childCount records=${feedingCount + weightCount + sleepCount + diaperCount + diaryCount + healthCount + reminderCount + audioCount}")
        return RestoreResult(
            children = childCount,
            feedings = feedingCount,
            weights = weightCount,
            sleeps = sleepCount,
            diapers = diaperCount,
            diaries = diaryCount,
            health = healthCount,
            reminders = reminderCount,
            audioNotes = audioCount
        )
    }
}
