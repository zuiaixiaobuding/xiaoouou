package com.example.xiaoouou.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

// 主题模式：0=跟随系统, 1=跟随时间, 2=强制浅色, 3=强制深色
const val DARK_MODE_FOLLOW_SYSTEM = 0
const val DARK_MODE_FOLLOW_TIME = 1
const val DARK_MODE_FORCE_OFF = 2
const val DARK_MODE_FORCE_ON = 3

// internal：ChildThemeStore 在同一包内也要用同一个 DataStore 文件
internal val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "xiaoouou_settings")

class SettingsRepository(private val context: Context) {

    /**
     * 主题模式的同步镜像。
     *
     * DataStore 是异步读取的，来不及在「创建窗口」时决定窗口底色，
     * 因此每次切换深色模式时同步写一份到 SharedPreferences，
     * 冷启动时用它来决定首帧背景，避免夜里闪白。
     */
    private val flagPrefs = context.getSharedPreferences("xiaoouou_flags", Context.MODE_PRIVATE)

    private val keyDarkMode = intPreferencesKey("dark_mode_override")
    private val keyNickname = stringPreferencesKey("baby_nickname")
    private val keyCurrentChildId = longPreferencesKey("current_child_id")
    private val keyFontScale = intPreferencesKey("font_scale_percent")
    private val keyFeedReminderOn = booleanPreferencesKey("feed_reminder_enabled")
    private val keyFeedReminderMinutes = intPreferencesKey("feed_reminder_minutes")
    /** 已经为哪一次喂奶发过提醒（存那次喂奶的开始时间），避免重复提醒。 */
    private val keyFeedRemindedFor = longPreferencesKey("feed_reminded_for")

    /** 首次启动的「要不要先导入旧记录」提示是否已经出现过。 */
    private val keyImportPromptShown = booleanPreferencesKey("import_prompt_shown")

    /** 首页汇总卡要显示哪几项。 */
    private val keyHomeMetrics = stringSetPreferencesKey("home_metrics")

    /** 首页快捷入口要显示哪几个。 */
    private val keyHomeShortcuts = stringSetPreferencesKey("home_shortcuts")
    // 手表推送开关
    private val keyWatchFeed = booleanPreferencesKey("watch_push_feed")
    private val keyWatchReminder = booleanPreferencesKey("watch_push_reminder")
    private val keyWatchDaily = booleanPreferencesKey("watch_push_daily")
    private val keyWatchDailyHour = intPreferencesKey("watch_push_daily_hour")

    /** 「自动同步提醒」开关：同一 WiFi 下用满 1 分钟，发现同步过的手机就问一句。 */
    private val keyAutoSyncPrompt = booleanPreferencesKey("auto_sync_prompt")

    val currentChildIdFlow: Flow<Long> = context.dataStore.data.map { prefs ->
        prefs[keyCurrentChildId] ?: 1L
    }

    // 主题模式：0=跟随系统, 1=跟随时间, 2=强制浅色, 3=强制深色
    val darkModeOverride: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[keyDarkMode] ?: DARK_MODE_FOLLOW_SYSTEM
    }

    val babyNickname: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[keyNickname] ?: ""
    }

    suspend fun setDarkMode(mode: Int) {
        context.dataStore.edit { prefs ->
            prefs[keyDarkMode] = mode
        }
        // 同步镜像，供冷启动时设置窗口底色
        flagPrefs.edit().putInt(KEY_CACHED_DARK_MODE, mode).apply()
    }

    /**
     * 字体缩放百分比：100 = 标准。
     * 只放大文字，不改变布局尺寸，避免大字号把卡片撑破。
     */
    val fontScalePercent: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[keyFontScale] ?: 100
    }

    // ---------- 首页自定义 ----------

    /** 首页汇总卡显示哪几项：bottle / breast / pump / sleep / diaper */
    val homeMetrics: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[keyHomeMetrics] ?: DEFAULT_HOME_METRICS
    }

    /** 首页快捷入口显示哪几个：nurse / bottle / pump / sleep / diaper / sync */
    val homeShortcuts: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[keyHomeShortcuts] ?: DEFAULT_HOME_SHORTCUTS
    }

    suspend fun saveHomeMetrics(keys: Set<String>) {
        context.dataStore.edit { it[keyHomeMetrics] = keys }
    }

    suspend fun saveHomeShortcuts(keys: Set<String>) {
        context.dataStore.edit { it[keyHomeShortcuts] = keys }
    }

    suspend fun setFontScalePercent(percent: Int) {
        context.dataStore.edit { prefs ->
            prefs[keyFontScale] = percent.coerceIn(85, 150)
        }
    }

    /** 喂奶提醒：距离上次喂奶满 N 分钟后提醒。 */
    val feedReminderEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[keyFeedReminderOn] ?: false
    }

    val feedReminderMinutes: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[keyFeedReminderMinutes] ?: 180
    }

    suspend fun setFeedReminder(enabled: Boolean, minutes: Int? = null) {
        context.dataStore.edit { prefs ->
            prefs[keyFeedReminderOn] = enabled
            if (minutes != null) prefs[keyFeedReminderMinutes] = minutes.coerceIn(30, 720)
        }
    }

    /** 供后台调度直接读一次，不用收集 Flow。 */
    suspend fun readFeedReminderConfig(): Pair<Boolean, Int> {
        val prefs = context.dataStore.data.first()
        return (prefs[keyFeedReminderOn] ?: false) to (prefs[keyFeedReminderMinutes] ?: 180)
    }

    /** 这次喂奶是否已经提醒过（防止打开 App 就重复弹）。 */
    suspend fun feedAlreadyReminded(feedingAt: Long): Boolean {
        val prefs = context.dataStore.data.first()
        return prefs[keyFeedRemindedFor] == feedingAt
    }

    suspend fun markFeedReminded(feedingAt: Long) {
        context.dataStore.edit { it[keyFeedRemindedFor] = feedingAt }
    }

    // ---------- 手表 / 通知推送 ----------

    /** 喂奶提醒是否推到手表（默认开）。 */
    val watchPushFeed: Flow<Boolean> = context.dataStore.data.map { it[keyWatchFeed] ?: true }

    /** 疫苗、体检等日程提醒是否推到手表（默认开）。 */
    val watchPushReminder: Flow<Boolean> = context.dataStore.data.map { it[keyWatchReminder] ?: true }

    /** 每日概况是否推送（默认关）。 */
    val watchPushDaily: Flow<Boolean> = context.dataStore.data.map { it[keyWatchDaily] ?: false }

    /** 每日概况推送的小时（0-23，默认 20 点）。 */
    val watchDailyHour: Flow<Int> = context.dataStore.data.map { it[keyWatchDailyHour] ?: 20 }

    suspend fun setWatchPushFeed(enabled: Boolean) {
        context.dataStore.edit { it[keyWatchFeed] = enabled }
    }

    suspend fun setWatchPushReminder(enabled: Boolean) {
        context.dataStore.edit { it[keyWatchReminder] = enabled }
    }

    suspend fun setWatchPushDaily(enabled: Boolean) {
        context.dataStore.edit { it[keyWatchDaily] = enabled }
    }

    suspend fun setWatchDailyHour(hour: Int) {
        context.dataStore.edit { it[keyWatchDailyHour] = hour.coerceIn(0, 23) }
    }

    // ---------- 自动同步提醒 ----------

    /** 自动同步提醒开关（**默认关闭**）：需要用户在设置里主动打开才会弹。 */
    val autoSyncPromptEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[keyAutoSyncPrompt] ?: false
    }

    suspend fun setAutoSyncPromptEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[keyAutoSyncPrompt] = enabled }
    }

    /** 后台任务读取推送配置：(喂奶, 日程提醒, 每日概况, 每日小时)。 */
    suspend fun readWatchPushConfig(): WatchPushConfig {
        val prefs = context.dataStore.data.first()
        return WatchPushConfig(
            feed = prefs[keyWatchFeed] ?: true,
            reminder = prefs[keyWatchReminder] ?: true,
            daily = prefs[keyWatchDaily] ?: false,
            dailyHour = prefs[keyWatchDailyHour] ?: 20
        )
    }

    data class WatchPushConfig(
        val feed: Boolean,
        val reminder: Boolean,
        val daily: Boolean,
        val dailyHour: Int
    )

    suspend fun saveNickname(name: String) {
        context.dataStore.edit { prefs ->
            prefs[keyNickname] = name.trim()
        }
    }

    suspend fun saveCurrentChildId(id: Long) {
        context.dataStore.edit { prefs ->
            prefs[keyCurrentChildId] = id
        }
    }

    suspend fun isImportPromptShown(): Boolean =
        context.dataStore.data.first()[keyImportPromptShown] ?: false

    suspend fun markImportPromptShown() {
        context.dataStore.edit { it[keyImportPromptShown] = true }
    }

    companion object {
        /** SharedPreferences 里缓存的主题模式键。 */
        const val KEY_CACHED_DARK_MODE = "dark_mode_override"

        /** 首页汇总卡默认显示的五项。 */
        val DEFAULT_HOME_METRICS: Set<String> = linkedSetOf(
            "bottle", "breast", "pump", "sleep", "diaper"
        )

        /** 首页快捷入口默认显示的五项。 */
        val DEFAULT_HOME_SHORTCUTS: Set<String> = linkedSetOf(
            "nurse", "bottle", "pump", "sleep", "diaper"
        )

        fun isNightTime(hour: Int): Boolean {
            return hour >= 19 || hour < 8
        }
    }
}
