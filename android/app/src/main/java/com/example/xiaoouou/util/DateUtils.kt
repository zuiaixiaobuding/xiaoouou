package com.example.xiaoouou.util

import java.util.Calendar

object DateUtils {

    /**
     * 计算月龄。
     *
     * 做法：先算「满了几个月」，再把生日往后推这么多个月得到锚点，
     * 用锚点到今天的实际天数当余数。
     * 之前按「上个月有几天」去补，遇到 31 号出生会少算十来天。
     */
    fun calculateAge(birthDate: Long): String {
        if (birthDate <= 0 || birthDate > System.currentTimeMillis()) return "未知月龄"

        val birth = Calendar.getInstance().apply {
            timeInMillis = birthDate
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        var totalMonths = (today.get(Calendar.YEAR) - birth.get(Calendar.YEAR)) * 12 +
            (today.get(Calendar.MONTH) - birth.get(Calendar.MONTH))
        if (today.get(Calendar.DAY_OF_MONTH) < birth.get(Calendar.DAY_OF_MONTH)) {
            totalMonths -= 1
        }
        if (totalMonths < 0) return "刚出生"

        // 生日 + totalMonths 个月（短月份由 Calendar 自动收敛，例如 1/31 + 1 月 = 2/28）
        val anchor = Calendar.getInstance().apply {
            timeInMillis = birthDate
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, totalMonths)
        }
        val days = ((today.timeInMillis - anchor.timeInMillis) / 86_400_000L).toInt()
            .coerceAtLeast(0)

        val years = totalMonths / 12
        val months = totalMonths % 12

        return when {
            years > 0 && months > 0 -> "${years}岁${months}个月"
            years > 0 -> "${years}岁"
            totalMonths > 0 && days > 0 -> "${totalMonths}个月零${days}天"
            totalMonths > 0 -> "${totalMonths}个月"
            days > 0 -> "${days}天"
            else -> "刚出生"
        }
    }

    fun getTimeAgo(timestamp: Long, now: Long = System.currentTimeMillis()): String {
        val diff = now - timestamp
        if (diff < 0) return "刚刚"
        val minutes = diff / 60000L
        if (minutes < 1) return "刚刚"
        if (minutes < 60) return "${minutes}分钟前"
        val hours = minutes / 60L
        val remainMinutes = minutes % 60L
        if (hours < 24) {
            return if (remainMinutes == 0L) {
                "${hours}小时前"
            } else {
                "${hours}小时${remainMinutes}分钟前"
            }
        }
        val days = hours / 24L
        val remainHours = hours % 24L
        if (days < 30) {
            return if (remainHours == 0L) {
                "${days}天前"
            } else {
                "${days}天${remainHours}小时前"
            }
        }
        val months = days / 30L
        return "${months}个月前"
    }

    fun formatDate(timestamp: Long): String {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = timestamp
        return String.format(
            "%04d-%02d-%02d",
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.DAY_OF_MONTH)
        )
    }
}
