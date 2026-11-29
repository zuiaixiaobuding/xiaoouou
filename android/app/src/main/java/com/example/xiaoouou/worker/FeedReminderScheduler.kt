package com.example.xiaoouou.worker

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.xiaoouou.data.SettingsRepository
import java.util.concurrent.TimeUnit

/**
 * 喂奶时间提醒。
 *
 * 记录一次喂奶后，按「上次喂奶时间 + 设定间隔」安排一个一次性提醒；
 * 每次新喂奶都会取消旧的、重新排一条，所以永远只有一条待触发提醒。
 *
 * 用 WorkManager 而不是 AlarmManager：不需要精确到秒，也不申请精确闹钟权限。
 */
object FeedReminderScheduler {

    private const val WORK_NAME = "feed_reminder_next"

    /** 超过这个时长还没喂，就不再补弹提醒（避免同步旧数据后突然弹一堆）。 */
    private const val STALE_MS = 3L * 60 * 60 * 1000

    /**
     * 按上次喂奶时间重排提醒。
     *
     * @param lastFeedingAt 上次喂奶的时间戳；null 表示没有记录，直接取消提醒。
     */
    suspend fun refresh(
        context: Context,
        repository: SettingsRepository,
        lastFeedingAt: Long?
    ) {
        val (enabled, minutes) = repository.readFeedReminderConfig()
        val push = repository.readWatchPushConfig()
        val manager = WorkManager.getInstance(context)

        // 用户在「手表推送」里关掉了喂奶提醒，就不再排这条通知
        if (!enabled || lastFeedingAt == null || !push.feed) {
            manager.cancelUniqueWork(WORK_NAME)
            return
        }

        val dueAt = lastFeedingAt + minutes * 60_000L
        val delay = dueAt - System.currentTimeMillis()

        // 整点时只说「3 小时」，避免出现「3小时0分」这种啰嗦文案
        val span = if (minutes % 60 == 0) "${minutes / 60} 小时"
        else "${minutes / 60} 小时 ${minutes % 60} 分"

        // 这一次喂奶已经提醒过了就不再提醒（否则每次打开 App 都会再弹一遍）
        if (repository.feedAlreadyReminded(lastFeedingAt)) {
            manager.cancelUniqueWork(WORK_NAME)
            return
        }

        if (delay <= 0) {
            // 过期太久的不要补弹：同步/换手机之后经常带进来一条很旧的「上次喂奶」，
            // 这时候再弹「该喂奶了」没有意义，只会打扰。
            if (-delay > STALE_MS) {
                manager.cancelUniqueWork(WORK_NAME)
                repository.markFeedReminded(lastFeedingAt)
                return
            }
            // 已经超过间隔还没再喂：立刻提醒一次，并记下「这次已经提醒过」
            val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInputData(
                    ReminderWorker.inputDataOf(
                        "该喂奶了",
                        "距离上次喂奶已超过 $span，看看宝宝饿了吗？",
                        DEFAULT_COLOR,
                        quietAllowed = true,
                        route = ROUTE_RECORD
                    )
                )
                .build()
            manager.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
            repository.markFeedReminded(lastFeedingAt)
            return
        }

        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(
                ReminderWorker.inputDataOf(
                    "该喂奶了",
                    "距离上次喂奶已 $span，该喂宝宝了。",
                    DEFAULT_COLOR,
                    quietAllowed = true,
                    route = ROUTE_RECORD
                )
            )
            .build()
        manager.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        // 定时任务只会响一次，这里先登记，避免到点后再被重复安排
        repository.markFeedReminded(lastFeedingAt)
    }

    /** 关掉开关时调用，确保不会残留一条已经排好的提醒。 */
    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }
}
