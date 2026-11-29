package com.example.xiaoouou.util

import android.content.Context
import android.content.Intent
import android.provider.MediaStore

/**
 * 相册选择器封装。
 *
 * 之前的实现用 `ActivityResultContracts.PickVisualMedia`，在部分设备（尤其没有
 * Google 服务的国产 ROM）上 Photo Picker 不可用，会静默回退成
 * `ACTION_OPEN_DOCUMENT` —— 也就是打开「文件管理」，用户看到的不是相册。
 *
 * 这里改为优先使用系统相册：
 * 1. ACTION_PICK + MediaStore 图片库 → 直接打开系统图库；
 * 2. 没有图库应用时退回 ACTION_GET_CONTENT（type 为 image）；
 * 3. 两者都不可用时由调用方兜底提示。
 */
object GalleryHelper {

    /** 选择单张图片的 Intent。 */
    fun pickSingleImage(context: Context): Intent {
        val pick = Intent(
            Intent.ACTION_PICK,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        )
        if (canResolve(context, pick)) return pick

        return Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }
    }

    /** 选择多张图片（或图片+视频）的 Intent。 */
    fun pickMultipleMedia(context: Context, includeVideo: Boolean): Intent {
        val type = if (includeVideo) "*/*" else "image/*"
        val multiple = Intent(Intent.ACTION_GET_CONTENT).apply {
            this.type = type
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            if (includeVideo) {
                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
            }
        }
        if (canResolve(context, multiple)) return multiple

        // 退而求其次：单张相册选择
        return pickSingleImage(context)
    }

    private fun canResolve(context: Context, intent: Intent): Boolean = try {
        intent.resolveActivity(context.packageManager) != null
    } catch (t: Throwable) {
        false
    }
}
