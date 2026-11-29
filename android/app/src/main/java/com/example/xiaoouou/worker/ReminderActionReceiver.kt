package com.example.xiaoouou.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.xiaoouou.data.BabyDatabase
import com.example.xiaoouou.data.entity.Feeding
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * 通知上的按钮（手表也能直接点）。
 *
 * - 「稍后提醒」：把同一条提醒延后 N 分钟；
 * - 「暂停 / 继续」：停住计时，通知栏里的计时条也会停；
 * - 「结束」：保存时长，并把 App 拉起来问「这次吃了多少奶」。
 */
class ReminderActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        when (intent.action) {
            ACTION_SNOOZE -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "该喂奶了"
                val content = intent.getStringExtra(EXTRA_CONTENT) ?: ""
                val minutes = intent.getIntExtra(EXTRA_MINUTES, 30)
                scheduleSnooze(appContext, title, content, minutes)
            }
            ACTION_TOGGLE_PAUSE -> {
                val id = intent.getLongExtra(EXTRA_FEEDING_ID, -1L)
                kotlinx.coroutines.runBlocking { togglePause(appContext, id) }
            }
            ACTION_STOP_TIMER -> {
                val id = intent.getLongExtra(EXTRA_FEEDING_ID, -1L)
                kotlinx.coroutines.runBlocking { stopAndAskAmount(appContext, id) }
            }
            ACTION_SWITCH_SIDE -> {
                val id = intent.getLongExtra(EXTRA_FEEDING_ID, -1L)
                kotlinx.coroutines.runBlocking { switchSide(appContext, id) }
            }
        }
    }

    /** 亲喂：在通知栏直接切左/右侧。 */
    private suspend fun switchSide(context: Context, feedingId: Long) {
        val db = BabyDatabase.getInstance(context)
        val now = System.currentTimeMillis()
        val feeding = findOngoing(db, feedingId) ?: return
        if (feeding.type != "left" && feeding.type != "right") return

        val leftBase = feeding.leftDurationSec ?: 0
        val rightBase = feeding.rightDurationSec ?: 0
        // 暂停状态下只换边，不加时长
        val live = if (feeding.pausedAt > 0L) 0 else {
            val segStart = if (feeding.lastSwitchAt > 0L) feeding.lastSwitchAt else feeding.startTime
            ((now - segStart) / 1000L).toInt().coerceAtLeast(0)
        }
        val newLeft = if (feeding.type == "left") leftBase + live else leftBase
        val newRight = if (feeding.type == "right") rightBase + live else rightBase
        val next = if (feeding.type == "left") "right" else "left"

        db.feedingDao().insert(
            Feeding(
                id = feeding.id,
                childId = feeding.childId,
                timestamp = feeding.timestamp,
                type = next,
                amountMl = feeding.amountMl,
                leftDurationSec = newLeft,
                rightDurationSec = newRight,
                startTime = feeding.startTime,
                endTime = 0L,
                lastSwitchAt = now,
                pausedAt = 0L,
                elapsedSec = newLeft + newRight,
                milkType = feeding.milkType
            )
        )
    }

    private suspend fun togglePause(context: Context, feedingId: Long) {
        val db = BabyDatabase.getInstance(context)
        val now = System.currentTimeMillis()
        val feeding = findOngoing(db, feedingId) ?: return
        val updated = if (feeding.pausedAt > 0L) {
            feeding.copyFields(pausedAt = 0L, lastSwitchAt = now)
        } else {
            feeding.copyFields(elapsedSec = feeding.liveElapsedSec(now), pausedAt = now)
        }
        db.feedingDao().insert(updated)
        // 先收起旧通知，MainActivity 观察数据后会按新状态重画
        cancelTimerNotification(context)
    }

    private suspend fun stopAndAskAmount(context: Context, feedingId: Long) {
        val db = BabyDatabase.getInstance(context)
        val now = System.currentTimeMillis()
        val feeding = findOngoing(db, feedingId) ?: return
        val left = feeding.secondsFor("left", now)
        val right = feeding.secondsFor("right", now)
        val total = if (feeding.type == "bottle") feeding.liveElapsedSec(now) else left + right
        val endTime = if (feeding.type == "bottle" && total > 0) {
            feeding.startTime + total * 1000L
        } else {
            now
        }
        db.feedingDao().insert(
            feeding.copyFields(
                lastSwitchAt = 0L,
                pausedAt = 0L,
                elapsedSec = total,
                endTime = endTime
            )
        )
        cancelTimerNotification(context)

        // 拉起 App，让它弹「吃了多少奶」
        val launch = Intent(context, Class.forName("com.example.xiaoouou.MainActivity")).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_ROUTE, ROUTE_RECORD)
            putExtra(EXTRA_ASK_AMOUNT, feeding.id)
            putExtra(EXTRA_ASK_TYPE, feeding.type)
        }
        context.startActivity(launch)
    }

    private suspend fun findOngoing(db: BabyDatabase, feedingId: Long): Feeding? {
        val children = db.childDao().observeAll().first()
        for (c in children) {
            val hit = db.feedingDao().observeByChild(c.id).first()
                .firstOrNull { it.id == feedingId && it.isOngoing() }
            if (hit != null) return hit
        }
        return null
    }

    private fun scheduleSnooze(context: Context, title: String, content: String, minutes: Int) {
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(minutes.toLong(), TimeUnit.MINUTES)
            .setInputData(
                ReminderWorker.inputDataOf(
                    title,
                    content,
                    DEFAULT_COLOR,
                    quietAllowed = true,
                    route = ROUTE_RECORD
                )
            )
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(WORK_NAME_SNOOZE, ExistingWorkPolicy.REPLACE, request)
    }

    companion object {
        const val ACTION_SNOOZE = "com.example.xiaoouou.action.SNOOZE"
        const val ACTION_TOGGLE_PAUSE = "com.example.xiaoouou.action.TOGGLE_PAUSE"
        const val ACTION_STOP_TIMER = "com.example.xiaoouou.action.STOP_TIMER"
        const val ACTION_SWITCH_SIDE = "com.example.xiaoouou.action.SWITCH_SIDE"

        const val EXTRA_TITLE = "snooze_title"
        const val EXTRA_CONTENT = "snooze_content"
        const val EXTRA_MINUTES = "snooze_minutes"
        const val EXTRA_FEEDING_ID = "feeding_id"

        private const val WORK_NAME_SNOOZE = "feed_reminder_snooze"
    }
}
