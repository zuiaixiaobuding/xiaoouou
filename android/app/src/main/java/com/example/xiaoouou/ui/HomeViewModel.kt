package com.example.xiaoouou.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xiaoouou.data.ChildBootstrap
import com.example.xiaoouou.data.SettingsRepository
import com.example.xiaoouou.data.dao.ChildDao
import com.example.xiaoouou.data.dao.DiaperRecordDao
import com.example.xiaoouou.data.dao.FeedingDao
import com.example.xiaoouou.data.dao.SleepDao
import com.example.xiaoouou.data.dao.WeightDao
import com.example.xiaoouou.data.entity.Child
import com.example.xiaoouou.data.entity.DiaperRecord
import com.example.xiaoouou.data.entity.Feeding
import com.example.xiaoouou.data.entity.SleepRecord
import com.example.xiaoouou.data.entity.Weight
import com.example.xiaoouou.util.DateUtils
import java.util.Calendar
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ActivityItem(
    val id: Long,
    val category: String,
    val timestamp: Long,
    val detail: String,
    /** 原始实体，供删除时直接交给对应 DAO。 */
    val source: Any
)

class HomeViewModel(
    private val feedingDao: FeedingDao,
    private val diaperDao: DiaperRecordDao,
    private val weightDao: WeightDao,
    private val sleepDao: SleepDao,
    private val childDao: ChildDao,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    init {
        // cold-start: make sure a child profile exists before first render
        viewModelScope.launch { ensureChildId() }
    }

    private fun startOfToday(): Long {
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    private suspend fun currentChildId(): Long {
        return settingsRepository.currentChildIdFlow.first()
    }

    private fun endOfToday(): Long {
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 23)
        calendar.set(Calendar.MINUTE, 59)
        calendar.set(Calendar.SECOND, 59)
        calendar.set(Calendar.MILLISECOND, 999)
        return calendar.timeInMillis
    }

    /** 今天的各类记录条数，用来判断「数值为 0 但其实记过」的情况。 */
    data class TodayCounts(
        val bottle: Int = 0,
        val breast: Int = 0,
        val pump: Int = 0,
        val sleep: Int = 0,
        val diaper: Int = 0
    )

    /**
     * 一条记录算哪一天的。
     *
     * 必须和时间轴一致：按「结束时刻」归属。
     * 否则 23:48 喂到 00:13 的记录，首页按 timestamp 算到昨天、时间轴按 endAt 算到今天，
     * 两边数字就会对不上。
     */
    private fun businessTime(
        timestamp: Long,
        startTime: Long,
        endTime: Long,
        extra: Long = 0L
    ): Long = when {
        endTime > 0L -> endTime
        startTime > 0L -> startTime + extra
        else -> timestamp
    }

    private fun Feeding.dayTime(): Long =
        businessTime(timestamp, startTime, endTime)

    private fun SleepRecord.dayTime(): Long =
        businessTime(timestamp, startTime, endTime, durationMinutes * 60_000L)

    /** 今天的全部喂奶记录（含挤奶），按「结束时刻」判断归属。 */
    private val todayFeedings: kotlinx.coroutines.flow.Flow<List<Feeding>> =
        settingsRepository.currentChildIdFlow
            .flatMapLatest { childId -> feedingDao.observeByChild(childId) }
            .map { list ->
                val start = startOfToday()
                val end = endOfToday()
                list.filter { it.dayTime() in start..end }
            }

    private val todaySleeps: kotlinx.coroutines.flow.Flow<List<SleepRecord>> =
        settingsRepository.currentChildIdFlow
            .flatMapLatest { childId -> sleepDao.observeByChild(childId) }
            .map { list ->
                val start = startOfToday()
                val end = endOfToday()
                list.filter { it.dayTime() in start..end }
            }

    private val todayDiapers: kotlinx.coroutines.flow.Flow<List<DiaperRecord>> =
        settingsRepository.currentChildIdFlow
            .flatMapLatest { childId -> diaperDao.observeByChild(childId) }
            .map { list ->
                val start = startOfToday()
                val end = endOfToday()
                list.filter { it.timestamp in start..end }
            }

    val todayCounts: StateFlow<TodayCounts> = combine(
        todayFeedings, todaySleeps, todayDiapers
    ) { feeds, sleeps, diapers ->
        TodayCounts(
            bottle = feeds.count { it.type == "bottle" || it.type == "mixed" },
            breast = feeds.count {
                it.type == "left" || it.type == "right" || it.type == "breast"
            },
            pump = feeds.count { it.type == "pump" },
            sleep = sleeps.size,
            diaper = diapers.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TodayCounts())

    val todayTotalMl: StateFlow<Int> = todayFeedings
        // 只统计瓶喂/配方奶的毫升数：亲喂没有 ml，挤奶是「产出」不是「喂进去」，都不计入
        .map { list ->
            list.filter { it.type != "left" && it.type != "right" && it.type != "breast" && it.type != "pump" }
                .sumOf { it.amountMl ?: 0 }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /** 今日亲喂总时长（秒），左右侧相加。 */
    val todayBreastSeconds: StateFlow<Int> = todayFeedings
        .map { list ->
            list.filter { it.type == "left" || it.type == "right" || it.type == "breast" }
                .sumOf { (it.leftDurationSec ?: 0) + (it.rightDurationSec ?: 0) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /** 今日挤奶总量（ml）。 */
    val todayPumpMl: StateFlow<Int> = todayFeedings
        .map { list -> list.filter { it.type == "pump" }.sumOf { it.amountMl ?: 0 } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /** 首页汇总卡显示哪几项（用户可自定义）。 */
    val homeMetrics: StateFlow<Set<String>> = settingsRepository.homeMetrics
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            com.example.xiaoouou.data.SettingsRepository.DEFAULT_HOME_METRICS
        )

    /** 首页快捷入口显示哪几个。 */
    val homeShortcuts: StateFlow<Set<String>> = settingsRepository.homeShortcuts
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            com.example.xiaoouou.data.SettingsRepository.DEFAULT_HOME_SHORTCUTS
        )

    fun toggleMetric(key: String, on: Boolean) {
        viewModelScope.launch {
            val current = homeMetrics.value.toMutableSet()
            if (on) current.add(key) else current.remove(key)
            settingsRepository.saveHomeMetrics(current)
        }
    }

    fun toggleShortcut(key: String, on: Boolean) {
        viewModelScope.launch {
            val current = homeShortcuts.value.toMutableSet()
            if (on) current.add(key) else current.remove(key)
            settingsRepository.saveHomeShortcuts(current)
        }
    }

    fun resetHomeLayout() {
        viewModelScope.launch {
            settingsRepository.saveHomeMetrics(
                com.example.xiaoouou.data.SettingsRepository.DEFAULT_HOME_METRICS
            )
            settingsRepository.saveHomeShortcuts(
                com.example.xiaoouou.data.SettingsRepository.DEFAULT_HOME_SHORTCUTS
            )
        }
    }

    /** 最近一次「喂奶」（不含挤奶）：挤奶不是喂给宝宝的，不能算喂奶间隔。 */
    val latestFeeding: StateFlow<Feeding?> = settingsRepository.currentChildIdFlow
        .flatMapLatest { childId -> feedingDao.observeByChild(childId) }
        .map { list -> list.filter { it.type != "pump" }.maxByOrNull { it.dayTime() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val weights: StateFlow<List<Weight>> = settingsRepository.currentChildIdFlow
        .flatMapLatest { childId -> weightDao.observeByChild(childId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayTotalSleepMinutes: StateFlow<Int> = todaySleeps
        .map { list -> list.sumOf { it.durationMinutes } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val latestHeight: StateFlow<Float?> = settingsRepository.currentChildIdFlow
        .flatMapLatest { childId -> weightDao.observeLatest(childId) }
        .map { weight -> weight?.heightCm }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val currentChild: StateFlow<Child?> = settingsRepository.currentChildIdFlow
        .flatMapLatest { childId -> childDao.observeById(childId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** 全部宝宝，用于首页左右滑动切换。 */
    val children: StateFlow<List<Child>> = childDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 切换到指定宝宝（首页滑动时调用）。 */
    fun selectChild(id: Long) {
        viewModelScope.launch { settingsRepository.saveCurrentChildId(id) }
    }

    val recentActivities: StateFlow<List<ActivityItem>> = settingsRepository.currentChildIdFlow
        .flatMapLatest { childId ->
            combine(
                feedingDao.observeByChild(childId),
                sleepDao.observeByChild(childId),
                diaperDao.observeByChild(childId)
            ) { feedings, sleeps, diapers ->
                val items = ArrayList<ActivityItem>()
                feedings.take(5).forEach { f ->
                    val isBreast = f.type == "left" || f.type == "right" || f.type == "breast"
                    val left = f.leftDurationSec ?: 0
                    val right = f.rightDurationSec ?: 0
                    // 不足 1 分钟时显示秒，避免出现「左0分·右0分」
                    fun dur(sec: Int) =
                        if (sec >= 60) "${sec / 60}分${sec % 60}秒" else "${sec}秒"
                    val detail = when {
                        isBreast && (left > 0 || right > 0) ->
                            "亲喂 左${dur(left)} · 右${dur(right)}"
                        isBreast -> "亲喂"
                        (f.amountMl ?: 0) > 0 -> "瓶喂 ${f.amountMl}ml"
                        else -> "瓶喂"
                    }
                    // 相对时间以「结束时间」为准：没有 endTime 时用 startTime + 时长
                    val endAt = when {
                        f.endTime > 0L -> f.endTime
                        f.startTime > 0L -> f.startTime + f.totalSeconds() * 1000L
                        else -> f.timestamp
                    }
                    items.add(
                        ActivityItem(
                            id = f.id,
                            category = "feeding",
                            timestamp = endAt,
                            detail = detail,
                            source = f
                        )
                    )
                }
                sleeps.take(5).forEach { s ->
                    // 睡眠同样以结束时刻为准；没有 endTime 时用开始 + 时长
                    val sleepEnd = when {
                        s.endTime > 0L -> s.endTime
                        s.startTime > 0L -> s.startTime + s.durationMinutes * 60_000L
                        else -> s.timestamp
                    }
                    items.add(
                        ActivityItem(
                            id = s.id,
                            category = "sleep",
                            timestamp = sleepEnd,
                            detail = "${s.durationMinutes}分钟",
                            source = s
                        )
                    )
                }
                diapers.take(5).forEach { d ->
                    items.add(
                        ActivityItem(
                            id = d.id,
                            category = "diaper",
                            timestamp = d.timestamp,
                            detail = d.type,
                            source = d
                        )
                    )
                }
                items.sortByDescending { it.timestamp }
                items.take(5)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * 删除首页时间轴上的一条记录。
     * 按原始实体分派到对应表，删完时间轴会自动刷新。
     */
    fun deleteActivity(item: ActivityItem) {
        viewModelScope.launch {
            when (val s = item.source) {
                is com.example.xiaoouou.data.entity.Feeding -> feedingDao.delete(s)
                is com.example.xiaoouou.data.entity.SleepRecord -> sleepDao.delete(s)
                is com.example.xiaoouou.data.entity.DiaperRecord -> diaperDao.delete(s)
                is com.example.xiaoouou.data.entity.Weight -> weightDao.delete(s)
            }
        }
    }

    val feedingCountToday: StateFlow<Int> = todayFeedings
        // 挤奶不算一次「喂奶」
        .map { list -> list.count { it.type != "pump" } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val feedingCountLast24h: StateFlow<Int> = settingsRepository.currentChildIdFlow
        .flatMapLatest { childId -> feedingDao.observeByChild(childId) }
        .map { list ->
            val from = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
            list.count { it.type != "pump" && it.dayTime() >= from }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val sleepCountToday: StateFlow<Int> = todaySleeps
        .map { list -> list.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val sleepCountLast24h: StateFlow<Int> = settingsRepository.currentChildIdFlow
        .flatMapLatest { childId -> sleepDao.observeByChild(childId) }
        .map { list ->
            val from = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
            list.count { it.dayTime() >= from }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val diaperCountToday: StateFlow<Int> = todayDiapers
        .map { list -> list.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val diaperCountLast24h: StateFlow<Int> = settingsRepository.currentChildIdFlow
        .flatMapLatest { childId -> diaperDao.observeByChild(childId) }
        .map { list ->
            val from = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
            list.count { it.timestamp >= from }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun getTimeAgo(timestamp: Long): String = DateUtils.getTimeAgo(timestamp)

    /**
     * 确保存在一个可用的宝宝档案。
     * 新安装时 children 表为空，而 currentChildId 默认回退为 1L，
     * 会导致所有打点写到不存在的 childId 上、首页始终显示空态。
     */
    private suspend fun ensureChildId(): Long =
        ChildBootstrap.ensure(childDao, settingsRepository)

    fun quickAddFeeding(amountMl: Int) {
        viewModelScope.launch {
            val childId = ensureChildId()
            feedingDao.insert(
                Feeding(
                    childId = childId,
                    timestamp = System.currentTimeMillis(),
                    type = "bottle",
                    amountMl = amountMl
                )
            )
        }
    }

    fun quickAddDiaper(type: String) {
        viewModelScope.launch {
            val childId = ensureChildId()
            diaperDao.insert(
                DiaperRecord(
                    childId = childId,
                    timestamp = System.currentTimeMillis(),
                    type = type
                )
            )
        }
    }

    fun quickAddSleep(minutes: Int) {
        viewModelScope.launch {
            val childId = ensureChildId()
            sleepDao.insert(
                SleepRecord(
                    childId = childId,
                    timestamp = System.currentTimeMillis(),
                    durationMinutes = minutes
                )
            )
        }
    }
}
