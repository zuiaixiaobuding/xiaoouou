// 文件路径：app/src/main/java/com/example/xiaoouou/ui/SyncViewModel.kt
package com.example.xiaoouou.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xiaoouou.data.BabyDatabase
import com.example.xiaoouou.sync.SyncContent
import com.example.xiaoouou.sync.SyncDevice
import com.example.xiaoouou.sync.SyncManager
import com.example.xiaoouou.sync.SyncMediaStore
import com.example.xiaoouou.sync.SyncProgress
import com.example.xiaoouou.sync.SyncRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** 同步页的界面状态。 */
sealed class SyncUiState {
    object Searching : SyncUiState()
    data class DeviceFound(val devices: List<SyncDevice>) : SyncUiState()
    object Syncing : SyncUiState()
    data class Success(val newCount: Int, val mediaCount: Int = 0) : SyncUiState()
    data class Error(val message: String) : SyncUiState()
    object NoLocationPermission : SyncUiState()
    object NoWifi : SyncUiState()
}

class SyncViewModel(
    private val context: Context,
    private val database: BabyDatabase,
    private val settingsRepository: com.example.xiaoouou.data.SettingsRepository
) : ViewModel() {

    companion object {
        private const val TAG = "SyncViewModel"
        private const val PREFS = "sync_prefs"
        private const val KEY_LAST_SYNC = "last_sync_at"
        private const val KEY_CONTENT = "sync_content"
        /** 同步成功过的手机（按 NSD 服务名记），用来判断「要不要主动问一下」。 */
        private const val KEY_KNOWN_PEERS = "known_peers"
        /** 上次自动弹窗的时间，避免一分钟一弹、天天打扰。 */
        private const val KEY_LAST_PROMPT = "last_auto_prompt_at"

        /** 自动提醒的冷却时间：6 小时内最多问一次。 */
        private const val PROMPT_COOLDOWN_MS = 6L * 60 * 60 * 1000

        /** 进入前台后多久才提醒（按需求：使用 1 分钟后）。 */
        private const val PROMPT_DELAY_MS = 60_000L
    }

    private val repository = SyncRepository(database)
    private val mediaStore = SyncMediaStore(context)
    private val syncManager = SyncManager(context)

    // 字段级 op 同步（对等、无主设备）
    private val opClock = com.example.xiaoouou.sync.OpClocks.of(database)
    private val opReconciler = com.example.xiaoouou.sync.OpReconciler(database, opClock)
    private val opMerger = com.example.xiaoouou.sync.OpMerger(database, opClock)
    private val ops = com.example.xiaoouou.sync.OpSyncGateway(
        database, opClock, opReconciler, opMerger
    )

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow<SyncUiState>(SyncUiState.Searching)
    val state: StateFlow<SyncUiState> = _state.asStateFlow()

    /** 同步进度：只在 Syncing 时有意义。 */
    private val _progress = MutableStateFlow(SyncProgress(0, "准备数据"))
    val progress: StateFlow<SyncProgress> = _progress.asStateFlow()

    /** 这次要同步哪些内容（界面上的勾选）。 */
    private val _content = MutableStateFlow(loadContent())
    val content: StateFlow<Set<String>> = _content.asStateFlow()

    private val _devices = MutableStateFlow<Map<String, SyncDevice>>(emptyMap())
    val devices: StateFlow<Map<String, SyncDevice>> = _devices.asStateFlow()

    private val _lastSyncAt = MutableStateFlow(readLastSyncAt())
    val lastSyncAt: StateFlow<Long> = _lastSyncAt.asStateFlow()

    /** 同步按钮防抖用 */
    private val _synchronizing = MutableStateFlow(false)
    val synchronizing: StateFlow<Boolean> = _synchronizing.asStateFlow()

    // ---------------- 自动同步提醒 ----------------

    /** 以前同步成功过的手机。 */
    private val _knownPeers = MutableStateFlow(loadKnownPeers())
    val knownPeers: StateFlow<Set<String>> = _knownPeers.asStateFlow()

    /** 非 null = 正在问「要不要和这台手机同步」。 */
    private val _autoPrompt = MutableStateFlow<SyncDevice?>(null)
    val autoPrompt: StateFlow<SyncDevice?> = _autoPrompt.asStateFlow()

    /** 自动同步进行中（界面上要显示进度）。 */
    private val _autoRunning = MutableStateFlow(false)
    val autoRunning: StateFlow<Boolean> = _autoRunning.asStateFlow()

    /** 自动同步的结果，用一句话告诉用户，读过就清空。 */
    private val _autoResult = MutableStateFlow<String?>(null)
    val autoResult: StateFlow<String?> = _autoResult.asStateFlow()

    /** 同步完成后自动查到的疑似重复（非空 = 弹窗让用户确认合并）。 */
    private val _syncedDuplicates =
        MutableStateFlow<List<com.example.xiaoouou.sync.DupCandidate>?>(null)
    val syncedDuplicates: StateFlow<List<com.example.xiaoouou.sync.DupCandidate>?> =
        _syncedDuplicates.asStateFlow()

    fun dismissSyncedDuplicates() {
        _syncedDuplicates.value = null
    }

    /**
     * 同步完成就查一次重。
     *
     * 按产品规则：只在 60 秒窗口内**标记**为疑似重复，绝不自动物理删除，
     * 但要让用户立刻看到（而不是自己去设置里找）。
     */
    private fun checkDuplicatesAfterSync() {
        viewModelScope.launch {
            val found = runCatching {
                com.example.xiaoouou.sync.DuplicateFinder.find(database)
            }.getOrDefault(emptyList())
            Log.d(TAG, "duplicates after sync: ${found.size}")
            if (found.isNotEmpty()) {
                _syncedDuplicates.value = found
            }
        }
    }

    /** 一键合并：每组保留较早的那条，把另一条软删（tombstone 会传给对方）。 */
    fun mergeAllSyncedDuplicates() {
        val list = _syncedDuplicates.value ?: return
        if (list.isEmpty()) return
        viewModelScope.launch {
            var merged = 0
            list.forEach { c ->
                runCatching {
                    when (c.entity) {
                        "feeding" -> database.feedingDao().markDeleted(c.dropSyncId)
                        "sleep" -> database.sleepDao().markDeleted(c.dropSyncId)
                        "diaper" -> database.diaperRecordDao().markDeleted(c.dropSyncId)
                    }
                    merged++
                }.onFailure { Log.w(TAG, "merge duplicate failed", it) }
            }
            runCatching { ops.reconcile() }
            val rest = runCatching {
                com.example.xiaoouou.sync.DuplicateFinder.find(database)
            }.getOrDefault(emptyList())
            _syncedDuplicates.value = if (rest.isEmpty()) null else rest
            _autoResult.value = "已合并 $merged 组疑似重复"
        }
    }

    private var noDeviceJob: Job? = null
    private var started = false
    private var foreground = false
    private var screenActive = false
    private var promptJob: Job? = null
    /** 设置里的「自动同步提醒」开关，默认关闭。 */
    private val autoPromptEnabled = MutableStateFlow(false)
    /** 这一次使用中已经问过的手机，避免用户点了「不用了」又反复弹。 */
    private val promptedThisSession = HashSet<String>()

    init {
        // v3：发出去的是字段级 op，不再发整库
        syncManager.localJsonProvider = { selection -> ops.exportOps(selection) }
        syncManager.remoteMerger = { json -> ops.applyOps(json) }
        // 媒体：发之前先扫本机文件；收到就落盘；合并完再把路径写回记录
        syncManager.mediaProvider = { selection ->
            mediaStore.outgoing(repository.collectMediaFiles(selection))
        }
        syncManager.mediaReceiver = { name, size, body ->
            mediaStore.receive(name, size, body)
        }
        syncManager.mediaApplier = { _ ->
            // 记录里只同步文件名，媒体落盘后按名字补本机路径
            ops.applyIncomingMedia()
            mediaStore.reset()
            0
        }
        // 发起同步前先把本地改动录成 op（漏判了也不会丢，下次比对能补上）
        syncManager.beforeSync = {
            runCatching { ops.reconcile() }
                .onFailure { Log.w(TAG, "reconcile before sync failed", it) }
        }
        syncManager.selectionProvider = { _content.value }
        syncManager.onProgress = { p -> _progress.value = p }
        syncManager.onDeviceFound = { device ->
            _devices.value = _devices.value + (device.serviceName to device)
            noDeviceJob?.cancel()
            if (_state.value is SyncUiState.Searching || _state.value is SyncUiState.DeviceFound) {
                _state.value = SyncUiState.DeviceFound(_devices.value.values.toList())
            }
        }
        syncManager.onDeviceLost = { name ->
            _devices.value = _devices.value - name
            if (_state.value is SyncUiState.DeviceFound) {
                _state.value = SyncUiState.DeviceFound(_devices.value.values.toList())
            }
        }
        syncManager.onError = { msg ->
            Log.e(TAG, "manager error: $msg")
            // 自己发起的同步还在跑时，别让接收侧的报错把「正在同步」顶掉
            if (!_synchronizing.value) {
                _state.value = SyncUiState.Error(msg)
            }
        }
        syncManager.onIncomingStarted = {
            if (!_synchronizing.value) {
                _progress.value = SyncProgress(1, "准备数据")
                _state.value = SyncUiState.Syncing
            }
        }
        syncManager.onIncomingMerged = { outcome ->
            // 对方连进来并合并完成，也算一次同步
            writeLastSyncAt()
            if (!_synchronizing.value) {
                showSuccess(outcome)
            }
        }
        // 谁和我同步成功过就记下来，下次同一个 WiFi 才能主动问
        syncManager.onPeerSynced = { name -> rememberPeer(name) }

        // 设置里关掉「自动同步提醒」时，立刻撤掉待弹的提醒
        viewModelScope.launch {
            settingsRepository.autoSyncPromptEnabled.collect { enabled ->
                autoPromptEnabled.value = enabled
                if (!enabled) {
                    promptJob?.cancel()
                    promptJob = null
                    _autoPrompt.value = null
                }
            }
        }
    }

    /** 记下「同步过的手机」，并落盘。 */
    private fun rememberPeer(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        if (_knownPeers.value.contains(trimmed)) return
        val next = _knownPeers.value + trimmed
        _knownPeers.value = next
        prefs.edit().putStringSet(KEY_KNOWN_PEERS, next).apply()
        Log.d(TAG, "remember synced peer: $trimmed")
    }

    private fun loadKnownPeers(): Set<String> =
        prefs.getStringSet(KEY_KNOWN_PEERS, null)?.filter { it.isNotBlank() }?.toSet() ?: emptySet()

    // ---------------- 自动同步提醒 ----------------

    /** 同步页打开/关闭时告知 ViewModel：页面上不要弹自动提醒，免得两个入口打架。 */
    fun onSyncScreenVisibility(visible: Boolean) {
        screenActive = visible
        if (visible) {
            promptJob?.cancel()
            promptJob = null
            _autoPrompt.value = null
        } else if (foreground) {
            // 离开同步页但 App 还在前台：继续挂着，对方连进来也能同步
            ensureRunning()
        }
    }

    /**
     * App 回到前台。
     *
     * 需求：和同步过的手机处在同一局域网、使用满 1 分钟后，主动问一句要不要同步。
     * 没定位权限 / 没连 WiFi / 没同步过任何手机 时安静地什么都不做。
     */
    fun startForegroundWatch() {
        foreground = true
        Log.d(
            TAG,
            "foreground watch: enabled=${autoPromptEnabled.value} peers=${_knownPeers.value.size} " +
                "screen=$screenActive wifi=${isOnWifi()}"
        )
        if (screenActive) return
        // 开关关掉时完全不打扰，也不占着 socket / 多播锁
        if (!autoPromptEnabled.value) return
        if (_knownPeers.value.isEmpty()) return
        if (!hasLocationPermission() || !isOnWifi()) return
        if (!ensureRunning()) return
        promptJob?.cancel()
        promptJob = viewModelScope.launch {
            delay(PROMPT_DELAY_MS)
            maybePrompt()
        }
    }

    /** App 进入后台：撤掉提醒；同步页没开着的话，把 socket 和多播锁也放掉。 */
    fun stopForegroundWatch() {
        foreground = false
        promptJob?.cancel()
        promptJob = null
        _autoPrompt.value = null
        if (!screenActive) {
            syncManager.stopAll()
            started = false
        }
    }

    /**
     * 离开同步页（但 App 可能还在前台）。
     *
     * 不再用 refresh()：那会把服务停掉又立刻拉起来，
     * 现在如果还在前台且开着自动提醒，就继续挂着等对方连进来。
     */
    fun leaveScreen() {
        onSyncScreenVisibility(false)
        promptJob?.cancel()
        promptJob = null
        if (!foreground) {
            syncManager.stopAll()
            started = false
            return
        }
        if (!autoPromptEnabled.value || _knownPeers.value.isEmpty()) {
            syncManager.stopAll()
            started = false
            return
        }
        promptJob = viewModelScope.launch {
            delay(PROMPT_DELAY_MS)
            maybePrompt()
        }
    }

    /** 1 分钟到点：只在「发现同步过的手机 + 不在冷却期」时才弹。 */
    private fun maybePrompt() {
        Log.d(
            TAG,
            "maybePrompt: devices=${_devices.value.keys} peers=${_knownPeers.value} " +
                "cooldownLeft=${
                    (PROMPT_COOLDOWN_MS - (System.currentTimeMillis() - prefs.getLong(KEY_LAST_PROMPT, 0L)))
                        .coerceAtLeast(0L) / 1000
                }s"
        )
        if (screenActive || _synchronizing.value || _autoRunning.value) return
        val lastPrompt = prefs.getLong(KEY_LAST_PROMPT, 0L)
        if (System.currentTimeMillis() - lastPrompt < PROMPT_COOLDOWN_MS) return
        val peer = _devices.value.values.firstOrNull {
            _knownPeers.value.contains(it.serviceName) && !promptedThisSession.contains(it.serviceName)
        } ?: return
        Log.d(TAG, "auto prompt for ${peer.serviceName}")
        promptedThisSession.add(peer.serviceName)
        prefs.edit().putLong(KEY_LAST_PROMPT, System.currentTimeMillis()).apply()
        _autoPrompt.value = peer
    }

    /** 用户点了「不用了」：关掉弹窗，这一次使用里不再问同一台。 */
    fun dismissAutoPrompt() {
        _autoPrompt.value = null
    }

    /** 用户点了「开始同步」：直接开始，不再跳同步页。 */
    fun acceptAutoPrompt() {
        val device = _autoPrompt.value ?: return
        _autoPrompt.value = null
        if (_synchronizing.value) return
        _synchronizing.value = true
        _autoRunning.value = true
        _progress.value = SyncProgress(1, "准备数据")
        mediaStore.reset()
        viewModelScope.launch {
            try {
                val outcome = syncManager.syncWith(device)
                writeLastSyncAt()
                rememberPeer(device.serviceName)
                _autoResult.value = buildString {
                    append("同步完成：新增 ${outcome.addedRecords} 条记录")
                    if (outcome.mediaReceived > 0) append("，收到 ${outcome.mediaReceived} 个图片/视频")
                }
                checkDuplicatesAfterSync()
            } catch (t: java.net.ConnectException) {
                Log.w(TAG, "auto sync connect failed", t)
                _autoResult.value = "连不上对方（可能已经离开 WiFi）。可以进「设置 → 数据与同步」再试"
            } catch (t: Throwable) {
                Log.w(TAG, "auto sync failed", t)
                _autoResult.value = "同步没成功，可以进「设置 → 数据与同步」手动再试"
            } finally {
                _synchronizing.value = false
                _autoRunning.value = false
            }
        }
    }

    fun consumeAutoResult() {
        _autoResult.value = null
    }

    /** 真正把服务/发现拉起来（不碰界面状态），已经起过就返回 true。 */
    private fun ensureRunning(): Boolean {
        if (started) return true
        return try {
            syncManager.start()
            syncManager.discoverServices()
            started = true
            true
        } catch (t: Throwable) {
            Log.e(TAG, "ensureRunning failed", t)
            false
        }
    }

    /** 成功后展示 3 秒结果，再回到设备列表（发起方和接收方共用）。 */
    private fun showSuccess(outcome: com.example.xiaoouou.sync.SyncOutcome) {
        _state.value = SyncUiState.Success(outcome.addedRecords, outcome.mediaReceived)
        // 同步落库后立刻查一次重，发现疑似重复直接弹给用户
        checkDuplicatesAfterSync()
        viewModelScope.launch {
            delay(3_000)
            if (_state.value is SyncUiState.Success) {
                _state.value = if (_devices.value.isEmpty()) {
                    SyncUiState.Searching
                } else {
                    SyncUiState.DeviceFound(_devices.value.values.toList())
                }
            }
        }
    }

    // ---------------- 同步内容勾选 ----------------

    /** 勾选 / 取消某一项，立即落盘，下次进来还是这套。 */
    fun toggleContent(key: String, enabled: Boolean) {
        val next = if (enabled) _content.value + key else _content.value - key
        // 「图片/视频」依赖日记和便便，两个都不勾时它也没意义，但仍允许单独留着
        _content.value = next
        prefs.edit().putStringSet(KEY_CONTENT, next).apply()
    }

    fun setAllContent(enabled: Boolean) {
        val next = if (enabled) SyncContent.ALL else emptySet()
        _content.value = next
        prefs.edit().putStringSet(KEY_CONTENT, next).apply()
    }

    private fun loadContent(): Set<String> {
        val saved = prefs.getStringSet(KEY_CONTENT, null) ?: return SyncContent.ALL
        // 只认认识的 key，避免旧版本残留导致「明明勾了却没同步」
        val known = saved.filter { SyncContent.ALL.contains(it) }.toSet()
        return if (known.isEmpty()) SyncContent.ALL else known
    }

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    /** 是否连着 WiFi（没有 WiFi 时 NSD 搜不到任何东西）。 */
    fun isOnWifi(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    /** 当前 WiFi 名字，拿不到就返回 null。 */
    @Suppress("DEPRECATION")
    fun currentSsid(): String? {
        return try {
            val wm = context.applicationContext
                .getSystemService(Context.WIFI_SERVICE) as WifiManager
            val raw = wm.connectionInfo?.ssid ?: return null
            raw.trim('"').takeIf { it.isNotBlank() && it != "<unknown ssid>" }
        } catch (t: Throwable) {
            null
        }
    }

    /** 进入页面时调用：先判权限，再判 WiFi，然后才启动。 */
    fun start() {
        onSyncScreenVisibility(true)
        if (!hasLocationPermission()) {
            _state.value = SyncUiState.NoLocationPermission
            return
        }
        if (!isOnWifi()) {
            _state.value = SyncUiState.NoWifi
            return
        }
        if (started) return
        _state.value = SyncUiState.Searching
        _devices.value = emptyMap()
        if (!ensureRunning()) {
            _state.value = SyncUiState.Error("启动失败，请重试")
            return
        }
        // 30 秒没搜到就给排查建议
        noDeviceJob?.cancel()
        noDeviceJob = viewModelScope.launch {
            delay(30_000)
            if (_devices.value.isEmpty()) {
                _state.value = SyncUiState.Error(
                    "未发现其他设备，请确认：\n" +
                        "1. 对方已打开小欧欧并进入本页面\n" +
                        "2. 两台手机连的是同一个 WiFi\n" +
                        "3. 路由器没有开启 AP 隔离"
                )
            }
        }
    }

    fun refresh() {
        noDeviceJob?.cancel()
        mediaStore.reset()
        _progress.value = SyncProgress(0, "准备数据")
        syncManager.stopAll()
        started = false
        _devices.value = emptyMap()
        start()
    }

    fun syncWith(device: SyncDevice) {
        if (_synchronizing.value) return
        if (_content.value.isEmpty()) {
            _state.value = SyncUiState.Error("先勾选至少一项要同步的内容")
            return
        }
        _synchronizing.value = true
        _state.value = SyncUiState.Syncing
        _progress.value = SyncProgress(1, "准备数据")
        mediaStore.reset()
        viewModelScope.launch {
            try {
                val outcome = syncManager.syncWith(device)
                writeLastSyncAt()
                showSuccess(outcome)
            } catch (t: java.net.ConnectException) {
                // 端口是发现时抓的：对方中途退出/重进同步页会换端口，这里给出可操作的提示
                Log.w(TAG, "connect failed", t)
                _state.value = SyncUiState.Error(
                    "连不上对方：对方可能刚离开过同步页（端口变了）。" +
                        "点右上角刷新，等对方重新出现后再点同步"
                )
            } catch (t: java.net.SocketTimeoutException) {
                _state.value = SyncUiState.Error(
                    "等不到对方回应：确认对方也停在「局域网快速同步」页面，然后重试"
                )
            } catch (t: IllegalStateException) {
                Log.w(TAG, "sync aborted", t)
                _state.value = SyncUiState.Error(t.message ?: "同步中断，请重试")
            } catch (t: java.io.IOException) {
                Log.w(TAG, "sync io failed", t)
                _state.value = SyncUiState.Error(
                    "同步中断（${t.message ?: t.javaClass.simpleName}），请两台手机都停在同步页再试"
                )
            } catch (t: Throwable) {
                Log.e(TAG, "sync failed", t)
                _state.value = SyncUiState.Error("同步失败：${t.message ?: t.javaClass.simpleName}")
            } finally {
                _synchronizing.value = false
            }
        }
    }

    private fun readLastSyncAt(): Long {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return sp.getLong(KEY_LAST_SYNC, 0L)
    }

    private fun writeLastSyncAt() {
        val now = System.currentTimeMillis()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putLong(KEY_LAST_SYNC, now).apply()
        _lastSyncAt.value = now
    }

    override fun onCleared() {
        super.onCleared()
        noDeviceJob?.cancel()
        syncManager.destroy()
    }
}
