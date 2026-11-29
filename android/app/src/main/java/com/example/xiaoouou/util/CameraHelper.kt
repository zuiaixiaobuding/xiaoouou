package com.example.xiaoouou.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 系统相机 Intent 封装：拍照 / 录像。
 *
 * 目标文件先落到应用私有的 Pictures / Movies 目录，通过 FileProvider 授权给相机，
 * 相机拍完后直接覆盖该路径，App 无需再读外存，规避存储权限适配问题。
 */
object CameraHelper {

    private const val TAG = "CameraHelper"

    /** 预创建的目标文件，供 ActivityResult 回调时校验。 */
    var pendingPhotoFile: File? = null
        private set
    var pendingVideoFile: File? = null
        private set

    /**
     * 文件名精确到毫秒。只到秒的话，连续快速拍照会生成同名文件互相覆盖，
     * 导致第二张照片覆盖第一张、素材数量与内容对不上。
     */
    private fun timestampName(prefix: String, ext: String): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        return "${prefix}_$stamp.$ext"
    }

    private fun targetDir(context: Context, type: String): File? {
        val base = context.getExternalFilesDir(type) ?: return null
        return if (base.exists() || base.mkdirs()) base else null
    }

    /**
     * 构建拍照 Intent。返回 null 表示目录不可用。
     * resolveActivity 由调用方判断，以便在无相机设备时降级。
     */
    fun buildPhotoIntent(context: Context): Pair<Intent, File>? {
        val dir = targetDir(context, Environment.DIRECTORY_PICTURES) ?: run {
            Log.e(TAG, "pictures dir unavailable")
            return null
        }
        val file = File(dir, timestampName("photo", "jpg"))
        val uri: Uri = try {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        } catch (t: Throwable) {
            Log.e(TAG, "getUriForFile failed for photo", t)
            return null
        }
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, uri)
            // ClipData 是把 URI 权限真正授予相机应用的必要条件，
            // 只加 FLAG_GRANT_* 在多数机型上会被系统拒绝（Permission Denial）。
            clipData = ClipData.newRawUri("photo", uri)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        pendingPhotoFile = file
        return intent to file
    }

    fun buildVideoIntent(context: Context): Pair<Intent, File>? {
        val dir = targetDir(context, Environment.DIRECTORY_MOVIES) ?: run {
            Log.e(TAG, "movies dir unavailable")
            return null
        }
        val file = File(dir, timestampName("video", "mp4"))
        val uri: Uri = try {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        } catch (t: Throwable) {
            Log.e(TAG, "getUriForFile failed for video", t)
            return null
        }
        val intent = Intent(MediaStore.ACTION_VIDEO_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, uri)
            putExtra(MediaStore.EXTRA_VIDEO_QUALITY, 1)
            clipData = ClipData.newRawUri("video", uri)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        pendingVideoFile = file
        return intent to file
    }

    /**
     * 拍照结果校验：部分相机应用在没有拿到 URI 权限时会退回写到自己的默认位置，
     * 导致预创建文件为空，这里做存在性与非空判断。
     */
    fun resolvePhotoResult(): File? {
        val file = pendingPhotoFile
        pendingPhotoFile = null
        return if (file != null && file.exists() && file.length() > 0) file else null
    }

    fun resolveVideoResult(): File? {
        val file = pendingVideoFile
        pendingVideoFile = null
        return if (file != null && file.exists() && file.length() > 0) file else null
    }

    fun clearPending() {
        clearPendingPhoto()
        clearPendingVideo()
    }

    /** 只清理拍照的悬空文件，避免录像流程的 pending 被误清。 */
    fun clearPendingPhoto() {
        pendingPhotoFile?.let { if (it.exists() && it.length() == 0L) it.delete() }
        pendingPhotoFile = null
    }

    fun clearPendingVideo() {
        pendingVideoFile?.let { if (it.exists() && it.length() == 0L) it.delete() }
        pendingVideoFile = null
    }

    /**
     * 粗判是否存在相机应用。
     *
     * 注意：Android 11+ 包可见性下本方法可能误判为 false，
     * 因此调用方不应据此直接放弃启动，仅用于给出更友好的提示。
     */
    fun hasCameraHandler(context: Context, intent: Intent): Boolean {
        return try {
            context.packageManager.resolveActivity(intent, 0) != null
        } catch (t: Throwable) {
            Log.w(TAG, "resolveActivity failed", t)
            false
        }
    }
}
