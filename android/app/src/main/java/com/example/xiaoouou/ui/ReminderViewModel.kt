package com.example.xiaoouou.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.xiaoouou.data.dao.ReminderItemDao
import com.example.xiaoouou.data.entity.ReminderItem
import com.example.xiaoouou.worker.ReminderWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.TimeUnit

const val CHILD_ID = 1L
const val MEDICINE_TITLE = com.example.xiaoouou.domain.ReminderCalculator.MEDICINE_REMINDER_TEXT

class ReminderViewModel(
    private val dao: ReminderItemDao,
    private val context: Context,
    private val accentColor: Int
) : ViewModel() {

    private val workIds = HashMap<Long, UUID>()
    private val reminders = MutableStateFlow<List<ReminderItem>>(emptyList())

    val allReminders: StateFlow<List<ReminderItem>> = reminders

    init {
        viewModelScope.launch {
            dao.observeAll().collect { list -> reminders.update { list } }
        }
    }

    suspend fun addReminder(
        type: String,
        title: String,
        dueDate: Long,
        context: Context,
        advanceMinutes: Int = 0
    ) {
        val finalTitle = if (type == "medicine") MEDICINE_TITLE else title
        val id = dao.insert(
            ReminderItem(
                childId = CHILD_ID,
                type = type,
                title = finalTitle,
                dueDate = dueDate,
                status = "pending",
                advanceMinutes = advanceMinutes.coerceAtLeast(0)
            )
        )
        // 通知在「到点 - 提前量」触发；提前量为 0 就是到点提醒
        val notifyAt = dueDate - advanceMinutes.coerceAtLeast(0) * 60_000L
        // 用户在「手表推送」里关掉了日程提醒，就只存不发
        val pushEnabled = try {
            com.example.xiaoouou.data.SettingsRepository(context)
                .readWatchPushConfig().reminder
        } catch (t: Throwable) {
            true
        }
        if (pushEnabled) schedule(id, finalTitle, notifyAt, context)
    }

    private fun schedule(id: Long, title: String, dueDate: Long, context: Context) {
        val delay = dueDate - System.currentTimeMillis()
        if (delay <= 0) return
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(
                ReminderWorker.inputDataOf(
                    title,
                    "小欧欧提醒：$title",
                    accentColor
                )
            )
            .build()
        workIds[id] = request.id
        WorkManager.getInstance(context).enqueue(request)
    }

    suspend fun markDone(item: ReminderItem) {
        dao.update(
            ReminderItem(
                id = item.id,
                childId = item.childId,
                type = item.type,
                title = item.title,
                dueDate = item.dueDate,
                status = "done",
                sourceNote = item.sourceNote,
                advanceMinutes = item.advanceMinutes,
                // 标记完成不改身份，同步时靠 syncId 认同一条
                syncId = item.syncId
            )
        )
        val uuid: UUID? = workIds.remove(item.id)
        if (uuid != null) {
            try {
                WorkManager.getInstance(context).cancelWorkById(uuid)
            } catch (e: Exception) {
                // 取消失败不影响状态更新
            }
        }
    }}
