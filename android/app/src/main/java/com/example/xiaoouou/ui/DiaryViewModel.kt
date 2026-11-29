package com.example.xiaoouou.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xiaoouou.data.SettingsRepository
import com.example.xiaoouou.data.dao.DiaryEntryDao
import com.example.xiaoouou.data.entity.DiaryEntry
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

private const val TAG = "DiaryViewModel"

class DiaryViewModel(
    private val diaryEntryDao: DiaryEntryDao,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val allEntries: StateFlow<List<DiaryEntry>> = settingsRepository.currentChildIdFlow
        .flatMapLatest { childId -> diaryEntryDao.observeByChild(childId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 收集媒体到应用私有目录，返回路径列表（可能为空）。 */
    private suspend fun collectMediaPaths(mediaUris: List<Uri>, context: Context): List<String> {
        val dir = try {
            context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
        } catch (t: Throwable) {
            Log.e(TAG, "getExternalFilesDir failed", t)
            null
        }

        val copiedPaths = ArrayList<String>()
        var failedCount = 0

        if (dir == null) {
            Log.e(TAG, "external files dir is null")
            Toast.makeText(context, "存储目录不可用，日记只保存文字", Toast.LENGTH_LONG).show()
            return copiedPaths
        }

        try {
            withContext(Dispatchers.IO) {
                for (uri in mediaUris) {
                    if (uri == null) {
                        failedCount++
                        continue
                    }
                    // 相机直出的 file:// 已经在应用私有目录，直接复用，避免重复拷贝。
                    val existing = fileSchemeToLocal(uri)
                    if (existing != null && existing.exists() && existing.length() > 0) {
                        copiedPaths.add(existing.absolutePath)
                        continue
                    }
                    val target = copyToAppDir(context, uri, dir)
                    if (target != null) copiedPaths.add(target.absolutePath) else failedCount++
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "media copy stage failed, text-only diary will still be saved", e)
        }
        if (failedCount > 0) {
            Toast.makeText(
                context,
                "有 $failedCount 个媒体文件无法读取，已跳过",
                Toast.LENGTH_LONG
            ).show()
        }
        return copiedPaths
    }

    private suspend fun resolveChildId(): Long {
        return try {
            settingsRepository.currentChildIdFlow.first()
        } catch (t: Throwable) {
            Log.e(TAG, "resolve childId failed", t)
            0L
        }
    }

    fun saveDiary(text: String, mediaUris: List<Uri>, context: Context) {
        viewModelScope.launch {
            val childId = resolveChildId()
            val copiedPaths = collectMediaPaths(mediaUris, context)
            try {
                diaryEntryDao.insert(
                    DiaryEntry(
                        childId = childId,
                        timestamp = System.currentTimeMillis(),
                        textContent = text,
                        mediaPaths = if (copiedPaths.isEmpty()) null else copiedPaths.joinToString("|"),
                        isMilestone = false
                    )
                )
            } catch (t: Throwable) {
                Log.e(TAG, "insert diary failed", t)
                Toast.makeText(context, "日记保存失败：${t.message ?: t.javaClass.simpleName}", Toast.LENGTH_LONG).show()
            }
        }
    }

    /** 编辑已有日记：保留原 id 与时间，只更新正文与媒体。 */
    fun updateDiary(entry: DiaryEntry, text: String, mediaUris: List<Uri>, context: Context) {
        viewModelScope.launch {
            val copiedPaths = collectMediaPaths(mediaUris, context)
            try {
                diaryEntryDao.insert(
                    DiaryEntry(
                        id = entry.id,
                        childId = entry.childId,
                        timestamp = entry.timestamp,
                        textContent = text,
                        mediaPaths = if (copiedPaths.isEmpty()) null else copiedPaths.joinToString("|"),
                        isMilestone = entry.isMilestone,
                        // 编辑不改身份：syncId 变了，另一台手机就会多出一条重复日记
                        syncId = entry.syncId
                    )
                )
                Toast.makeText(context, "日记已更新", Toast.LENGTH_SHORT).show()
            } catch (t: Throwable) {
                Log.e(TAG, "update diary failed", t)
                Toast.makeText(context, "更新失败：${t.message ?: t.javaClass.simpleName}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun deleteDiary(entry: DiaryEntry, context: Context) {
        viewModelScope.launch {
            try {
                diaryEntryDao.delete(entry)
                Toast.makeText(context, "日记已删除", Toast.LENGTH_SHORT).show()
            } catch (t: Throwable) {
                Log.e(TAG, "delete diary failed", t)
                Toast.makeText(context, "删除失败：${t.message ?: t.javaClass.simpleName}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun fileSchemeToLocal(uri: Uri): java.io.File? {
        return try {
            if (uri.scheme == "file") java.io.File(uri.path ?: return null) else null
        } catch (t: Throwable) {
            Log.w(TAG, "fileSchemeToLocal failed", t)
            null
        }
    }

    private fun copyToAppDir(context: Context, uri: Uri, dir: java.io.File): java.io.File? {
        val resolver = context.contentResolver
        val name = try {
            uri.lastPathSegment ?: "media"
        } catch (t: Throwable) {
            Log.w(TAG, "uri.lastPathSegment failed", t)
            "media"
        }
        val dot = name.lastIndexOf('.')
        val suffix = if (dot > 0) name.substring(dot) else ""
        val target = java.io.File(dir, UUID.randomUUID().toString() + suffix)

        var input: InputStream? = null
        var output: OutputStream? = null
        try {
            input = resolver.openInputStream(uri)
            if (input == null) {
                Log.w(TAG, "openInputStream returned null for $uri")
                return null
            }
            output = target.outputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                output.write(buffer, 0, read)
            }
            output.flush()
            return target
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException reading $uri", e)
            return null
        } catch (e: FileNotFoundException) {
            Log.e(TAG, "FileNotFoundException reading $uri", e)
            return null
        } catch (e: IOException) {
            Log.e(TAG, "IOException copying $uri", e)
            return null
        } catch (t: Throwable) {
            Log.e(TAG, "unexpected error copying $uri", t)
            return null
        } finally {
            try { input?.close() } catch (_: Exception) {}
            try { output?.close() } catch (_: Exception) {}
        }
    }

    /**
     * 分享前给图片右下角加一行水印「小欧欧 · 宝宝喂养记录」。
     * 视频无法加水印，原样返回；任何一步失败都退回原图，不阻塞分享。
     */
    private fun watermarkIfImage(context: Context, file: java.io.File): java.io.File {
        if (isVideoFile(file)) return file
        return try {
            val bounds = android.graphics.BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            android.graphics.BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return file

            // 长边压到 1600 以内，避免分享大图时 OOM
            var sample = 1
            while (Math.max(bounds.outWidth / sample, bounds.outHeight / sample) > 1600) {
                sample *= 2
            }
            val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
            val src = android.graphics.BitmapFactory.decodeFile(file.absolutePath, opts) ?: return file
            val bmp = src.copy(android.graphics.Bitmap.Config.ARGB_8888, true) ?: return file
            val canvas = android.graphics.Canvas(bmp)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = (bmp.width * 0.032f).coerceAtLeast(18f)
                isFakeBoldText = false
                setShadowLayer(textSize * 0.18f, 0f, 1f, android.graphics.Color.argb(140, 0, 0, 0))
            }
            val text = "小欧欧 · 宝宝喂养记录"
            val pad = bmp.width * 0.03f
            canvas.drawText(
                text,
                bmp.width - pad - paint.measureText(text),
                bmp.height - pad,
                paint
            )
            val outDir = java.io.File(context.cacheDir, "share").apply { mkdirs() }
            val out = java.io.File(outDir, "wm_${System.currentTimeMillis()}_${file.name}")
            java.io.FileOutputStream(out).use { fos ->
                bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, fos)
            }
            if (bmp !== src) bmp.recycle()
            src.recycle()
            if (out.exists() && out.length() > 0) out else file
        } catch (t: Throwable) {
            Log.e(TAG, "watermark failed", t)
            file
        }
    }

    fun shareDiary(context: Context, entry: DiaryEntry) {
        try {
            val files = entry.mediaPaths
                ?.split("|")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.map { java.io.File(it) }
                ?.filter { it.exists() && it.length() > 0 }
                ?.map { watermarkIfImage(context, it) }
                .orEmpty()

            val uris = files.map { file ->
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }
            val text = buildShareText(entry)

            val intent = when {
                // 单条媒体：ACTION_SEND，MIME 必须与真实类型一致，否则微信/小红书会忽略附件
                uris.size == 1 -> Intent(Intent.ACTION_SEND).apply {
                    type = mimeTypeOf(files.first())
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                    if (text.isNotEmpty()) putExtra(Intent.EXTRA_TEXT, text)
                }
                // 多条媒体：ACTION_SEND_MULTIPLE
                uris.size > 1 -> Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = if (files.all { isVideoFile(it) }) "video/*" else "*/*"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                    if (text.isNotEmpty()) putExtra(Intent.EXTRA_TEXT, text)
                }
                // 纯文字
                else -> Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }
            }

            intent.putExtra(Intent.EXTRA_TITLE, "小欧欧育儿日记")
            // ClipData 是 Android 5.0+ 向目标应用传递 URI 读权限的必需条件，
            // 缺少它会导致微信/小红书拿到 URI 却无权限读取。
            val clipUris = if (uris.isNotEmpty()) uris else null
            if (clipUris != null) {
                intent.clipData = ClipData.newRawUri(
                    "media",
                    clipUris.first()
                ).apply {
                    clipUris.drop(1).forEach { addItem(ClipData.Item(it)) }
                }
            }
            intent.addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )

            val chooser = Intent.createChooser(intent, "分享到").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }
            context.startActivity(chooser)
        } catch (t: Throwable) {
            Log.e(TAG, "shareDiary failed", t)
            Toast.makeText(
                context,
                "分享失败：${t.message ?: t.javaClass.simpleName}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    /**
     * 分享文案带上应用标识，便于接收方（微信/小红书等）识别内容来源。
     * 仅拼接日记正文与来源署名，不改变用户原文。
     */
    private fun buildShareText(entry: DiaryEntry): String {
        val body = entry.textContent?.trim().orEmpty()
        val date = java.text.SimpleDateFormat("yyyy年MM月dd日", java.util.Locale.CHINA)
            .format(java.util.Date(entry.timestamp))
        val builder = StringBuilder()
        if (body.isNotEmpty()) builder.append(body).append("\n\n")
        builder.append("—— 记录于 ").append(date)
        builder.append("\n来自「小欧欧」宝宝成长记录")
        return builder.toString()
    }

    private fun isVideoFile(file: java.io.File): Boolean {        val ext = file.name.substringAfterLast('.', "").lowercase()
        return ext in setOf("mp4", "mov", "3gp", "mkv", "webm", "avi", "m4v")
    }

    private fun mimeTypeOf(file: java.io.File): String {
        return if (isVideoFile(file)) "video/*" else "image/*"
    }
}
