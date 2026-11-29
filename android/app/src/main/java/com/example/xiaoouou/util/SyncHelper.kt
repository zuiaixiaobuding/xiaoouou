package com.example.xiaoouou.util

import com.example.xiaoouou.data.BabyDatabase
import com.example.xiaoouou.data.entity.Child
import com.example.xiaoouou.data.entity.DiaperRecord
import com.example.xiaoouou.data.entity.DiaryEntry
import com.example.xiaoouou.data.entity.Feeding
import com.example.xiaoouou.data.entity.HealthRecord
import com.example.xiaoouou.data.entity.ReminderItem
import com.example.xiaoouou.data.entity.SleepRecord
import com.example.xiaoouou.data.entity.Weight
import kotlinx.coroutines.flow.first
import org.json.JSONObject

/**
 * 多机同步：把另一台手机的同步包「合并」进本机，而不是覆盖。
 *
 * 设计要点（多胞胎友好）：
 * 1. 宝宝按「昵称 + 出生日期」匹配，不是按 id——两台手机各自自增的 id 必然撞车。
 *    双胞胎生日相同但昵称不同，所以能正确区分成两个宝宝。
 * 2. 记录按内容指纹去重：同一条记录在两台手机都存在时只保留一份。
 * 3. 只增不删：本机独有的记录不会被同步包清掉。
 */
object SyncHelper {

    data class Result(
        val childrenMatched: Int = 0,
        val childrenAdded: Int = 0,
        val recordsAdded: Int = 0,
        val recordsSkipped: Int = 0
    ) {
        fun summary(): String = buildString {
            append("已合并：新增 $recordsAdded 条记录")
            if (recordsSkipped > 0) append("，跳过重复 $recordsSkipped 条")
            if (childrenAdded > 0) append("，新建 $childrenAdded 个宝宝")
            if (childrenMatched > 0) append("，匹配 $childrenMatched 个宝宝")
        }
    }

    /**
     * 把 [json]（另一台手机导出的备份/同步包）合并进 [db]。
     */
    suspend fun merge(db: BabyDatabase, json: String): Result {
        val root = JSONObject(json)
        val childrenArray = root.optJSONArray("children")
            ?: throw IllegalArgumentException("文件里没有宝宝信息，可能不是小欧欧的同步包")

        var matched = 0
        var childrenAdded = 0
        var added = 0
        var skipped = 0

        // 远端 childId -> 本机 childId
        val idMap = HashMap<Long, Long>()

        val localChildren = db.childDao().observeAll().first()

        for (i in 0 until childrenArray.length()) {
            val o = childrenArray.getJSONObject(i)
            val remoteId = o.optLong("id", -1L)
            val nickname = o.optString("nickname", "").trim()
            val birthDate = o.optLong("birthDate", 0L)
            val gender = o.optString("gender", "未知")

            // 昵称 + 生日都一致才算同一个宝宝
            val existing = localChildren.firstOrNull {
                it.nickname.trim() == nickname && it.birthDate == birthDate
            }
            if (existing != null) {
                idMap[remoteId] = existing.id
                matched++
            } else {
                val newId = db.childDao().insert(
                    Child(
                        nickname = nickname.ifBlank { "宝宝" },
                        birthDate = birthDate,
                        gender = gender,
                        avatarPath = null
                    )
                )
                idMap[remoteId] = newId
                childrenAdded++
            }
        }

        // ---------- 喂奶 ----------
        val localFeedings = HashMap<Long, MutableList<Feeding>>()
        for ((_, localId) in idMap) {
            localFeedings[localId] = db.feedingDao().observeByChild(localId).first().toMutableList()
        }
        forEachObject(root.optJSONArray("feedings")) { o ->
            val localId = idMap[o.optLong("childId")] ?: return@forEachObject
            // 对方的「计时中」不搬过来，否则本机会多出一个早就该结束的「正在喂奶中」
            val rawStart = o.optLong("startTime", 0L)
            val rawEnd = o.optLong("endTime", 0L)
            val f = Feeding(
                childId = localId,
                timestamp = o.optLong("timestamp"),
                type = o.optString("type", "bottle"),
                amountMl = o.optInt("amountMl", 0).takeIf { it > 0 },
                leftDurationSec = o.optInt("leftDurationSec", 0),
                rightDurationSec = o.optInt("rightDurationSec", 0),
                startTime = rawStart,
                endTime = if (rawStart > 0L && rawEnd <= 0L) rawStart else rawEnd,
                lastSwitchAt = 0L,
                milkType = o.optString("milkType", "").ifBlank { null }
            )
            val key = feedingKey(f)
            val list = localFeedings[localId] ?: mutableListOf()
            if (list.any { feedingKey(it) == key }) {
                skipped++
            } else {
                db.feedingDao().insert(f)
                list.add(f)
                localFeedings[localId] = list
                added++
            }
        }

        // ---------- 睡眠 ----------
        val localSleeps = HashMap<Long, MutableList<SleepRecord>>()
        for ((_, localId) in idMap) {
            localSleeps[localId] = db.sleepDao().observeByChild(localId).first().toMutableList()
        }
        forEachObject(root.optJSONArray("sleeps")) { o ->
            val localId = idMap[o.optLong("childId")] ?: return@forEachObject
            val rawStart = o.optLong("startTime", 0L)
            val rawEnd = o.optLong("endTime", 0L)
            val s = SleepRecord(
                childId = localId,
                timestamp = o.optLong("timestamp"),
                durationMinutes = o.optInt("durationMinutes"),
                startTime = rawStart,
                // 对方还在睡的进行中记录，导入时按「已经醒来」处理
                endTime = if (rawStart > 0L && rawEnd <= 0L) rawStart else rawEnd,
                note = o.optString("note", "").ifBlank { null }
            )
            val key = "${s.timestamp}|${s.durationMinutes}|${s.startTime}|${s.endTime}"
            val list = localSleeps[localId] ?: mutableListOf()
            if (list.any { "${it.timestamp}|${it.durationMinutes}|${it.startTime}|${it.endTime}" == key }) {
                skipped++
            } else {
                db.sleepDao().insert(s)
                list.add(s)
                localSleeps[localId] = list
                added++
            }
        }

        // ---------- 便便 ----------
        val localDiapers = HashMap<Long, MutableList<DiaperRecord>>()
        for ((_, localId) in idMap) {
            localDiapers[localId] = db.diaperRecordDao().observeByChild(localId).first().toMutableList()
        }
        forEachObject(root.optJSONArray("diapers")) { o ->
            val localId = idMap[o.optLong("childId")] ?: return@forEachObject
            val d = DiaperRecord(
                childId = localId,
                timestamp = o.optLong("timestamp"),
                type = o.optString("type", "尿"),
                stoolColor = o.optString("stoolColor", "").ifBlank { null },
                stoolAmount = o.optString("stoolAmount", "").ifBlank { null },
                stoolConsistency = o.optString("stoolConsistency", "").ifBlank { null }
            )
            val key = "${d.timestamp}|${d.type}|${d.stoolColor}|${d.stoolConsistency}"
            val list = localDiapers[localId] ?: mutableListOf()
            if (list.any { "${it.timestamp}|${it.type}|${it.stoolColor}|${it.stoolConsistency}" == key }) {
                skipped++
            } else {
                db.diaperRecordDao().insert(d)
                list.add(d)
                localDiapers[localId] = list
                added++
            }
        }

        // ---------- 体重/身高 ----------
        val localWeights = HashMap<Long, MutableList<Weight>>()
        for ((_, localId) in idMap) {
            localWeights[localId] = db.weightDao().observeByChild(localId).first().toMutableList()
        }
        forEachObject(root.optJSONArray("weights")) { o ->
            val localId = idMap[o.optLong("childId")] ?: return@forEachObject
            val w = Weight(
                childId = localId,
                timestamp = o.optLong("timestamp"),
                weightKg = o.optDouble("weightKg", 0.0).toFloat(),
                heightCm = o.optDouble("heightCm", 0.0).toFloat().takeIf { it > 0f }
            )
            val key = "${w.timestamp}|${w.weightKg}|${w.heightCm}"
            val list = localWeights[localId] ?: mutableListOf()
            if (list.any { "${it.timestamp}|${it.weightKg}|${it.heightCm}" == key }) {
                skipped++
            } else {
                db.weightDao().insert(w)
                list.add(w)
                localWeights[localId] = list
                added++
            }
        }

        // ---------- 健康 ----------
        val localHealth = HashMap<Long, MutableList<HealthRecord>>()
        for ((_, localId) in idMap) {
            localHealth[localId] = db.healthDao().observeByChild(localId).first().toMutableList()
        }
        forEachObject(root.optJSONArray("health")) { o ->
            val localId = idMap[o.optLong("childId")] ?: return@forEachObject
            val h = HealthRecord(
                childId = localId,
                timestamp = o.optLong("timestamp"),
                type = o.optString("type", "temp"),
                value = o.optDouble("value", 0.0).toFloat(),
                note = o.optString("note", "").ifBlank { null }
            )
            val key = "${h.timestamp}|${h.type}|${h.value}|${h.note}"
            val list = localHealth[localId] ?: mutableListOf()
            if (list.any { "${it.timestamp}|${it.type}|${it.value}|${it.note}" == key }) {
                skipped++
            } else {
                db.healthDao().insert(h)
                list.add(h)
                localHealth[localId] = list
                added++
            }
        }

        // ---------- 提醒 ----------
        val localReminders = HashMap<Long, MutableList<ReminderItem>>()
        for ((_, localId) in idMap) {
            localReminders[localId] = db.reminderItemDao().observeByChild(localId).first().toMutableList()
        }
        forEachObject(root.optJSONArray("reminders")) { o ->
            val localId = idMap[o.optLong("childId")] ?: return@forEachObject
            val r = ReminderItem(
                childId = localId,
                type = o.optString("type", "vaccine"),
                title = o.optString("title", "提醒"),
                dueDate = o.optLong("dueDate"),
                status = o.optString("status", "pending"),
                sourceNote = o.optString("sourceNote", "").ifBlank { null },
                advanceMinutes = o.optInt("advanceMinutes", 0)
            )
            val key = "${r.dueDate}|${r.title}|${r.type}"
            val list = localReminders[localId] ?: mutableListOf()
            if (list.any { "${it.dueDate}|${it.title}|${it.type}" == key }) {
                skipped++
            } else {
                db.reminderItemDao().insert(r)
                list.add(r)
                localReminders[localId] = list
                added++
            }
        }

        // ---------- 日记（只同步文字；图片/视频走局域网同步） ----------
        val localDiaries = HashMap<Long, MutableList<DiaryEntry>>()
        for ((_, localId) in idMap) {
            localDiaries[localId] = db.diaryEntryDao().observeByChild(localId).first().toMutableList()
        }
        forEachObject(root.optJSONArray("diaries")) { o ->
            val localId = idMap[o.optLong("childId")] ?: return@forEachObject
            val e = DiaryEntry(
                childId = localId,
                timestamp = o.optLong("timestamp"),
                textContent = o.optString("textContent", "").ifBlank { null },
                // 对方的图片路径在本机不存在，带上就是一块「媒体不可用」
                mediaPaths = null,
                isMilestone = o.optBoolean("isMilestone", false)
            )
            val key = "${e.timestamp}|${e.textContent}|${e.isMilestone}"
            val list = localDiaries[localId] ?: mutableListOf()
            if (list.any { "${it.timestamp}|${it.textContent}|${it.isMilestone}" == key }) {
                skipped++
            } else {
                db.diaryEntryDao().insert(e)
                list.add(e)
                localDiaries[localId] = list
                added++
            }
        }

        return Result(matched, childrenAdded, added, skipped)
    }

    private fun feedingKey(f: Feeding): String =
        "${f.timestamp}|${f.type}|${f.amountMl}|${f.leftDurationSec}|${f.rightDurationSec}" +
            "|${f.startTime}|${f.endTime}"

    private inline fun forEachObject(
        array: org.json.JSONArray?,
        action: (JSONObject) -> Unit
    ) {
        if (array == null) return
        for (i in 0 until array.length()) {
            runCatching { action(array.getJSONObject(i)) }
        }
    }
}
