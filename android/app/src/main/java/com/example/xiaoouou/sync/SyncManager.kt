// 文件路径：app/src/main/java/com/example/xiaoouou/sync/SyncManager.kt
package com.example.xiaoouou.sync

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket

/**
 * 一次同步的结果：新增记录数 + 收下的媒体文件数。
 */
data class SyncOutcome(
    val addedRecords: Int = 0,
    val mediaReceived: Int = 0
)

/**
 * 局域网自动发现 + 同步。
 *
 * 做法：NSD（DNS-SD）广播自己，同时监听一个动态端口的 ServerSocket；
 * 对方连进来或者我们连出去，双方各发一份全量记录，各自按 syncId 合并。
 * 文字合并之后还有一段媒体阶段，把日记图片/视频与便便照片也传过去。
 */
class SyncManager(private val context: Context) {

    companion object {
        private const val TAG = "SyncManager"
        /** 结尾必须有点，写成 "_xiaouoo._tcp" 会静默失败 */
        private const val SERVICE_TYPE = "_xiaouoo._tcp."
    }

    private val nsdManager =
        context.getSystemService(Context.NSD_SERVICE) as NsdManager

    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    /** 不带 MulticastLock 时，国产 ROM 常把多播包丢掉，表现为「一台设备都搜不到」 */
    private val multicastLock: WifiManager.MulticastLock =
        wifiManager.createMulticastLock("xiaouou_nsd").apply {
            setReferenceCounted(true)
        }

    private var serverSocket: ServerSocket? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var isRegistered = false
    private var acceptJob: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // 由外部注入：拿本地 JSON / 合并对方 JSON
    // 参数是「这次要同步哪些内容」，由界面上的勾选决定
    var localJsonProvider: (suspend (Set<String>) -> String)? = null
    var remoteMerger: (suspend (String) -> Int)? = null
    /** 收发前先把本地改动录成 op（v3 起 payload 是 op 列表）。 */
    var beforeSync: (suspend () -> Unit)? = null

    /** 本机要发出去的图片/视频（同样按勾选过滤）。 */
    var mediaProvider: (suspend (Set<String>) -> List<SyncMediaFile>)? = null

    /** 收到一个媒体文件时的落盘入口，返回是否成功。 */
    var mediaReceiver: ((name: String, size: Long, body: java.io.InputStream) -> Boolean)? = null

    /** 合并完成后，把收到的媒体路径写回数据库。 */
    var mediaApplier: (suspend (remoteJson: String) -> Int)? = null

    /** 本机这一轮勾选了哪些内容。 */
    var selectionProvider: (() -> Set<String>)? = null

    /** 进度回调（后台线程），界面据此画进度条。 */
    var onProgress: ((SyncProgress) -> Unit)? = null

    var onDeviceFound: ((SyncDevice) -> Unit)? = null
    var onDeviceLost: ((String) -> Unit)? = null
    var onError: ((String) -> Unit)? = null
    /** 对方连进来了，界面切到「正在同步 + 进度条」 */
    var onIncomingStarted: (() -> Unit)? = null
    /** 别人连进来并合并完成后回调 */
    var onIncomingMerged: ((SyncOutcome) -> Unit)? = null
    /** 和谁同步成功了（用来记住「同步过的手机」，下次自动提醒） */
    var onPeerSynced: ((String) -> Unit)? = null

    private val deviceName: String by lazy {
        val global = try {
            Settings.Global.getString(context.contentResolver, "device_name")
        } catch (t: Throwable) {
            null
        }
        val raw = global?.takeIf { it.isNotBlank() }
            ?: Build.MODEL?.takeIf { it.isNotBlank() }
            ?: "未知设备"
        "小欧欧-$raw"
    }

    // ---------------- 服务端 ----------------

    /** 启动服务：先开 ServerSocket，再注册 NSD。 */
    fun start() {
        startServer()
        registerService()
    }

    private fun startServer() {
        if (serverSocket != null) return
        try {
            // 端口交给系统分配，禁止硬编码
            val ss = ServerSocket(0)
            serverSocket = ss
            Log.d(TAG, "server started on port ${ss.localPort}")
            acceptJob = scope.launch {
                while (true) {
                    val socket = try {
                        ss.accept()
                    } catch (t: Throwable) {
                        Log.d(TAG, "accept loop end: ${t.message}")
                        break
                    }
                    launch { handleIncoming(socket) }
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "start server failed", t)
            onError?.invoke("启动本地服务失败：${t.message}")
        }
    }

    private suspend fun handleIncoming(socket: Socket) {
        val wire = SyncWire(socket.getInputStream(), socket.getOutputStream())
        try {
            socket.soTimeout = 20_000
            Log.d(TAG, "incoming connection from ${socket.inetAddress?.hostAddress}")
            val selection = selectionProvider?.invoke() ?: SyncContent.ALL
            val first = wire.readJson()
            val peerHello = SocketSyncProtocol.parseManifest(first)
            // 对方主动连进来也要显示进度，否则界面上还是「正在搜索…」，像没反应
            onIncomingStarted?.invoke()
            if (peerHello == null) {
                // v3 起不再兼容 v2 的"整条记录同步"：两端都必须是 2.4.0+
                throw IllegalStateException(
                    "对方是小欧欧旧版本（2.3.9 及以前）。\n" +
                        "请两台手机都升级到 2.4.0 以上再同步，否则会互相覆盖错数据。"
                )
            }

            socket.soTimeout = 60_000
            beforeSync?.invoke()
            val local = exportJson(selection)
            val outgoing = exportMedia(selection)
            val mine = SocketSyncProtocol.manifestOf(local, outgoing, deviceName)
            wire.writeJson(SocketSyncProtocol.manifestToJson(mine))

            // 顺序固定：发起方先发完，接收方再回发。两边同时写会把 TCP 缓冲写满卡住。
            val received = receivePayload(wire, peerHello, 5)
            val sent = sendPayload(wire, local, outgoing, mine, 55)
            Log.d(TAG, "transferred: in=${received.second} media, out=$sent bytes")

            report(95, "合并记录")
            val added = remoteMerger?.invoke(received.first) ?: 0
            try {
                mediaApplier?.invoke(received.first)
            } catch (t: Throwable) {
                Log.w(TAG, "apply incoming media failed", t)
            }
            Log.d(TAG, "merged $added records, ${received.second} media files from incoming device")
            // 记住这台手机：下次再连同一个 WiFi，就能主动问「要不要同步」
            peerHello.device.takeIf { it.isNotBlank() }?.let { onPeerSynced?.invoke(it) }
            onIncomingMerged?.invoke(SyncOutcome(added, received.second))
        } catch (t: Throwable) {
            Log.e(TAG, "handle incoming failed", t)
            onError?.invoke("对方同步中断：${t.message ?: t.javaClass.simpleName}")
        } finally {
            closeQuietly(socket)
        }
    }

    private fun closeQuietly(socket: Socket?) {
        try {
            socket?.close()
        } catch (t: Throwable) {
            Log.w(TAG, "close socket failed", t)
        }
    }

    private fun report(percent: Int, label: String, detail: String = "") {
        onProgress?.invoke(SyncProgress(percent.coerceIn(0, 100), label, detail))
    }

    private fun mb(bytes: Long): String = String.format(
        java.util.Locale.CHINA,
        "%.1f MB",
        bytes / 1024.0 / 1024.0
    )

    private suspend fun exportJson(selection: Set<String>): String =
        localJsonProvider?.invoke(selection) ?: "{}"

    private suspend fun exportMedia(selection: Set<String>): List<SyncMediaFile> = try {
        mediaProvider?.invoke(selection) ?: emptyList()
    } catch (t: Throwable) {
        Log.w(TAG, "collect outgoing media failed", t)
        emptyList()
    }

    /**
     * 收对方的数据：文字 + 媒体。[basePercent] 是进度条上的起点，
     * 这一段占 40%（0→5、5→45 这种）。
     */
    private fun receivePayload(
        wire: SyncWire,
        peer: SyncManifest,
        basePercent: Int
    ): Pair<String, Int> {
        report(basePercent, "接收数据", "文字")
        val json = wire.readJson()
        var saved = 0
        val total = peer.mediaBytes
        val receiver = mediaReceiver
        wire.readMedia(
            onFile = { name, size, body ->
                val ok = receiver?.invoke(name, size, body) ?: false
                if (ok) saved++
                ok
            },
            onBytes = { got ->
                if (total > 0) {
                    report(
                        basePercent + 5 + (35 * got / total).toInt(),
                        "接收图片/视频",
                        "${mb(got)} / ${mb(total)}"
                    )
                }
            }
        )
        report(basePercent + 40, "接收数据", "完成")
        return json to saved
    }

    /** 发本机的数据：文字 + 媒体，占进度条 40%。 */
    private fun sendPayload(
        wire: SyncWire,
        json: String,
        media: List<SyncMediaFile>,
        mine: SyncManifest,
        basePercent: Int
    ): Long {
        report(basePercent, "发送数据", "文字")
        wire.writeJson(json)
        val total = mine.mediaBytes
        val sent = wire.writeMedia(media) { done ->
            if (total > 0) {
                report(
                    basePercent + 5 + (35 * done / total).toInt(),
                    "发送图片/视频",
                    "${mb(done)} / ${mb(total)}"
                )
            }
        }
        report(basePercent + 40, "发送数据", "完成")
        return sent
    }

    // ---------------- 注册 ----------------

    private fun registerService() {
        val ss = serverSocket ?: return
        if (isRegistered) {
            Log.d(TAG, "already registered, skip")
            return
        }
        val info = NsdServiceInfo().apply {
            serviceName = deviceName
            serviceType = SERVICE_TYPE
            port = ss.localPort
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {
                isRegistered = true
                Log.d(TAG, "service registered: ${info.serviceName} port=${info.port}")
            }

            override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {
                isRegistered = false
                Log.e(TAG, "onRegistrationFailed code=$errorCode name=${info.serviceName}")
                onError?.invoke(registrationErrorText(errorCode))
            }

            override fun onServiceUnregistered(info: NsdServiceInfo) {
                isRegistered = false
                Log.d(TAG, "service unregistered: ${info.serviceName}")
            }

            override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) {
                isRegistered = false
                Log.e(TAG, "onUnregistrationFailed code=$errorCode")
            }
        }
        registrationListener = listener
        try {
            nsdManager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (e: IllegalArgumentException) {
            // 重复注册会抛这个，先注销再重试一次
            Log.e(TAG, "register threw IllegalArgumentException, retry", e)
            try {
                registrationListener?.let { nsdManager.unregisterService(it) }
            } catch (t: Throwable) {
                Log.w(TAG, "unregister before retry failed", t)
            }
            isRegistered = false
            try {
                nsdManager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
            } catch (t: Throwable) {
                Log.e(TAG, "retry register failed", t)
                onError?.invoke("网络服务注册失败，请检查 WiFi 连接")
            }
        }
    }

    // ---------------- 发现 ----------------

    fun discoverServices() {
        // 多播锁：不持有就搜不到设备
        try {
            if (!multicastLock.isHeld) multicastLock.acquire()
            Log.d(TAG, "multicast lock acquired")
        } catch (t: Throwable) {
            Log.e(TAG, "acquire multicast lock failed", t)
        }

        if (discoveryListener != null) {
            Log.d(TAG, "discovery already running")
            return
        }
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {
                Log.d(TAG, "onDiscoveryStarted $serviceType")
            }

            override fun onDiscoveryStopped(serviceType: String) {
                Log.d(TAG, "onDiscoveryStopped $serviceType")
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.e(TAG, "onStartDiscoveryFailed code=$errorCode")
                onError?.invoke(discoveryErrorText(errorCode))
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.e(TAG, "onStopDiscoveryFailed code=$errorCode")
            }

            override fun onServiceFound(info: NsdServiceInfo) {
                Log.d(TAG, "onServiceFound ${info.serviceName} ${info.serviceType}")
                if (info.serviceType != SERVICE_TYPE) return
                resolveService(info)
            }

            override fun onServiceLost(info: NsdServiceInfo) {
                Log.d(TAG, "onServiceLost ${info.serviceName}")
                onDeviceLost?.invoke(info.serviceName)
            }
        }
        discoveryListener = listener
        try {
            nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (t: Throwable) {
            Log.e(TAG, "discoverServices failed", t)
            onError?.invoke("搜索设备失败，请检查 WiFi 连接")
            discoveryListener = null
        }
    }

    private fun resolveService(info: NsdServiceInfo) {
        val listener = object : NsdManager.ResolveListener {
            override fun onServiceResolved(resolved: NsdServiceInfo) {
                val host = resolved.host?.hostAddress
                Log.d(TAG, "onServiceResolved ${resolved.serviceName} -> $host:${resolved.port}")
                if (host == null) {
                    Log.e(TAG, "resolved host is null")
                    return
                }
                // 过滤掉自己：同一台手机开两个实例、或者 WiFi + 移动网络各有 IP 时，
                // 只能比「第一个 IPv4」会漏掉自己（手机双网卡很常见）
                if (localIpAddresses().contains(host)) {
                    Log.d(TAG, "skip self device $host")
                    return
                }
                onDeviceFound?.invoke(
                    SyncDevice(
                        serviceName = resolved.serviceName,
                        host = host,
                        port = resolved.port
                    )
                )
            }

            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                Log.e(TAG, "onResolveFailed ${info.serviceName} code=$errorCode")
            }
        }
        try {
            nsdManager.resolveService(info, listener)
        } catch (t: Throwable) {
            Log.e(TAG, "resolveService failed", t)
        }
    }

    /** 取本机所有 IPv4，用来过滤「发现了自己」（双网卡时只有一个会漏）。 */
    fun localIpAddresses(): Set<String> {
        return try {
            NetworkInterface.getNetworkInterfaces().toList()
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .filter { !it.isLoopbackAddress }
                .mapNotNull { it.hostAddress }
                .toSet()
        } catch (t: Throwable) {
            Log.w(TAG, "localIpAddresses failed", t)
            emptySet()
        }
    }

    // ---------------- 客户端同步 ----------------

    suspend fun syncWith(device: SyncDevice): SyncOutcome = withContext(Dispatchers.IO) {
        val selection = selectionProvider?.invoke() ?: SyncContent.ALL
        var socket: Socket? = null
        try {
            report(1, "准备数据", "整理本机记录")
            beforeSync?.invoke()
            val local = exportJson(selection)
            val outgoing = exportMedia(selection)
            val mine = SocketSyncProtocol.manifestOf(local, outgoing, deviceName)

            socket = Socket()
            socket.connect(java.net.InetSocketAddress(device.host, device.port), 8_000)
            socket.soTimeout = 60_000
            Log.d(TAG, "connected to ${device.host}:${device.port}")
            val wire = SyncWire(socket.getInputStream(), socket.getOutputStream())

            // 1) 握手：先报「我要发多少」
            wire.writeJson(SocketSyncProtocol.manifestToJson(mine))
            val reply = try {
                wire.readJson()
            } catch (t: java.io.IOException) {
                throw IllegalStateException(
                    "对方没有响应，可能已经离开同步页（对方是旧版本时也会这样），请两台手机都停在同步页再试",
                    t
                )
            }
            val peer = SocketSyncProtocol.parseManifest(reply)
            if (peer == null) {
                throw IllegalStateException(
                    "对方是小欧欧旧版本（2.3.9 及以前）。\n" +
                        "请两台手机都升级到 2.4.0 以上再同步，否则会互相覆盖错数据。"
                )
            }

            // 2) 发起方先发完（文字 + 媒体），再收对方的
            sendPayload(wire, local, outgoing, mine, 5)
            val received = receivePayload(wire, peer, 50)

            report(95, "合并记录")
            val added = remoteMerger?.invoke(received.first) ?: 0
            try {
                mediaApplier?.invoke(received.first)
            } catch (t: Throwable) {
                Log.w(TAG, "apply incoming media failed", t)
            }
            report(100, "完成")
            // 记住这台手机：下次再连同一个 WiFi，就能主动问「要不要同步」
            onPeerSynced?.invoke(device.serviceName)
            SyncOutcome(added, received.second)
        } finally {
            closeQuietly(socket)
        }
    }

    // ---------------- 收尾 ----------------

    fun stopAll() {
        discoveryListener?.let {
            try {
                nsdManager.stopServiceDiscovery(it)
                Log.d(TAG, "stopServiceDiscovery ok")
            } catch (t: Throwable) {
                Log.w(TAG, "stopServiceDiscovery failed", t)
            }
        }
        discoveryListener = null

        if (isRegistered) {
            registrationListener?.let {
                try {
                    nsdManager.unregisterService(it)
                    Log.d(TAG, "unregisterService ok")
                } catch (t: Throwable) {
                    Log.w(TAG, "unregisterService failed", t)
                }
            }
        }
        registrationListener = null
        isRegistered = false

        acceptJob?.cancel()
        acceptJob = null
        try {
            serverSocket?.close()
            Log.d(TAG, "server socket closed")
        } catch (t: Throwable) {
            Log.w(TAG, "close server socket failed", t)
        }
        serverSocket = null

        // acquire / release 必须配对，release 包一层防 IllegalStateException
        try {
            if (multicastLock.isHeld) {
                multicastLock.release()
                Log.d(TAG, "multicast lock released")
            }
        } catch (t: Throwable) {
            Log.w(TAG, "release multicast lock failed", t)
        }
    }

    /** 彻底销毁（页面退出时调用）。 */
    fun destroy() {
        stopAll()
        scope.cancel()
    }

    // ---------------- 错误码 → 中文 ----------------

    private fun registrationErrorText(code: Int): String = when (code) {
        NsdManager.FAILURE_INTERNAL_ERROR -> "系统内部错误，请重试"
        NsdManager.FAILURE_ALREADY_ACTIVE -> "服务已在注册中，请稍候"
        NsdManager.FAILURE_MAX_LIMIT -> "服务数量已达上限，请重启应用"
        else -> "网络服务注册失败，请检查 WiFi 连接（$code）"
    }

    private fun discoveryErrorText(code: Int): String = when (code) {
        NsdManager.FAILURE_INTERNAL_ERROR -> "系统内部错误，请重试"
        NsdManager.FAILURE_ALREADY_ACTIVE -> "搜索已在运行"
        NsdManager.FAILURE_MAX_LIMIT -> "搜索数量已达上限，请重启应用"
        else -> "搜索设备失败，请检查 WiFi 连接（$code）"
    }
}
