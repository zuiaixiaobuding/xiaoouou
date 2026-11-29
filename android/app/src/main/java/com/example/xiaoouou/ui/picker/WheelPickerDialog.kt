// 文件路径：app/src/main/java/com/example/xiaoouou/ui/picker/WheelPickerDialog.kt
package com.example.xiaoouou.ui.picker

import android.app.Dialog
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.ColorDrawable
import android.text.format.DateFormat
import android.view.Gravity
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.xiaoouou.data.DARK_MODE_FOLLOW_SYSTEM
import com.example.xiaoouou.data.DARK_MODE_FOLLOW_TIME
import com.example.xiaoouou.data.DARK_MODE_FORCE_OFF
import com.example.xiaoouou.data.DARK_MODE_FORCE_ON
import com.example.xiaoouou.data.SettingsRepository
import com.example.xiaoouou.ui.theme.小欧欧Theme
import java.util.Calendar

/**
 * 华为/EMUI 风格的滚轮选择器（时间 / 日期）。
 *
 * 原来的 Material 表盘（点表盘选刻度）在小屏上容易点错，用户也更习惯华为自带的
 * 「时 / 分」滚轮。这里统一成底部卡片 + 滚轮 + 取消/确定。
 *
 * 因为调用方都是 `DateTimePickerHelper.pickXxx(context, ...)` 这种非 Composable 的
 * 入口，所以弹窗用 Dialog + ComposeView 承载，并把 Activity 的
 * Lifecycle / ViewModelStore / SavedStateRegistry 手动挂到 ComposeView 上，
 * 否则 Dialog 的独立 window 里找不到这些 owner 会直接崩。
 */
object WheelPicker {

    /** 只选时间：保留 date 部分，只改时分。 */
    fun showTime(context: Context, initial: Long, onPicked: (Long) -> Unit) {
        val activity = context.findComponentActivity() ?: return
        show(activity, title = "选择时间") { dismiss ->
            WheelTimePicker(
                initialMillis = initial,
                onCancel = dismiss,
                onConfirm = { hour, minute ->
                    val cal = Calendar.getInstance().apply {
                        timeInMillis = initial
                        set(Calendar.HOUR_OF_DAY, hour)
                        set(Calendar.MINUTE, minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    dismiss()
                    onPicked(cal.timeInMillis)
                }
            )
        }
    }

    /** 只选日期：保留原来的时分秒，只改年月日。 */
    fun showDate(context: Context, initial: Long, onPicked: (Long) -> Unit) {
        val activity = context.findComponentActivity() ?: return
        show(activity, title = "选择日期") { dismiss ->
            WheelDatePicker(
                initialMillis = initial,
                onCancel = dismiss,
                onConfirm = { year, month0, day ->
                    val cal = Calendar.getInstance().apply {
                        timeInMillis = initial
                        set(Calendar.YEAR, year)
                        set(Calendar.MONTH, month0)
                        set(Calendar.DAY_OF_MONTH, day)
                    }
                    dismiss()
                    onPicked(cal.timeInMillis)
                }
            )
        }
    }

    /**
     * 选「提醒间隔」：只有小时 / 分钟两列，没有上午下午。
     *
     * 范围 30 分钟 ~ 12 小时，靠滚轮项本身约束（0 小时只能选 30 分起，
     * 12 小时只能选 0 分），不会出现「选到越界值再弹回」的来回跳。
     */
    fun showInterval(context: Context, initialMinutes: Int, onPicked: (Int) -> Unit) {
        val activity = context.findComponentActivity() ?: return
        show(activity, title = "提醒间隔") { dismiss ->
            WheelIntervalPicker(
                initialMinutes = initialMinutes,
                onCancel = dismiss,
                onConfirm = { minutes ->
                    dismiss()
                    onPicked(minutes)
                }
            )
        }
    }

    // ---------------- 弹窗承载 ----------------

    private fun show(
        activity: ComponentActivity,
        title: String,
        content: @Composable (dismiss: () -> Unit) -> Unit
    ) {
        val dialog = Dialog(activity)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val dismiss = { if (dialog.isShowing) dialog.dismiss() }

        val root = ComposeView(activity).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            // Dialog 的 window 不在 Activity 的 view 树里，这些 owner 必须手动补上
            setViewTreeLifecycleOwner(activity)
            setViewTreeViewModelStoreOwner(activity)
            setViewTreeSavedStateRegistryOwner(activity)
            setContent {
                小欧欧Theme(darkTheme = resolveDark(activity)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .navigationBarsPadding()
                            .padding(bottom = 10.dp)
                    ) {
                        PickerCard(title = title) { content(dismiss) }
                    }
                }
            }
        }
        dialog.setContentView(root)
        dialog.setOnShowListener {
            dialog.window?.apply {
                setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setGravity(Gravity.BOTTOM)
                setDimAmount(0.35f)
                setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
            }
        }
        dialog.show()
    }

    /** 起始浅色/深色与 App 内设置保持一致（强制深色 / 跟随时间 / 跟随系统）。 */
    private fun resolveDark(context: Context): Boolean {
        val mode = try {
            context.getSharedPreferences("xiaoouou_flags", Context.MODE_PRIVATE)
                .getInt(SettingsRepository.KEY_CACHED_DARK_MODE, DARK_MODE_FOLLOW_SYSTEM)
        } catch (t: Throwable) {
            DARK_MODE_FOLLOW_SYSTEM
        }
        return when (mode) {
            DARK_MODE_FORCE_ON -> true
            DARK_MODE_FORCE_OFF -> false
            DARK_MODE_FOLLOW_TIME -> SettingsRepository.isNightTime(
                Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            )
            else -> {
                val night = context.resources.configuration.uiMode and
                    android.content.res.Configuration.UI_MODE_NIGHT_MASK
                night == android.content.res.Configuration.UI_MODE_NIGHT_YES
            }
        }
    }

    private fun Context.findComponentActivity(): ComponentActivity? {
        var c: Context? = this
        while (c is ContextWrapper) {
            if (c is ComponentActivity) return c
            c = c.baseContext
        }
        return c as? ComponentActivity
    }
}

/** 弹窗卡片：标题 + 内容。取消/确定放在内容里，和华为的排版一致。 */
@Composable
private fun PickerCard(title: String, content: @Composable () -> Unit) {
    val bg = MaterialTheme.colorScheme.surface
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(bg)
            .padding(top = 16.dp, bottom = 10.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
        )
        Spacer(Modifier.height(6.dp))
        content()
    }
}

/** 弹窗底部按钮行：取消 / 确定。 */
@Composable
private fun PickerActions(onCancel: () -> Unit, onConfirm: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "取消",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable { onCancel() }
                .padding(horizontal = 16.dp, vertical = 12.dp)
        )
        Text(
            "确定",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable { onConfirm() }
                .padding(horizontal = 16.dp, vertical = 12.dp)
        )
    }
}

/**
 * 时间滚轮。
 *
 * 跟随系统 12/24 小时制：12 小时制时多一列「上午 / 下午」，
 * 和华为自带选择器一致；24 小时制直接 00-23，不会出现多余的表盘。
 */
@Composable
private fun WheelTimePicker(
    initialMillis: Long,
    onCancel: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit
) {
    val context = LocalContext.current
    val is24 = remember { DateFormat.is24HourFormat(context) }
    val init = remember(initialMillis) {
        Calendar.getInstance().apply { timeInMillis = initialMillis }
    }
    var hour24 by remember { mutableIntStateOf(init.get(Calendar.HOUR_OF_DAY)) }
    var minute by remember { mutableIntStateOf(init.get(Calendar.MINUTE)) }
    var isAm by remember { mutableIntStateOf(if (hour24 < 12) 0 else 1) }
    var hour12 by remember {
        mutableIntStateOf((if (hour24 % 12 == 0) 12 else hour24 % 12).coerceIn(1, 12))
    }

    fun currentHour24(): Int = if (is24) {
        hour24
    } else {
        when {
            isAm == 0 && hour12 == 12 -> 0
            isAm == 0 -> hour12
            hour12 == 12 -> 12
            else -> hour12 + 12
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!is24) {
                PickerColumn(
                    items = listOf("上午", "下午"),
                    selectedIndex = isAm,
                    onSelectedChange = { isAm = it },
                    itemToString = { it },
                    loop = false,
                    modifier = Modifier.width(84.dp)
                )
                Spacer(Modifier.width(6.dp))
                WheelIntColumn(
                    values = (1..12).toList(),
                    selected = hour12,
                    onSelect = { hour12 = it },
                    suffix = "时",
                    pad = false
                )
            } else {
                WheelIntColumn(
                    values = (0..23).toList(),
                    selected = hour24,
                    onSelect = { hour24 = it },
                    suffix = "时",
                    pad = true
                )
            }
            Spacer(Modifier.width(10.dp))
            WheelIntColumn(
                values = (0..59).toList(),
                selected = minute,
                onSelect = { minute = it },
                suffix = "分",
                pad = true
            )
        }
        Spacer(Modifier.height(6.dp))
        PickerActions(
            onCancel = onCancel,
            onConfirm = { onConfirm(currentHour24(), minute) }
        )
    }
}

/**
 * 日期滚轮：年 / 月 / 日。
 *
 * 日数随年月变化（2 月 28/29 天），选到 31 号再切到 2 月会就近收敛到月末。
 */
@Composable
private fun WheelDatePicker(
    initialMillis: Long,
    onCancel: () -> Unit,
    onConfirm: (year: Int, month0: Int, day: Int) -> Unit
) {
    val init = remember(initialMillis) {
        Calendar.getInstance().apply { timeInMillis = initialMillis }
    }
    val thisYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    var year by remember { mutableIntStateOf(init.get(Calendar.YEAR)) }
    var month0 by remember { mutableIntStateOf(init.get(Calendar.MONTH)) }
    var day by remember { mutableIntStateOf(init.get(Calendar.DAY_OF_MONTH)) }

    val years = remember(thisYear) { (thisYear downTo 1900).toList() }
    val days = daysInMonth(year, month0)
    val safeDay = day.coerceIn(1, days)

    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PickerColumn(
                items = years,
                selectedIndex = years.indexOf(year).coerceAtLeast(0),
                onSelectedChange = { idx -> year = years[idx] },
                itemToString = { "$it 年" },
                loop = false,
                modifier = Modifier.width(112.dp)
            )
            Spacer(Modifier.width(6.dp))
            PickerColumn(
                items = (1..12).toList(),
                selectedIndex = month0,
                onSelectedChange = { idx -> month0 = idx },
                itemToString = { "$it 月" },
                loop = false,
                modifier = Modifier.width(84.dp)
            )
            Spacer(Modifier.width(6.dp))
            PickerColumn(
                items = (1..days).toList(),
                selectedIndex = safeDay - 1,
                onSelectedChange = { idx -> day = idx + 1 },
                itemToString = { "$it 日" },
                loop = false,
                modifier = Modifier.width(84.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        PickerActions(
            onCancel = onCancel,
            onConfirm = { onConfirm(year, month0, safeDay) }
        )
    }
}

/** 数字滚轮 + 单位，单位画在滚轮右侧，而不是混在每一项里。 */
@Composable
private fun WheelIntColumn(
    values: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
    suffix: String,
    pad: Boolean
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        PickerColumn(
            items = values,
            selectedIndex = values.indexOf(selected).coerceAtLeast(0),
            onSelectedChange = { idx -> onSelect(values[idx]) },
            itemToString = {
                if (pad) String.format(java.util.Locale.CHINA, "%02d", it) else "$it"
            },
            loop = true,
            modifier = Modifier.width(84.dp)
        )
        Text(
            suffix,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 16.sp
        )
    }
}

/** 某个小时数下允许的分钟项：0 点最少 30 分，12 点只能 0 分。 */
private fun intervalMinutesFor(hour: Int): List<Int> = when (hour) {
    12 -> listOf(0)
    0 -> (30..55 step 5).toList()
    else -> (0..55 step 5).toList()
}

private fun nearestMinute(items: List<Int>, minute: Int): Int =
    items.minByOrNull { kotlin.math.abs(it - minute) } ?: items.first()

/** 「提醒间隔」滚轮：小时 + 分钟，只有间隔概念，没有上午/下午。 */
@Composable
private fun WheelIntervalPicker(
    initialMinutes: Int,
    onCancel: () -> Unit,
    onConfirm: (minutes: Int) -> Unit
) {
    val start = initialMinutes.coerceIn(30, 720)
    var hour by remember { mutableIntStateOf(start / 60) }
    var minute by remember {
        mutableIntStateOf(nearestMinute(intervalMinutesFor(start / 60), start % 60))
    }
    val minuteItems = intervalMinutesFor(hour)
    val total = (hour * 60 + minute).coerceIn(30, 720)

    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PickerColumn(
                items = (0..12).toList(),
                selectedIndex = hour,
                onSelectedChange = { h ->
                    hour = h
                    minute = nearestMinute(intervalMinutesFor(h), minute)
                },
                itemToString = { "$it 小时" },
                loop = false,
                modifier = Modifier.width(120.dp)
            )
            Spacer(Modifier.width(10.dp))
            PickerColumn(
                items = minuteItems,
                selectedIndex = minuteItems.indexOf(minute).coerceAtLeast(0),
                onSelectedChange = { idx -> minute = minuteItems[idx] },
                itemToString = { String.format(java.util.Locale.CHINA, "%02d 分", it) },
                loop = false,
                modifier = Modifier.width(120.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "= 每隔 ${intervalLabel(total)} 提醒一次",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp)
        )
        PickerActions(
            onCancel = onCancel,
            onConfirm = { onConfirm(total) }
        )
    }
}

private fun intervalLabel(minutes: Int): String = when {
    minutes < 60 -> "$minutes 分钟"
    minutes % 60 == 0 -> "${minutes / 60} 小时"
    else -> "${minutes / 60} 小时 ${minutes % 60} 分"
}

private fun daysInMonth(year: Int, month0: Int): Int {
    val cal = Calendar.getInstance()
    cal.set(Calendar.YEAR, year)
    cal.set(Calendar.MONTH, month0)
    cal.set(Calendar.DAY_OF_MONTH, 1)
    return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
}
