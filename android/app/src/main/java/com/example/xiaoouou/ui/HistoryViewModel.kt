package com.example.xiaoouou.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xiaoouou.data.SettingsRepository
import com.example.xiaoouou.data.dao.DiaperRecordDao
import com.example.xiaoouou.data.dao.FeedingDao
import com.example.xiaoouou.data.dao.SleepDao
import com.example.xiaoouou.data.dao.WeightDao
import com.example.xiaoouou.data.entity.DiaperRecord
import com.example.xiaoouou.data.entity.Feeding
import com.example.xiaoouou.data.entity.SleepRecord
import com.example.xiaoouou.data.entity.Weight
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 时间轴上的记录类别，用于配色与图标。 */
enum class HistoryKind { FEEDING, SLEEP, DIAPER, GROWTH }

/**
 * 时间轴条目。
 *
 * [source] 保存原始实体，删除时直接交给对应 DAO，
 * 避免为了删除再去按 id 反查。
 */
data class HistoryItem(
    val id: Long,
    val timestamp: Long,
    val kind: HistoryKind,
    val title: String,
    val description: String,
    val source: Any,
    /**
     * 活动「结束」的时刻，用于计算「多久之前」。
     *
     * 喂奶/睡眠有起止时间时，与首页保持一致按结束时间算；
     * 其余类型等于 [timestamp]。
     */
    val endAt: Long = timestamp,
    /**
     * 标题行是否隐藏具体时刻。
     *
     * 喂奶这类在描述里已经带「13:04 → 12:32」区间的记录，标题再写一遍时刻就重复了，
     * 只留相对时间即可。
     */
    val hideClock: Boolean = false
)

class HistoryViewModel(
    private val feedingDao: FeedingDao,
    private val weightDao: WeightDao,
    private val sleepDao: SleepDao,
    private val diaperDao: DiaperRecordDao,
    private val childDao: com.example.xiaoouou.data.dao.ChildDao,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val timeline: StateFlow<List<HistoryItem>> = settingsRepository.currentChildIdFlow
        .flatMapLatest { childId ->
            combine(
                feedingDao.observeByChild(childId),
                weightDao.observeByChild(childId),
                sleepDao.observeByChild(childId),
                diaperDao.observeByChild(childId)
            ) { feedings, weights, sleeps, diapers ->
                val items = ArrayList<HistoryItem>(
                    feedings.size + weights.size + sleeps.size + diapers.size
                )
                feedings.forEach { items.add(feedingItem(it)) }
                weights.forEach { items.add(weightItem(it)) }
                sleeps.forEach { items.add(sleepItem(it)) }
                diapers.forEach { items.add(diaperItem(it)) }
                items.sortWith(compareByDescending { it.timestamp })
                items
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 体重记录（生长曲线用）。 */
    val weights: StateFlow<List<Weight>> = settingsRepository.currentChildIdFlow
        .flatMapLatest { childId -> weightDao.observeByChild(childId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 当前宝宝（生长曲线需要生日来算月龄）。 */
    val child: StateFlow<com.example.xiaoouou.data.entity.Child?> =
        settingsRepository.currentChildIdFlow
            .flatMapLatest { childId -> childDao.observeById(childId) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** 删除某条时间轴记录（按原始实体分派到对应表）。 */
    fun delete(item: HistoryItem) {
        viewModelScope.launch {
            when (val s = item.source) {
                is Feeding -> feedingDao.delete(s)
                is SleepRecord -> sleepDao.delete(s)
                is DiaperRecord -> diaperDao.delete(s)
                is Weight -> weightDao.delete(s)
            }
        }
    }

    private fun dur(sec: Int): String =
        if (sec >= 60) "${sec / 60}分${sec % 60}秒" else "${sec}秒"

    private fun feedingItem(feeding: Feeding): HistoryItem {
        val left = feeding.leftDurationSec ?: 0
        val right = feeding.rightDurationSec ?: 0
        val isBreast = feeding.type == "left" || feeding.type == "right" || feeding.type == "breast"
        val isPump = feeding.type == "pump"

        val kindText = when {
            isPump -> "挤奶 ${feeding.amountMl ?: 0}ml"
            isBreast && (left > 0 || right > 0) -> "亲喂 左${dur(left)} · 右${dur(right)}"
            isBreast -> "亲喂"
            feeding.type == "mixed" ->
                "混合 ${feeding.amountMl ?: 0}ml · 左${dur(left)} 右${dur(right)}"
            else -> {
                // 瓶喂要区分母乳还是奶粉
                val milk = if (feeding.milkType == "formula") "奶粉" else "母乳"
                val base = if ((feeding.amountMl ?: 0) > 0) {
                    "瓶喂·$milk ${feeding.amountMl}ml"
                } else {
                    "瓶喂·$milk"
                }
                // 时长口径与记录页一致：补记 / 计时 / 修改三条来源都要显示
                val durSec = feeding.displayDurationSec()
                if (durSec > 0) "$base · ${dur(durSec)}" else base
            }
        }

        // 有起止时刻就带上「开始→结束」；不足 1 分钟的短喂直接标时长，
        // 否则会出现「13:04 → 13:04」这种看着像没记上的显示
        val fmt = SimpleDateFormat("HH:mm", Locale.CHINA)
        val totalSec = left + right
        val span = when {
            feeding.startTime > 0L && feeding.endTime > feeding.startTime -> {
                val s = fmt.format(Date(feeding.startTime))
                val e = fmt.format(Date(feeding.endTime))
                if (s == e && totalSec in 1 until 60) "$s（${totalSec} 秒）" else "$s → $e"
            }
            feederOngoing(feeding) -> "${fmt.format(Date(feeding.startTime))} → 进行中"
            else -> null
        }
        val description = if (span != null) "$kindText\n$span" else kindText

        // 「多久之前」统一按结束时刻算，和首页保持一致
        val endAt = when {
            feeding.endTime > feeding.startTime -> feeding.endTime
            feeding.startTime > 0L -> feeding.startTime
            else -> feeding.timestamp
        }

        return HistoryItem(
            id = feeding.id,
            timestamp = feeding.timestamp,
            kind = HistoryKind.FEEDING,
            // 挤奶不是喂奶，标题上就分开
            title = if (isPump) "挤奶" else "喂养",
            description = description,
            source = feeding,
            endAt = endAt,
            // 描述里已经有「13:04 → 12:32」，标题不用再写一遍时刻
            hideClock = true
        )
    }

    private fun feederOngoing(feeding: Feeding): Boolean =
        feeding.startTime > 0L && feeding.endTime <= 0L

    private fun weightItem(weight: Weight): HistoryItem {
        val height = weight.heightCm
        val description = if (height != null && height > 0f) {
            "体重 ${weight.weightKg}kg · 身高 ${height}cm"
        } else {
            "体重 ${weight.weightKg}kg"
        }
        return HistoryItem(weight.id, weight.timestamp, HistoryKind.GROWTH, "成长", description, weight)
    }

    private fun sleepItem(sleep: SleepRecord): HistoryItem {
        val hours = sleep.durationMinutes / 60
        val minutes = sleep.durationMinutes % 60
        var description = if (hours > 0) "${hours}小时${minutes}分" else "${minutes}分"
        // 有打点信息时补充起止时刻，信息量更大
        if (sleep.startTime > 0L && sleep.endTime > sleep.startTime) {
            val fmt = SimpleDateFormat("HH:mm", Locale.CHINA)
            description += "（${fmt.format(Date(sleep.startTime))}→${fmt.format(Date(sleep.endTime))}）"
        }
        sleep.note?.trim()?.takeIf { it.isNotEmpty() }?.let { description = "$it · $description" }
        // 睡眠同样按「醒来时刻」算多久之前
        val endAt = if (sleep.endTime > 0L) sleep.endTime else sleep.timestamp
        return HistoryItem(
            id = sleep.id,
            timestamp = sleep.timestamp,
            kind = HistoryKind.SLEEP,
            title = "睡眠",
            description = description,
            source = sleep,
            endAt = endAt
        )
    }

    private fun diaperItem(diaper: DiaperRecord): HistoryItem {
        val parts = ArrayList<String>()
        if (!diaper.stoolColor.isNullOrEmpty()) parts.add(diaper.stoolColor)
        if (!diaper.stoolConsistency.isNullOrEmpty()) parts.add(diaper.stoolConsistency)
        val description = if (parts.isEmpty()) {
            diaper.type
        } else {
            "${parts.joinToString("")}${if (diaper.type == "便便") "便" else diaper.type}"
        }
        return HistoryItem(diaper.id, diaper.timestamp, HistoryKind.DIAPER, "便便", description, diaper)
    }
}
