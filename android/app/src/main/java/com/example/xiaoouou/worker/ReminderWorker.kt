package com.example.xiaoouou.worker

import android.content.Context
import androidx.work.Data
import androidx.work.Worker
import androidx.work.WorkerParameters

class ReminderWorker(
    context: Context,
    parameters: WorkerParameters
) : Worker(context, parameters) {

    override fun doWork(): Result {
        val title = inputData.getString(KEY_TITLE) ?: "提醒"
        val content = inputData.getString(KEY_CONTENT) ?: ""
        val color = inputData.getInt(KEY_COLOR, DEFAULT_COLOR)
        val quietAllowed = inputData.getBoolean(KEY_QUIET_ALLOWED, true)
        val route = inputData.getString(KEY_ROUTE)

        // 到点时才判断是不是夜里：夜里只静音提示，不响铃吵醒宝宝
        val silent = quietAllowed && isQuietHour()
        showNotification(
            applicationContext, title, content, color, silent, route,
            // 提醒类都给一个「稍后 30 分钟」，手表上可以直接点
            snoozeMinutes = 30
        )
        return Result.success()
    }

    companion object {
        const val KEY_TITLE = "title"
        const val KEY_CONTENT = "content"
        const val KEY_COLOR = "color"
        const val KEY_QUIET_ALLOWED = "quietAllowed"
        const val KEY_ROUTE = "route"

        fun inputDataOf(
            title: String,
            content: String,
            color: Int,
            quietAllowed: Boolean = true,
            route: String? = null
        ): Data {
            return Data.Builder()
                .putString(KEY_TITLE, title)
                .putString(KEY_CONTENT, content)
                .putInt(KEY_COLOR, color)
                .putBoolean(KEY_QUIET_ALLOWED, quietAllowed)
                .apply { if (route != null) putString(KEY_ROUTE, route) }
                .build()
        }
    }
}
