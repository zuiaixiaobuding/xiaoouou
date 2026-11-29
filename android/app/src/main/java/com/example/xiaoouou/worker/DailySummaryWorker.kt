package com.example.xiaoouou.worker

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.example.xiaoouou.data.BabyDatabase
import com.example.xiaoouou.data.SettingsRepository
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * 每日概况：把今天的奶量、睡眠、便便汇总成一条通知。
 *
 * 通知会同步到配对的智能手表，抬手就能看今天的量，
 * 不用解锁手机、也不用装专门的手表应用。
 */
class DailySummaryWorker(
    context: Context,
    params: WorkerParameters
) : Worker(context, params) {

    override fun doWork(): Result {
        // Worker 里没有协程作用域，用 runBlocking 跑这一小段数据库读取
        return kotlinx.coroutines.runBlocking { buildAndNotify() }
    }

    private suspend fun buildAndNotify(): Result {
        val context = applicationContext
        return try {
            val settings = SettingsRepository(context)
            val prefs = settings.readWatchPushConfig()
            if (!prefs.daily) return Result.success()

            val db = BabyDatabase.getInstance(context)
            val childId = settings.currentChildIdFlow.first()
            val child = db.childDao().observeById(childId).first()

            val dayStart = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val now = System.currentTimeMillis()

            val feedings = db.feedingDao().observeByChild(childId).first()
                .filter { it.timestamp in dayStart..now }
            val sleeps = db.sleepDao().observeByChild(childId).first()
                .filter { it.timestamp in dayStart..now }
            val diapers = db.diaperRecordDao().observeByChild(childId).first()
                .filter { it.timestamp in dayStart..now }

            val ml = feedings
                .filter { it.type != "left" && it.type != "right" && it.type != "breast" }
                .sumOf { it.amountMl ?: 0 }
            val breastMin = feedings
                .filter { it.type == "left" || it.type == "right" || it.type == "breast" }
                .sumOf { ((it.leftDurationSec ?: 0) + (it.rightDurationSec ?: 0)) / 60 }
            val sleepMin = sleeps.sumOf { it.durationMinutes }

            val name = child?.nickname?.takeIf { it.isNotBlank() } ?: "宝宝"
            val body = buildString {
                append("奶量 ${ml}ml")
                if (breastMin > 0) append(" · 亲喂 ${breastMin} 分")
                append(" · 睡眠 ${sleepMin / 60}小时${sleepMin % 60}分")
                append(" · 尿布 ${diapers.size} 次")
            }
            showNotification(
                context = context,
                title = "$name 今天的记录",
                content = body,
                silent = true,
                route = ROUTE_RECORD
            )
            Result.success()
        } catch (t: Throwable) {
            Result.success()
        }
    }

    companion object {
        private const val WORK_NAME = "daily_summary"

        /** 按设定的时间点安排每 24 小时一次；关掉就取消。 */
        fun sync(context: Context, enabled: Boolean, hour: Int) {
            val manager = WorkManager.getInstance(context)
            if (!enabled) {
                manager.cancelUniqueWork(WORK_NAME)
                return
            }
            val now = Calendar.getInstance()
            val target = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= now.timeInMillis) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            val delay = target.timeInMillis - now.timeInMillis
            val request = PeriodicWorkRequestBuilder<DailySummaryWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .build()
            manager.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
