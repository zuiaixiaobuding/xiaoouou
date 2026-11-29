package com.example.xiaoouou.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

const val CHANNEL_ID = "xiaoouou_reminder"
const val CHANNEL_NAME = "小欧欧提醒"

/** 夜间用的静音通道：不出声、不震动，只在通知栏留一条。 */
const val CHANNEL_ID_QUIET = "xiaoouou_reminder_quiet"
const val CHANNEL_NAME_QUIET = "小欧欧提醒（夜间静音）"

/** 计时通知通道：常驻、静音，像系统计时器一样在通知栏走表。 */
const val CHANNEL_ID_TIMER = "xiaoouou_timer"
const val CHANNEL_NAME_TIMER = "小欧欧计时"

/** 计时通知固定 id，更新/取消都用它。 */
const val TIMER_NOTIFICATION_ID = 9001

const val DEFAULT_COLOR = 0xFF6750A4.toInt()

/** 点击通知后带过去的动作，目前支持跳到记录页。 */
const val EXTRA_ROUTE = "route"
const val ROUTE_RECORD = "record"

/** 从通知「结束」按钮拉起 App 时，带上是哪条记录，用来问奶量。 */
const val EXTRA_ASK_AMOUNT = "ask_amount_feeding_id"

/** 同上，附带这条记录原本的喂养类型，决定弹窗默认选中哪一项。 */
const val EXTRA_ASK_TYPE = "ask_amount_feeding_type"

fun createChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val manager = context.getSystemService(NotificationManager::class.java)

        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_DEFAULT
        )
        channel.description = "疫苗、体检、洗澡、喂药提醒"
        manager.createNotificationChannel(channel)

        val quiet = NotificationChannel(
            CHANNEL_ID_QUIET,
            CHANNEL_NAME_QUIET,
            NotificationManager.IMPORTANCE_LOW
        )
        quiet.description = "夜间时段使用，不出声，避免吵醒宝宝"
        quiet.setSound(null, null)
        quiet.enableVibration(false)
        manager.createNotificationChannel(quiet)

        val timer = NotificationChannel(
            CHANNEL_ID_TIMER,
            CHANNEL_NAME_TIMER,
            NotificationManager.IMPORTANCE_LOW
        )
        timer.description = "正在计时时显示在通知栏，不打扰"
        timer.setSound(null, null)
        timer.enableVibration(false)
        // 锁屏上也展示内容，像系统计时器那样一眼能看到还剩多久
        timer.lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        manager.createNotificationChannel(timer)
    }
}

/**
 * 计时进行中的常驻通知。
 *
 * 用 setUsesChronometer + setWhen，让系统自己每秒走表，
 * 不需要我们定时刷新（参考系统「计时器」的做法）。
 */
fun showTimerNotification(
    context: Context,
    title: String,
    startAt: Long,
    content: String = "点开可以继续操作",
    paused: Boolean = false,
    feedingId: Long? = null,
    allowPause: Boolean = true,
    /** 非 null 时显示「切到左侧/右侧」按钮（亲喂用）。 */
    switchLabel: String? = null
) {
    createChannel(context)
    val intent = Intent(context, Class.forName("com.example.xiaoouou.MainActivity")).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(EXTRA_ROUTE, ROUTE_RECORD)
    }
    val pending = PendingIntent.getActivity(
        context,
        424242,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val builder = NotificationCompat.Builder(context, CHANNEL_ID_TIMER)
        .setSmallIcon(android.R.drawable.stat_sys_warning)
        .setContentTitle(if (paused) "$title（已暂停）" else title)
        .setContentText(content)
        .setWhen(startAt)
        .setShowWhen(true)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        // 锁屏可见：和系统计时器一样，不解锁也能看到计时和按钮
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setContentIntent(pending)

    // 暂停中就用固定的已计时长展示，避免继续走表
    if (!paused) {
        builder.setUsesChronometer(true)
    } else {
        builder.setUsesChronometer(false)
    }

    if (allowPause) {
        val pauseIntent = Intent(context, ReminderActionReceiver::class.java).apply {
            action = ReminderActionReceiver.ACTION_TOGGLE_PAUSE
            feedingId?.let { putExtra(ReminderActionReceiver.EXTRA_FEEDING_ID, it) }
        }
        builder.addAction(
            android.R.drawable.ic_media_pause,
            if (paused) "继续" else "暂停",
            PendingIntent.getBroadcast(
                context,
                5150,
                pauseIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
    }

    // 亲喂：通知栏直接切左右侧
    if (switchLabel != null) {
        val switchIntent = Intent(context, ReminderActionReceiver::class.java).apply {
            action = ReminderActionReceiver.ACTION_SWITCH_SIDE
            feedingId?.let { putExtra(ReminderActionReceiver.EXTRA_FEEDING_ID, it) }
        }
        builder.addAction(
            android.R.drawable.ic_menu_rotate,
            switchLabel,
            PendingIntent.getBroadcast(
                context,
                5152,
                switchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
    }

    val stopIntent = Intent(context, ReminderActionReceiver::class.java).apply {
        action = ReminderActionReceiver.ACTION_STOP_TIMER
        feedingId?.let { putExtra(ReminderActionReceiver.EXTRA_FEEDING_ID, it) }
    }
    builder.addAction(
        android.R.drawable.ic_menu_close_clear_cancel,
        "结束",
        PendingIntent.getBroadcast(
            context,
            5151,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    )

    NotificationManagerCompat.from(context)
        .notify(TIMER_NOTIFICATION_ID, builder.build())
}

/** 计时结束或重置时收起这条通知。 */
fun cancelTimerNotification(context: Context) {
    runCatching {
        NotificationManagerCompat.from(context).cancel(TIMER_NOTIFICATION_ID)
    }
}

/**
 * 发一条通知。
 *
 * @param silent true 表示走夜间静音通道（不响铃）。
 * @param route 点击通知后要打开的目标页面，null 表示只打开 App。
 */
fun showNotification(
    context: Context,
    title: String,
    content: String,
    accentColor: Int = DEFAULT_COLOR,
    silent: Boolean = false,
    route: String? = null,
    /** 非 null 时在通知上加「稍后 N 分钟」按钮（手表上也能直接点）。 */
    snoozeMinutes: Int? = null
) {
    createChannel(context)
    val channel = if (silent) CHANNEL_ID_QUIET else CHANNEL_ID

    val intent = Intent(context, Class.forName("com.example.xiaoouou.MainActivity")).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        if (route != null) putExtra(EXTRA_ROUTE, route)
    }
    val pending = PendingIntent.getActivity(
        context,
        (route ?: "app").hashCode(),
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val builder = NotificationCompat.Builder(context, channel)
        .setChannelId(channel)
        .setContentTitle(title)
        .setContentText(content)
        .setSmallIcon(android.R.drawable.stat_sys_warning)
        .setColor(accentColor)
        .setPriority(
            if (silent) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_DEFAULT
        )
        .setSilent(silent)
        .setContentIntent(pending)
        .setAutoCancel(true)

    if (snoozeMinutes != null) {
        val snoozeIntent = Intent(context, ReminderActionReceiver::class.java).apply {
            action = ReminderActionReceiver.ACTION_SNOOZE
            putExtra(ReminderActionReceiver.EXTRA_TITLE, title)
            putExtra(ReminderActionReceiver.EXTRA_CONTENT, content)
            putExtra(ReminderActionReceiver.EXTRA_MINUTES, snoozeMinutes)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            (title.hashCode()) xor snoozeMinutes,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.addAction(
            android.R.drawable.ic_popup_reminder,
            "稍后 $snoozeMinutes 分钟",
            snoozePending
        )
    }

    val manager = context.getSystemService(NotificationManager::class.java)
    manager.notify(System.currentTimeMillis().toInt(), builder.build())
}

/** 现在是不是夜间免打扰时段（22:00 - 7:00）。 */
fun isQuietHour(now: java.util.Calendar = java.util.Calendar.getInstance()): Boolean {
    val hour = now.get(java.util.Calendar.HOUR_OF_DAY)
    return hour >= 22 || hour < 7
}
