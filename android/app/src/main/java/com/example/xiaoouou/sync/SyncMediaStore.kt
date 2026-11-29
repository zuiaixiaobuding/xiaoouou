// 文件路径：app/src/main/java/com/example/xiaoouou/sync/SyncMediaStore.kt
package com.example.xiaoouou.sync

import android.content.Context
import android.os.Environment
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID

/**
 * 局域网同步的媒体落盘/取件。
 *
 * 图片存进 Pictures、视频存进 Movies（和拍照、日记选图时的目录保持一致，
 * 相册里能直接看到）；文件名换成新的 UUID，避免两边的同名文件互相覆盖。
 */
class SyncMediaStore(private val context: Context) {

    companion object {
        private const val TAG = "SyncMediaStore"
        private val VIDEO_EXTS = setOf("mp4", "mov", "3gp", "mkv", "webm", "avi", "m4v")
    }

    /** 对方文件名 → 本机绝对路径。 */
    private val received = LinkedHashMap<String, String>()

    fun reset() {
        received.clear()
    }

    fun receivedCount(): Int = received.size

    fun mapping(): Map<String, String> = received

    /** 本机要发出去的媒体：去重、去掉不存在或空文件。 */
    fun outgoing(files: List<File>): List<SyncMediaFile> {
        val seen = HashSet<String>()
        val result = ArrayList<SyncMediaFile>()
        for (f in files) {
            if (!f.exists() || f.length() <= 0L) continue
            val key = f.name
            if (key.isBlank() || !seen.add(key)) continue
            result.add(SyncMediaFile(key = key, file = f))
        }
        return result
    }

    /** 收到一个文件：落盘到本机目录，成功返回 true。 */
    fun receive(name: String, size: Long, body: InputStream): Boolean {
        val safeName = name.substringAfterLast('/').substringAfterLast('\\').trim()
        if (safeName.isEmpty()) return false
        val ext = safeName.substringAfterLast('.', "").lowercase()
        val isVideo = ext in VIDEO_EXTS
        val dir = try {
            context.getExternalFilesDir(
                if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
            )
        } catch (t: Throwable) {
            Log.w(TAG, "getExternalFilesDir failed", t)
            null
        } ?: context.filesDir
        if (!dir.exists() && !dir.mkdirs()) return false

        val suffix = if (ext.isBlank()) "bin" else ext
        val target = File(dir, "sync_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$suffix")
        var written = 0L
        try {
            FileOutputStream(target).use { out ->
                val buffer = ByteArray(64 * 1024)
                while (written < size) {
                    val want = minOf(buffer.size.toLong(), size - written).toInt()
                    val n = body.read(buffer, 0, want)
                    if (n <= 0) break
                    out.write(buffer, 0, n)
                    written += n
                }
                out.flush()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "write media failed: $safeName", t)
            target.delete()
            return false
        }
        if (written != size) {
            Log.w(TAG, "media truncated: $safeName $written/$size")
            target.delete()
            return false
        }
        received[safeName] = target.absolutePath
        Log.d(TAG, "media saved: $safeName -> ${target.absolutePath}")
        return true
    }
}
