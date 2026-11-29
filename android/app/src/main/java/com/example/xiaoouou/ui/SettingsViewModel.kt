package com.example.xiaoouou.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xiaoouou.data.BabyDatabase
import com.example.xiaoouou.data.SettingsRepository
import com.example.xiaoouou.data.dao.ChildDao
import com.example.xiaoouou.data.entity.Child
import com.example.xiaoouou.util.DataExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(
    private val repository: SettingsRepository,
    private val childDao: ChildDao,
    private val database: BabyDatabase,
    private val themeStore: com.example.xiaoouou.data.ChildThemeStore
) : ViewModel() {

    private val _exportMessage = MutableStateFlow("")
    val exportMessage: StateFlow<String> = _exportMessage.asStateFlow()

    /** 当前宝宝的外观设置（主题色 / 背景色 / 背景图）。 */
    private val _childTheme = MutableStateFlow(com.example.xiaoouou.data.ChildTheme())
    val childTheme: StateFlow<com.example.xiaoouou.data.ChildTheme> = _childTheme.asStateFlow()

    private val _darkModeOverride = MutableStateFlow(0)
    val darkModeOverride: StateFlow<Int> = _darkModeOverride.asStateFlow()

    private val _nickname = MutableStateFlow("")
    val nickname: StateFlow<String> = _nickname.asStateFlow()

    private val _allChildren = MutableStateFlow<List<Child>>(emptyList())
    val allChildren: StateFlow<List<Child>> = _allChildren.asStateFlow()

    private val _currentChildId = MutableStateFlow(1L)
    val currentChildId: StateFlow<Long> = _currentChildId.asStateFlow()

    private val _fontScalePercent = MutableStateFlow(100)
    val fontScalePercent: StateFlow<Int> = _fontScalePercent.asStateFlow()

    private val _feedReminderEnabled = MutableStateFlow(false)
    val feedReminderEnabled: StateFlow<Boolean> = _feedReminderEnabled.asStateFlow()

    private val _feedReminderMinutes = MutableStateFlow(180)
    val feedReminderMinutes: StateFlow<Int> = _feedReminderMinutes.asStateFlow()

    private val _watchPushFeed = MutableStateFlow(true)
    val watchPushFeed: StateFlow<Boolean> = _watchPushFeed.asStateFlow()

    private val _watchPushReminder = MutableStateFlow(true)
    val watchPushReminder: StateFlow<Boolean> = _watchPushReminder.asStateFlow()

    private val _watchPushDaily = MutableStateFlow(false)
    val watchPushDaily: StateFlow<Boolean> = _watchPushDaily.asStateFlow()

    private val _watchDailyHour = MutableStateFlow(20)
    val watchDailyHour: StateFlow<Int> = _watchDailyHour.asStateFlow()

    /** 自动同步提醒开关。 */
    private val _autoSyncPromptEnabled = MutableStateFlow(false)
    val autoSyncPromptEnabled: StateFlow<Boolean> = _autoSyncPromptEnabled.asStateFlow()

    // ---------------- 疑似重复（60 秒窗口） ----------------

    /** null = 没在检查；空列表 = 检查过、没有重复；非空 = 待用户确认合并。 */
    private val _duplicates = MutableStateFlow<List<com.example.xiaoouou.sync.DupCandidate>?>(null)
    val duplicates: StateFlow<List<com.example.xiaoouou.sync.DupCandidate>?> =
        _duplicates.asStateFlow()

    fun checkDuplicates() {
        viewModelScope.launch {
            _duplicates.value = runCatching {
                com.example.xiaoouou.sync.DuplicateFinder.find(database)
            }.getOrDefault(emptyList())
        }
    }

    fun closeDuplicates() {
        _duplicates.value = null
    }

    /** 保留 keepSyncId 那条，把另一条软删除（tombstone 会随 op 传出去）。 */
    fun resolveDuplicate(candidate: com.example.xiaoouou.sync.DupCandidate, keepFirst: Boolean) {
        viewModelScope.launch {
            val drop = if (keepFirst) candidate.dropSyncId else candidate.keepSyncId
            runCatching {
                when (candidate.entity) {
                    "feeding" -> database.feedingDao().markDeleted(drop)
                    "sleep" -> database.sleepDao().markDeleted(drop)
                    "diaper" -> database.diaperRecordDao().markDeleted(drop)
                }
                val clock = com.example.xiaoouou.sync.OpClocks.of(database)
                com.example.xiaoouou.sync.OpReconciler(database, clock).reconcile()
            }.onFailure { Log.w("SettingsViewModel", "resolve duplicate failed", it) }
            _duplicates.value = runCatching {
                com.example.xiaoouou.sync.DuplicateFinder.find(database)
            }.getOrDefault(emptyList())
        }
    }

    fun setAutoSyncPromptEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoSyncPromptEnabled(enabled) }
    }

    fun setWatchPushFeed(enabled: Boolean) {
        viewModelScope.launch { repository.setWatchPushFeed(enabled) }
    }

    fun setWatchPushReminder(enabled: Boolean) {
        viewModelScope.launch { repository.setWatchPushReminder(enabled) }
    }

    fun setWatchPushDaily(context: Context, enabled: Boolean, hour: Int) {
        viewModelScope.launch {
            repository.setWatchPushDaily(enabled)
            com.example.xiaoouou.worker.DailySummaryWorker.sync(context, enabled, hour)
        }
    }

    fun setWatchDailyHour(context: Context, hour: Int) {
        viewModelScope.launch {
            repository.setWatchDailyHour(hour)
            val cfg = repository.readWatchPushConfig()
            com.example.xiaoouou.worker.DailySummaryWorker.sync(context, cfg.daily, hour)
        }
    }

    fun setFontScalePercent(percent: Int) {
        viewModelScope.launch { repository.setFontScalePercent(percent) }
    }

    fun setFeedReminder(enabled: Boolean, minutes: Int? = null) {
        viewModelScope.launch { repository.setFeedReminder(enabled, minutes) }
    }

    init {
        viewModelScope.launch {
            repository.fontScalePercent.collect { _fontScalePercent.value = it }
        }
        viewModelScope.launch {
            repository.feedReminderEnabled.collect { _feedReminderEnabled.value = it }
        }
        viewModelScope.launch {
            repository.feedReminderMinutes.collect { _feedReminderMinutes.value = it }
        }
        viewModelScope.launch {
            repository.watchPushFeed.collect { _watchPushFeed.value = it }
        }
        viewModelScope.launch {
            repository.watchPushReminder.collect { _watchPushReminder.value = it }
        }
        viewModelScope.launch {
            repository.watchPushDaily.collect { _watchPushDaily.value = it }
        }
        viewModelScope.launch {
            repository.watchDailyHour.collect { _watchDailyHour.value = it }
        }
        viewModelScope.launch {
            repository.autoSyncPromptEnabled.collect { _autoSyncPromptEnabled.value = it }
        }
        viewModelScope.launch {
            repository.darkModeOverride.collect { _darkModeOverride.value = it }
        }
        viewModelScope.launch {
            repository.babyNickname.collect { stored ->
                if (stored.isNotBlank()) {
                    _nickname.value = stored
                } else {
                    val first = childDao.getFirst()
                    _nickname.value = first?.nickname ?: ""
                }
            }
        }
        viewModelScope.launch {
            childDao.observeAll().collect { _allChildren.value = it }
        }
        viewModelScope.launch {
            repository.currentChildIdFlow.collect { _currentChildId.value = it }
        }
        // 用 flatMapLatest 而不是在 collect 里再 collect：
        // 内层 collect 永不结束，会导致切换宝宝后主题仍停留在上一个宝宝。
        viewModelScope.launch {
            repository.currentChildIdFlow
                .flatMapLatest { childId -> themeStore.observe(childId) }
                .collect { _childTheme.value = it }
        }
    }

    // ---------- 外观设置 ----------

    fun setThemePreset(presetId: Int) {
        viewModelScope.launch { themeStore.setPreset(_currentChildId.value, presetId) }
    }

    fun setCustomThemeColor(argb: Int) {
        viewModelScope.launch { themeStore.setCustomColor(_currentChildId.value, argb) }
    }

    fun setBackgroundColor(argb: Int) {
        viewModelScope.launch { themeStore.setBgColor(_currentChildId.value, argb) }
    }

    fun setBackgroundImage(path: String) {
        viewModelScope.launch { themeStore.setBgImage(_currentChildId.value, path) }
    }

    fun clearBackground() {
        viewModelScope.launch { themeStore.clearBackground(_currentChildId.value) }
    }

    fun setDarkMode(mode: Int) {
        viewModelScope.launch {
            repository.setDarkMode(mode)
        }
    }

    fun saveNickname(name: String) {
        viewModelScope.launch {
            repository.saveNickname(name)
        }
    }

    fun addChild(nickname: String) {
        val name = nickname.trim()
        if (name.isEmpty()) return
        viewModelScope.launch {
            val newId = childDao.insert(
                Child(
                    nickname = name,
                    birthDate = System.currentTimeMillis(),
                    gender = "未知"
                )
            )
            if (newId > 0) {
                repository.saveCurrentChildId(newId)
            }
        }
    }

    fun selectChild(id: Long) {
        viewModelScope.launch {
            repository.saveCurrentChildId(id)
        }
    }

    /**
     * 保存宝宝档案（名称、性别、生日、头像路径）。
     * 引导页与「宝宝档案」编辑都走这里。
     */
    fun saveChildProfile(
        id: Long,
        nickname: String,
        gender: String,
        birthDate: Long,
        avatarPath: String?
    ) {
        val name = nickname.trim()
        if (name.isEmpty()) return
        viewModelScope.launch {
            childDao.update(
                Child(
                    id = id,
                    nickname = name,
                    birthDate = birthDate,
                    gender = gender,
                    avatarPath = avatarPath
                )
            )
            repository.saveCurrentChildId(id)
        }
    }

    /**
     * 新建宝宝档案。
     * 删除最后一个宝宝后，引导页需要能重新建一个，否则保存会没有反应。
     */
    fun createChildProfile(
        nickname: String,
        gender: String,
        birthDate: Long,
        avatarPath: String?
    ) {
        val name = nickname.trim()
        if (name.isEmpty()) return
        viewModelScope.launch {
            val newId = childDao.insert(
                Child(
                    nickname = name,
                    birthDate = birthDate,
                    gender = gender,
                    avatarPath = avatarPath
                )
            )
            if (newId > 0) repository.saveCurrentChildId(newId)
        }
    }

    /** 删除宝宝及其名下所有记录（外键级联）。 */
    fun deleteChild(child: Child) {
        viewModelScope.launch {
            childDao.delete(child)
            // 删完如果还有其他宝宝，切到第一个；没有则由引导逻辑重建空档案
            val remaining = childDao.getFirst()
            if (remaining != null) {
                repository.saveCurrentChildId(remaining.id)
            }
        }
    }

    /** 导出为 CSV 表格（发给别人或用 Excel 打开看） */
    fun exportCsv(context: Context) {
        viewModelScope.launch {
            try {
                val file = DataExporter.exportToCsv(context, database, _currentChildId.value)
                DataExporter.shareCsvFile(context, file)
                val kb = file.length() / 1024
                _exportMessage.value =
                    "已导出 ${file.name}（${kb} KB），可用 Excel / WPS 打开"
            } catch (e: Exception) {
                _exportMessage.value = "导出失败：${e.message}"
            }
        }
    }

    fun exportData(context: Context) {
        viewModelScope.launch {
            try {
                val file = DataExporter.exportToJson(
                    context,
                    database,
                    _currentChildId.value
                )
                DataExporter.shareJsonFile(context, file)
                val kb = file.length() / 1024
                _exportMessage.value = "已导出 ${file.name}（${kb} KB），可直接保存到网盘或发给自己"
            } catch (e: Exception) {
                _exportMessage.value = "导出失败：${e.message}"
            }
        }
    }

    /**
     * 导入其他育儿 App 导出的喂奶 CSV。
     * 只追加，不改动已有记录。
     */
    fun importFeedingCsv(context: Context, uri: android.net.Uri) {
        viewModelScope.launch {
            try {
                val result = com.example.xiaoouou.util.FeedingCsvImporter.import(
                    context,
                    database,
                    uri,
                    _currentChildId.value
                )
                _exportMessage.value = result.message
            } catch (e: Exception) {
                Log.e("SettingsViewModel", "import csv failed", e)
                _exportMessage.value = "导入失败：${e.message ?: e.javaClass.simpleName}"
            }
        }
    }

    /**
     * 从用户选中的备份文件恢复。
     * 恢复是「追加写入」，不会清空已有数据；重复导入会产生重复记录。
     */
    /**
     * 发送同步包：把全部宝宝的数据导出成一个文件，用系统分享发到另一台手机。
     * 分享面板里可以选蓝牙、附近分享、微信等，不需要两台手机在同一 WiFi。
     */
    fun exportSync(context: Context) {
        viewModelScope.launch {
            try {
                val file = DataExporter.exportToJson(context, database, _currentChildId.value)
                DataExporter.shareJsonFile(context, file)
                _exportMessage.value =
                    "同步包已生成（只含文字记录）。照片、视频请用「局域网快速同步」传"
            } catch (e: Exception) {
                _exportMessage.value = "生成同步包失败：${e.message}"
            }
        }
    }

    /**
     * 接收同步包并合并（不覆盖本机数据）。
     * 多胞胎按「昵称 + 生日」区分，不会串到同一个宝宝下面。
     */
    fun importSync(context: Context, uri: android.net.Uri) {
        viewModelScope.launch {
            try {
                val json = withContext(Dispatchers.IO) { readBackupText(context, uri) }
                val result = com.example.xiaoouou.util.SyncHelper.merge(database, json)
                _exportMessage.value = result.summary()
            } catch (e: Exception) {
                Log.e("SettingsViewModel", "sync merge failed", e)
                _exportMessage.value = "同步失败：${e.message ?: e.javaClass.simpleName}"
            }
        }
    }

    fun restoreData(context: Context, uri: android.net.Uri) {
        viewModelScope.launch {
            try {
                val json = withContext(Dispatchers.IO) { readBackupText(context, uri) }
                val result = DataExporter.restoreFromJson(database, json)
                _exportMessage.value =
                    "恢复完成：${result.children} 个宝宝，共 ${result.total} 条记录" +
                        "（喂养${result.feedings}·体重${result.weights}·睡眠${result.sleeps}" +
                        "·尿布${result.diapers}·日记${result.diaries}·健康${result.health}" +
                        "·提醒${result.reminders}·录音${result.audioNotes}）"
            } catch (e: Exception) {
                Log.e("SettingsViewModel", "restore failed for $uri", e)
                _exportMessage.value = "恢复失败：${e.message ?: e.javaClass.simpleName}"
            }
        }
    }

    /**
     * 兼容两种来源：content://（系统选择器）与 file://（文件管理器直接打开）。
     * Android 7+ 禁止通过 ContentResolver 读取 file:// URI，需按路径直读。
     */
    private fun readBackupText(context: Context, uri: android.net.Uri): String {
        if (uri.scheme == "file") {
            val path = uri.path ?: throw IllegalStateException("备份文件路径无效")
            val f = java.io.File(path)
            if (!f.exists()) throw IllegalStateException("备份文件不存在：$path")
            return f.readText(Charsets.UTF_8)
        }
        return context.contentResolver.openInputStream(uri)?.use { input ->
            input.readBytes().toString(Charsets.UTF_8)
        } ?: throw IllegalStateException("无法读取备份文件")
    }
}
