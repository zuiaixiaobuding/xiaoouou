// 文件路径：app/src/main/java/com/example/xiaoouou/sync/SocketSyncProtocol.kt
package com.example.xiaoouou.sync

import android.util.Log
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/** 一个要发给对方的媒体文件。[key] 是两边认得出的文件名（basename）。 */
data class SyncMediaFile(val key: String, val file: File)

/** 握手时互相告知「我这边要发多少」。进度条靠它算百分比。 */
data class SyncManifest(
    val jsonBytes: Long,
    val mediaBytes: Long,
    val mediaCount: Int,
    /** 对方设备名（和 NSD 广播的名字一致），用来记住「同步过的那台手机」。 */
    val device: String = ""
) {
    val totalBytes: Long get() = jsonBytes + mediaBytes
}

/** 同步进度：百分比 + 给用户看的一句话。 */
data class SyncProgress(
    val percent: Int,
    val label: String,
    val detail: String = ""
)

/**
 * 局域网同步的传输协议 v2。
 *
 * 和 v1（2.3.2 及更早）的区别：
 * 1. 先握手（[SyncManifest]），双方都知道对方要发多少字节 → 能做进度条；
 * 2. 传输严格分先后：发起方先把「文字 + 媒体」全部发完，接收方再回发。
 *    v1 是两边同时写，数据量一大就可能互相把 TCP 缓冲写满而卡住；
 * 3. 对方是老版本时自动降级成「只同步文字」，不会因为多出来的帧而报错。
 *
 * 帧格式沿用 v1：int32 大端长度 + UTF-8 JSON。
 * 媒体帧：int32 文件名长度 + 文件名 + int64 字节数 + 原始字节，最后 int32 0 结束。
 */
object SocketSyncProtocol {

    private const val TAG = "SocketSync"
    const val PROTO = 3
    const val MAGIC = "XOO"

    /** 单个媒体文件上限 200MB；一次同步的媒体总量上限 1GB。 */
    const val MAX_MEDIA_FILE = 200L * 1024 * 1024
    const val MAX_MEDIA_TOTAL = 1024L * 1024 * 1024
    private const val MAX_FRAME = 16 * 1024 * 1024

    fun manifestOf(
        json: String,
        media: List<SyncMediaFile>,
        device: String = ""
    ): SyncManifest = SyncManifest(
        jsonBytes = json.toByteArray(Charsets.UTF_8).size.toLong(),
        mediaBytes = media.sumOf { if (it.file.exists()) it.file.length() else 0L },
        mediaCount = media.count { it.file.exists() && it.file.length() > 0 },
        device = device
    )

    fun manifestToJson(m: SyncManifest): String = JSONObject().apply {
        put("magic", MAGIC)
        put("proto", PROTO)
        put("jsonBytes", m.jsonBytes)
        put("mediaBytes", m.mediaBytes)
        put("mediaCount", m.mediaCount)
        put("device", m.device)
    }.toString()

    /** 解析握手帧；不是握手（比如老版本发来的数据）时返回 null。 */
    fun parseManifest(json: String): SyncManifest? = try {
        val o = JSONObject(json)
        if (o.optString("magic") != MAGIC) {
            null
        } else if (o.optInt("proto", 0) < PROTO) {
            null
        } else {
            SyncManifest(
                jsonBytes = o.optLong("jsonBytes", 0L),
                mediaBytes = o.optLong("mediaBytes", 0L),
                mediaCount = o.optInt("mediaCount", 0),
                device = o.optString("device", "")
            )
        }
    } catch (t: Throwable) {
        null
    }
}

/**
 * 一个连接上的读写封装。
 *
 * 读用不带缓冲的 DataInputStream：BufferedInputStream 会预读，把下一帧的字节
 * 吃进自己的缓冲再丢掉，媒体阶段必然错位。
 */
class SyncWire(input: InputStream, output: OutputStream) {

    private val dis = DataInputStream(input)
    private val dos = DataOutputStream(BufferedOutputStream(output, 64 * 1024))

    fun writeJson(json: String) {
        val body = json.toByteArray(Charsets.UTF_8)
        dos.writeInt(body.size)
        dos.write(body)
        dos.flush()
    }

    fun readJson(): String {
        val length = dis.readInt()
        if (length <= 0 || length > 16 * 1024 * 1024) {
            throw IllegalStateException("同步数据长度异常：$length")
        }
        val body = ByteArray(length)
        dis.readFully(body)
        return String(body, Charsets.UTF_8)
    }

    /**
     * 发媒体（含结束标记）。[onBytes] 按累计字节回调，用来推进度条。
     * @return 实际发出的字节数
     */
    fun writeMedia(files: List<SyncMediaFile>, onBytes: (Long) -> Unit = {}): Long {
        var sent = 0L
        for (item in files) {
            val file = item.file
            if (!file.exists() || file.length() <= 0L) continue
            if (file.length() > SocketSyncProtocol.MAX_MEDIA_FILE) {
                Log.w("SyncWire", "skip too large media: ${file.name} ${file.length()}")
                continue
            }
            if (sent + file.length() > SocketSyncProtocol.MAX_MEDIA_TOTAL) {
                Log.w("SyncWire", "media budget exceeded, skip rest")
                break
            }
            val name = item.key.toByteArray(Charsets.UTF_8)
            dos.writeInt(name.size)
            dos.write(name)
            dos.writeLong(file.length())
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n <= 0) break
                    dos.write(buffer, 0, n)
                    sent += n
                    onBytes(sent)
                }
            }
        }
        dos.writeInt(0)
        dos.flush()
        return sent
    }

    /**
     * 收媒体，直到对方的结束标记。
     * @return 成功落盘的文件数
     */
    fun readMedia(
        onFile: (name: String, size: Long, body: InputStream) -> Boolean,
        onBytes: (Long) -> Unit = {}
    ): Int {
        var count = 0
        var total = 0L
        while (true) {
            val nameLen = try {
                dis.readInt()
            } catch (t: Throwable) {
                // 对方老版本没有媒体阶段，直接断开了：当作结束
                break
            }
            if (nameLen == 0) break
            if (nameLen < 0 || nameLen > 512) {
                throw IllegalStateException("媒体文件名长度异常：$nameLen")
            }
            val nameBytes = ByteArray(nameLen)
            dis.readFully(nameBytes)
            val name = String(nameBytes, Charsets.UTF_8)
            val size = dis.readLong()
            if (size < 0 || size > SocketSyncProtocol.MAX_MEDIA_FILE ||
                total + size > SocketSyncProtocol.MAX_MEDIA_TOTAL
            ) {
                throw IllegalStateException("媒体大小异常：$name $size")
            }
            val bounded = BoundedInputStream(dis, size) { read -> onBytes(total + read) }
            var ok = false
            try {
                ok = onFile(name, size, bounded)
            } catch (t: Throwable) {
                Log.w("SyncWire", "save media failed: $name", t)
            } finally {
                bounded.drain()
            }
            if (ok) count++
            total += size
            onBytes(total)
        }
        return count
    }

    /** 只允许读 [limit] 字节，并报告已读进度。 */
    private class BoundedInputStream(
        private val inner: InputStream,
        private val limit: Long,
        private val onProgress: (Long) -> Unit
    ) : InputStream() {
        private var read = 0L

        override fun read(): Int {
            if (read >= limit) return -1
            val b = inner.read()
            if (b >= 0) {
                read++
                onProgress(read)
            }
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (read >= limit) return -1
            val want = minOf(len.toLong(), limit - read).toInt()
            val n = inner.read(b, off, want)
            if (n > 0) {
                read += n
                onProgress(read)
            }
            return n
        }

        fun drain() {
            val left = limit - read
            if (left <= 0) return
            try {
                val buffer = ByteArray(8 * 1024)
                var remaining = left
                while (remaining > 0) {
                    val n = inner.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                    if (n <= 0) break
                    remaining -= n
                }
            } catch (t: Throwable) {
                Log.w("SyncWire", "drain media failed", t)
            }
        }
    }
}
