package com.example.xiaoouou.sync

import com.example.xiaoouou.data.BabyDatabase
import com.example.xiaoouou.data.entity.Feeding
import kotlinx.coroutines.flow.first
import kotlin.math.abs

/**
 * 疑似重复检测。
 *
 * 规则（按产品要求）：同一宝宝、同一类型、时间差 ≤ 60 秒，就标成"疑似重复"。
 * **绝不自动物理删除**，只给出候选，由用户点"保留哪条"后再软删另一条。
 */
data class DupCandidate(
    val entity: String,
    val keepSyncId: String,
    val dropSyncId: String,
    val keepLabel: String,
    val dropLabel: String,
    /** 两条记录里较早的那个时间，用来分组展示 */
    val timestamp: Long
)

object DuplicateFinder {

    /** 60 秒窗口 */
    const val WINDOW_MS = 60_000L

    /**
     * 判定用的"事件时刻"。
     *
     * 不能只看 timestamp：两台手机各记一次同一次喂奶时，开始/结束时刻一样，
     * 但创建时刻可能差几十分钟（补记、同步落库时间不同），只看 timestamp 就漏判了。
     */
    private fun anchorOf(startTime: Long, endTime: Long, timestamp: Long): Long = when {
        startTime > 0L -> startTime
        endTime > 0L -> endTime
        else -> timestamp
    }

    private fun anchorOfFeeding(f: Feeding): Long = anchorOf(f.startTime, f.endTime, f.timestamp)

    /** 两段 [start,end] 是否高度重叠（重叠部分 ≥ 较短那段的一半）。 */
    private fun overlapRatio(
        aStart: Long, aEnd: Long, bStart: Long, bEnd: Long
    ): Double {
        val sa = if (aEnd > aStart) aStart else aEnd
        val ea = if (aEnd > aStart) aEnd else aStart
        val sb = if (bEnd > bStart) bStart else bEnd
        val eb = if (bEnd > bStart) bEnd else bStart
        val inter = minOf(ea, eb) - maxOf(sa, sb)
        if (inter <= 0L) return 0.0
        val shorter = minOf(ea - sa, eb - sb)
        if (shorter <= 0L) return 0.0
        return inter.toDouble() / shorter.toDouble()
    }

    suspend fun find(db: BabyDatabase): List<DupCandidate> {
        val out = ArrayList<DupCandidate>()

        // 喂奶：同宝宝 + 同类型 + 事件时刻 60 秒内或时间区间高度重叠 + 奶量/时长接近
        val feedings = db.feedingDao().observeAll().first()
            .filter { !it.deleted }
            .distinctBy { it.syncId }
            .sortedBy { anchorOfFeeding(it) }
        val usedFeeding = HashSet<Long>()
        feedings.forEachIndexed { i, a ->
            if (a.id in usedFeeding) return@forEachIndexed
            val b = feedings.drop(i + 1).firstOrNull { cand ->
                cand.id !in usedFeeding &&
                    cand.syncId != a.syncId &&
                    cand.childId == a.childId &&
                    cand.type == a.type &&
                    closeAmount(a, cand) &&
                    closeDuration(a, cand) &&
                    (
                        kotlin.math.abs(anchorOfFeeding(cand) - anchorOfFeeding(a)) <= WINDOW_MS ||
                            overlapRatio(a.startTime, a.endTime, cand.startTime, cand.endTime) >= 0.5
                        )
            } ?: return@forEachIndexed
            usedFeeding += a.id
            usedFeeding += b.id
            out += DupCandidate(
                entity = "feeding",
                keepSyncId = a.syncId,
                dropSyncId = b.syncId,
                keepLabel = feedingLabel(a),
                dropLabel = feedingLabel(b),
                timestamp = minOf(a.timestamp, b.timestamp)
            )
        }

        // 睡眠：同宝宝 + 事件时刻 60 秒内或区间重叠 + 时长接近
        val sleeps = db.sleepDao().observeAll().first()
            .filter { !it.deleted }
            .distinctBy { it.syncId }
            .sortedBy { it.startTime }
        val usedSleep = HashSet<Long>()
        sleeps.forEachIndexed { i, a ->
            if (a.id in usedSleep) return@forEachIndexed
            val b = sleeps.drop(i + 1).firstOrNull { cand ->
                cand.id !in usedSleep &&
                    cand.syncId != a.syncId &&
                    cand.childId == a.childId &&
                    kotlin.math.abs(cand.durationMinutes - a.durationMinutes) <= 10 &&
                    (
                        kotlin.math.abs(anchorOf(a.startTime, a.endTime, a.timestamp) -
                            anchorOf(cand.startTime, cand.endTime, cand.timestamp)) <= WINDOW_MS ||
                            overlapRatio(a.startTime, a.endTime, cand.startTime, cand.endTime) >= 0.5
                        )
            } ?: return@forEachIndexed
            usedSleep += a.id
            usedSleep += b.id
            out += DupCandidate(
                entity = "sleep",
                keepSyncId = a.syncId,
                dropSyncId = b.syncId,
                keepLabel = "睡眠 ${a.durationMinutes} 分",
                dropLabel = "睡眠 ${b.durationMinutes} 分",
                timestamp = minOf(a.timestamp, b.timestamp)
            )
        }

        // 便便：同宝宝 + 同类型 + 60 秒内
        val diapers = db.diaperRecordDao().observeAll().first()
            .filter { !it.deleted }
            .distinctBy { it.syncId }
            .sortedBy { it.timestamp }
        val usedDiaper = HashSet<Long>()
        diapers.forEachIndexed { i, a ->
            if (a.id in usedDiaper) return@forEachIndexed
            val b = diapers.drop(i + 1).firstOrNull { cand ->
                cand.id !in usedDiaper &&
                    cand.syncId != a.syncId &&
                    cand.childId == a.childId &&
                    cand.type == a.type &&
                    kotlin.math.abs(cand.timestamp - a.timestamp) <= WINDOW_MS
            } ?: return@forEachIndexed
            usedDiaper += a.id
            usedDiaper += b.id
            out += DupCandidate(
                entity = "diaper",
                keepSyncId = a.syncId,
                dropSyncId = b.syncId,
                keepLabel = a.type,
                dropLabel = b.type,
                timestamp = minOf(a.timestamp, b.timestamp)
            )
        }

        return out.sortedByDescending { it.timestamp }
    }

    private fun closeAmount(a: Feeding, b: Feeding): Boolean {
        val x = a.amountMl ?: 0
        val y = b.amountMl ?: 0
        if (x == 0 && y == 0) return true
        return abs(x - y) <= maxOf(10, kotlin.math.max(x, y) / 10)
    }

    private fun closeDuration(a: Feeding, b: Feeding): Boolean {
        val x = a.totalSeconds()
        val y = b.totalSeconds()
        if (x == 0 && y == 0) return true
        return abs(x - y) <= maxOf(60, kotlin.math.max(x, y) / 10)
    }

    private fun feedingLabel(f: Feeding): String {
        val amount = f.amountMl ?: 0
        val durMin = f.totalSeconds() / 60
        return when {
            f.type == "pump" -> "挤奶 ${amount}ml"
            amount > 0 -> "瓶喂 ${amount}ml"
            durMin > 0 -> "亲喂 ${durMin}分"
            else -> "亲喂"
        }
    }
}
