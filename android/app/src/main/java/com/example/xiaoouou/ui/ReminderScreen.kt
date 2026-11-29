package com.example.xiaoouou.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Shower
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.xiaoouou.data.entity.ReminderItem
import com.example.xiaoouou.ui.theme.CardSurface
import com.example.xiaoouou.ui.theme.PeachPink
import com.example.xiaoouou.ui.theme.PeachPinkDeep
import com.example.xiaoouou.ui.theme.PeachPinkLight
import com.example.xiaoouou.ui.util.formatTime
import com.example.xiaoouou.util.DateTimePickerHelper
import com.example.xiaoouou.util.DateUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

private data class ReminderType(
    val key: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    /** 该类型是「按小时倒计时」还是「按天倒计时」 */
    val byHours: Boolean
)

private val TYPES = listOf(
    ReminderType("vaccine", "疫苗", Icons.Default.LocalHospital, byHours = false),
    ReminderType("checkup", "体检", Icons.Default.ChildCare, byHours = false),
    ReminderType("bath", "洗澡", Icons.Default.Shower, byHours = false),
    ReminderType("medicine", "喂药", Icons.Default.Medication, byHours = true)
)

/** 喂药按小时倒计时 */
private val HOUR_PRESETS = listOf(
    "30 分钟" to 30L * 60 * 1000,
    "1 小时" to 60L * 60 * 1000,
    "2 小时" to 2L * 60 * 60 * 1000,
    "4 小时" to 4L * 60 * 60 * 1000,
    "6 小时" to 6L * 60 * 60 * 1000,
    "8 小时" to 8L * 60 * 60 * 1000
)

/** 疫苗/体检/洗澡按天倒计时 */
private val DAY_PRESETS = listOf(
    "1 天后" to 1,
    "3 天后" to 3,
    "7 天后" to 7,
    "15 天后" to 15,
    "30 天后" to 30
)

/** 提前提醒的候选档位（分钟）。 */
private val ADVANCE_OPTIONS = listOf(
    "准时" to 0,
    "提前5分" to 5,
    "提前15分" to 15,
    "提前30分" to 30,
    "提前1小时" to 60,
    "提前1天" to 1440
)

/** 把提前量转成中文描述。 */
private fun advanceLabel(minutes: Int): String = when {
    minutes <= 0 -> "到点"
    minutes < 60 -> "${minutes}分钟"
    minutes % 1440 == 0 -> "${minutes / 1440}天"
    minutes % 60 == 0 -> "${minutes / 60}小时"
    else -> "${minutes}分钟"
}

/** 把剩余毫秒格式化成「3天2小时后」/「2小时15分后」/「15分钟后」/「已到期」。 */
/** 距现在还剩多少天：用于疫苗这类按天安排的事项。 */
private fun daysAwayText(dueDate: Long, now: Long): String {
    val startOfToday = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val startOfDue = Calendar.getInstance().apply {
        timeInMillis = dueDate
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val days = ((startOfDue - startOfToday) / (24 * 3600 * 1000L)).toInt()
    return when {
        days > 0 -> "距现在还有 $days 天"
        days == 0 -> "就是今天"
        else -> "已过 ${-days} 天"
    }
}

private fun countdownText(remainMs: Long): String {
    if (remainMs <= 0L) return "已到期"
    val totalMin = remainMs / 60_000L
    val days = totalMin / (60 * 24)
    val hours = (totalMin % (60 * 24)) / 60
    val mins = totalMin % 60
    return when {
        days > 0 && hours > 0 -> "${days}天${hours}小时后"
        days > 0 -> "${days}天后"
        hours > 0 && mins > 0 -> "${hours}小时${mins}分后"
        hours > 0 -> "${hours}小时后"
        mins > 0 -> "${mins}分钟后"
        else -> "不到 1 分钟"
    }
}

@Composable
fun ReminderScreen(
    viewModel: ReminderViewModel,
    openAddSignal: Int = 0,
    /** 宝宝出生日期，用于计算官方建议的疫苗接种时间。 */
    birthDate: Long? = null,
    onSignalHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val reminders = viewModel.allReminders.collectAsState().value
    var editing by remember { mutableStateOf<ReminderDraft?>(null) }
    val coroutineScope = rememberCoroutineScope()

    // 底部大加号触发：直接打开新增弹窗（处理完清零，避免切回页面时重复弹出）
    LaunchedEffect(openAddSignal) {
        if (openAddSignal > 0) {
            editing = ReminderDraft()
            onSignalHandled()
        }
    }

    // 每秒刷新倒计时
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000L)
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(
            "提醒与倒计时",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = PeachPinkDeep
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "喂药按小时倒计时；疫苗、体检、洗澡可按天数或选定日期。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(14.dp))

        // 快捷类型入口
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TYPES.forEach { type ->
                OutlinedButton(
                    onClick = { editing = ReminderDraft(typeKey = type.key) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = 4.dp,
                        vertical = 10.dp
                    )
                ) {
                    Icon(type.icon, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(type.label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        if (reminders.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                Text(
                    "还没有提醒\n点上方按钮或底部大号「+」添加",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            // 未完成在前，按到期时间升序
            val sorted = reminders.sortedWith(
                compareBy({ it.status == "done" }, { it.dueDate })
            )
            LazyColumn(Modifier.fillMaxWidth()) {
                items(sorted) { item ->
                    ReminderRow(item, viewModel, now)
                }
            }
        }
    }

    editing?.let { draft ->
        ReminderEditDialog(
            draft = draft,
            birthDate = birthDate,
            onDismiss = { editing = null },
            onSave = { type, title, dueDate, advance ->
                val scope = coroutineScope
                scope.launch {
                    viewModel.addReminder(
                        type = type,
                        title = title,
                        dueDate = dueDate,
                        context = context,
                        advanceMinutes = advance
                    )
                }
                editing = null
                Toast.makeText(
                    context,
                    if (advance > 0) "已设置：提前 ${advanceLabel(advance)} 提醒"
                    else "已设置：到点提醒",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }
}

/** 新增提醒时的草稿状态。 */
private class ReminderDraft(val typeKey: String = "vaccine")

@Composable
private fun ReminderEditDialog(
    draft: ReminderDraft,
    birthDate: Long?,
    onDismiss: () -> Unit,
    onSave: (type: String, title: String, dueDate: Long, advanceMinutes: Int) -> Unit
) {
    val context = LocalContext.current
    var typeKey by remember { mutableStateOf(draft.typeKey) }
    var title by remember { mutableStateOf("") }
    var presetIndex by remember { mutableStateOf(0) }
    var customTime by remember { mutableLongStateOf(0L) }
    var advanceMinutes by remember { mutableStateOf(0) }

    val type = TYPES.firstOrNull { it.key == typeKey } ?: TYPES.first()
    val defaultTitle = "${type.label} 提醒"
    val effectiveTitle = title.ifBlank { defaultTitle }

    // 疫苗走「官方建议时间 + 日历选择」，其他类型仍用「多久之后」
    val isVaccine = typeKey == "vaccine"

    // 计算到期时间
    val dueDate: Long = remember(typeKey, presetIndex, customTime) {
        if (customTime > 0L) {
            customTime
        } else if (type.byHours) {
            System.currentTimeMillis() + HOUR_PRESETS[presetIndex].second
        } else {
            // 按天：当天 + N 天的上午 9:00
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, DAY_PRESETS[presetIndex].second)
                set(Calendar.HOUR_OF_DAY, 9)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            cal.timeInMillis
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新增提醒") },
        text = {
            Column(Modifier.fillMaxWidth()) {
                // 类型选择
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TYPES.forEach { t ->
                        FilterChip(
                            selected = t.key == typeKey,
                            onClick = {
                                typeKey = t.key
                                presetIndex = 0
                                customTime = 0L
                            },
                            label = { Text(t.label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PeachPinkLight
                            )
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("标题（可留空）") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(14.dp))

                if (isVaccine) {
                    // ---------- 疫苗：官方建议时间 + 日历 ----------
                    Text(
                        "选择接种日期",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))

                    // 日历是第一选择
                    Button(
                        onClick = {
                            com.example.xiaoouou.util.DateTimePickerHelper.pickDate(
                                context,
                                if (customTime > 0L) customTime else System.currentTimeMillis()
                            ) { picked -> customTime = picked }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PeachPink)
                    ) {
                        Icon(Icons.Default.CalendarMonth, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (customTime > 0L) "已选：${formatTime(customTime)}"
                            else "从日历选择日期",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(
                        "或按官方建议时间快速选择",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (birthDate == null) "先在宝宝档案里填出生日期，才能算建议日期"
                        else "按宝宝生日 ${DateUtils.formatDate(birthDate)} 推算，" +
                            "依据《国家免疫规划儿童免疫程序》，仅供参考",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))

                    if (birthDate != null) {
                        val upcoming = androidx.compose.runtime.remember(birthDate) {
                            com.example.xiaoouou.util.VaccineSchedule.upcoming(birthDate)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            upcoming.forEach { (dose, at, overdue) ->
                                val selected = customTime in (at - 1000)..(at + 1000)
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            customTime = at
                                            if (title.isBlank()) {
                                                title = "${dose.name} 第${dose.dose}剂"
                                            }
                                        },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (selected)
                                            MaterialTheme.colorScheme.primaryContainer
                                        else CardSurface
                                    )
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                dose.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                dose.ageText +
                                                    if (dose.note.isNotBlank()) " · ${dose.note}" else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                DateUtils.formatDate(at),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = PeachPinkDeep
                                            )
                                            Text(
                                                daysAwayText(at, System.currentTimeMillis()),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (overdue) Color(0xFFC0554F)
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        if (type.byHours) "倒计时多久" else "多久之后",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))

                    val presets = if (type.byHours) HOUR_PRESETS.map { it.first } else DAY_PRESETS.map { it.first }
                    // 两行铺开预设
                    presets.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { label ->
                                val idx = presets.indexOf(label)
                                FilterChip(
                                    selected = customTime == 0L && idx == presetIndex,
                                    onClick = {
                                        presetIndex = idx
                                        customTime = 0L
                                    },
                                    label = {
                                        Text(label, style = MaterialTheme.typography.labelSmall)
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PeachPinkLight
                                    )
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }

                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            DateTimePickerHelper.pick(
                                context,
                                if (customTime > 0L) customTime else System.currentTimeMillis()
                            ) { picked -> customTime = picked }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.AccessTime, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (customTime > 0L) "已选：${formatTime(customTime)}"
                            else "或直接选择具体日期时间",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // ---------- 提前多久提醒 ----------
                Text(
                    "提前多久提醒我",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "默认到点提醒；也可以提前一点，方便提前准备",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ADVANCE_OPTIONS.chunked(3).forEach { rowItems ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowItems.forEach { (label, minutes) ->
                                FilterChip(
                                    selected = advanceMinutes == minutes,
                                    onClick = { advanceMinutes = minutes },
                                    label = {
                                        Text(label, style = MaterialTheme.typography.labelSmall)
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PeachPinkLight
                                    )
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(PeachPinkLight.copy(alpha = 0.5f))
                        .padding(10.dp)
                ) {
                    Column {
                        Text(
                            "计划时间：${formatTime(dueDate)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "倒计时：${countdownText(dueDate - System.currentTimeMillis())}",
                            style = MaterialTheme.typography.bodySmall,
                            color = PeachPinkDeep,
                            fontWeight = FontWeight.Bold
                        )
                        if (advanceMinutes > 0) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "会在 ${formatTime(dueDate - advanceMinutes * 60_000L)} " +
                                    "提前提醒你",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(typeKey, effectiveTitle, dueDate, advanceMinutes) },
                colors = ButtonDefaults.buttonColors(containerColor = PeachPink)
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun ReminderRow(
    item: ReminderItem,
    viewModel: ReminderViewModel,
    now: Long
) {
    val done = item.status == "done"
    val scope = rememberCoroutineScope()
    val remain = item.dueDate - now
    val overdue = !done && remain <= 0L
    val typeMeta = TYPES.firstOrNull { it.key == item.type }

    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (done) MaterialTheme.colorScheme.surfaceVariant
            else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (done) 0.dp else 2.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (done) MaterialTheme.colorScheme.surfaceVariant
                        else PeachPinkLight
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    typeMeta?.icon ?: Icons.Default.AccessTime,
                    contentDescription = null,
                    tint = if (done) MaterialTheme.colorScheme.onSurfaceVariant else PeachPinkDeep,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (done) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    buildString {
                        append(formatTime(item.dueDate))
                        if (item.advanceMinutes > 0) {
                            append(" · 提前")
                            append(advanceLabel(item.advanceMinutes))
                            append("提醒")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when {
                        done -> "已完成"
                        overdue -> "已到期 · ${countdownText(remain)}"
                        else -> "倒计时 ${countdownText(remain)}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        done -> MaterialTheme.colorScheme.onSurfaceVariant
                        overdue -> Color(0xFFE0533D)
                        else -> PeachPinkDeep
                    }
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    // 除了倒计时，再给一个「还剩几天」的直观说法
                    text = if (done) "" else daysAwayText(item.dueDate, now),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (overdue) Color(0xFFE0533D)
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 完成按钮
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (done) PeachPink else PeachPink.copy(alpha = 0.12f))
                    .clickable(enabled = !done) {
                        scope.launch { viewModel.markDone(item) }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = if (done) "已完成" else "标记完成",
                    tint = if (done) Color.White else PeachPinkDeep,
                    modifier = Modifier.size(if (done) 20.dp else 18.dp)
                )
            }
        }
    }
}
