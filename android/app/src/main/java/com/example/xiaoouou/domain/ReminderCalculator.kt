package com.example.xiaoouou.domain

/**
 * 纯函数提醒计算器：不依赖 Android SDK。
 */
object ReminderCalculator {
    const val FEEDING_INTERVAL_MS: Long = 3L * 60L * 60L * 1000L

    const val MEDICINE_REMINDER_TEXT: String = "请按医嘱执行"

    fun nextReminder(lastFeedingTimestamp: Long): Long {
        return lastFeedingTimestamp + FEEDING_INTERVAL_MS
    }
}
