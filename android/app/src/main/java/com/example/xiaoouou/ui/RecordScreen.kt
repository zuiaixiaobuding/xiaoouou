package com.example.xiaoouou.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.xiaoouou.data.entity.DiaperRecord
import com.example.xiaoouou.data.entity.Feeding
import com.example.xiaoouou.data.entity.HealthRecord
import com.example.xiaoouou.data.entity.SleepRecord
import com.example.xiaoouou.data.entity.Weight
import com.example.xiaoouou.ui.theme.CardSurface
import com.example.xiaoouou.ui.theme.PeachPink
import com.example.xiaoouou.ui.theme.PeachPinkDeep
import com.example.xiaoouou.ui.theme.PeachPinkLight
import com.example.xiaoouou.ui.util.formatTime
import com.example.xiaoouou.util.DateTimePickerHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

private const val MEDICAL_NOTICE = "用药请严格按医嘱执行"
private val PAGE_BG = Color(0xFFFDF3F6)
// 睡眠只有「小睡 / 夜觉」两种；其余时间自然就是清醒，不再单列
// internal：时间轴的「点一下就能改」弹窗也要用同一套选项，避免两处写法不一致
internal val SLEEP_TYPES = listOf("小睡", "夜觉")
internal val DIAPER_TYPES = listOf("尿", "便便", "混合", "换尿布")
internal val DIAPER_CONSISTENCY = listOf("稀", "软", "成形", "干硬")
internal val DIAPER_COLOR = listOf("黄色", "绿色", "棕色", "黑色", "红色")

private fun fullDateTime(ts: Long): String =
    SimpleDateFormat("MM月dd日 HH:mm", Locale.CHINA).format(Date(ts))

/** 只显示时:分，用于计时中的「开始于 15:47」。 */
private fun hm(ts: Long): String =
    SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(ts))

/** 秒数转「12:05」表盘格式。 */
private fun fmtSec(sec: Int): String =
    String.format(Locale.CHINA, "%02d:%02d", sec / 60, sec % 60)

/**
 * 单侧计时牌：显示该侧已累计时长；当前正在计时的一侧高亮并显示「计时中」。
 * 点一下即切换到该侧。
 */
@Composable
private fun SideTimerCard(
    label: String,
    seconds: Int,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = if (active) PeachPink else CardSurface
    val fg = if (active) Color.White else PeachPinkDeep
    Surface(
        modifier = modifier
            .height(92.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() },
        color = bg,
        shape = RoundedCornerShape(16.dp),
        border = if (active) null else BorderStroke(1.5.dp, PeachPink.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) Color.White.copy(alpha = 0.9f)
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                fmtSec(seconds),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = fg
            )
            Spacer(Modifier.height(2.dp))
            Text(
                if (active) "计时中" else "点此切换",
                style = MaterialTheme.typography.labelSmall,
                color = if (active) Color.White.copy(alpha = 0.85f)
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun RecordScreen(
    viewModel: RecordViewModel,
    initialTab: Int = -1,
    /** 从首页卡片进来时，直接滚到对应的录入卡片，而不是停在汇总上 */
    scrollToEntry: Boolean = false
) {
    val context = LocalContext.current
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    // -1 = 还没决定，等首帧喂奶数据回来后再按「上次的喂养方式」对齐
    var selectedIndex by remember { mutableStateOf(initialTab) }
    // 用户手动点过（或外部指定过页签）之后就不再自动切换，避免抢操作
    var userPicked by remember { mutableStateOf(initialTab >= 0) }

    val message by viewModel.message.collectAsState()
    LaunchedEffect(message) {
        if (message != null) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.consumeMessage()
        }
    }

    // 进入记录页时：上次是亲喂就默认停在亲喂，上次是瓶喂就停在瓶喂
    LaunchedEffect(Unit) {
        val existing = try {
            viewModel.feedings.first()
        } catch (e: Exception) {
            emptyList()
        }
        if (!userPicked) {
            val last = existing.maxByOrNull { it.timestamp }
            selectedIndex = if (last != null && isBreastType(last.type)) 1 else 0
        }
    }

    val current = if (selectedIndex < 0) 0 else selectedIndex

    // 列表结构：[0]=吸顶分类栏  [1]=间隔
    // 瓶喂/亲喂：[2]=今日汇总  [3]=录入卡片
    // 挤奶/睡眠/便便…：        [2]=录入卡片
    val entryIndex = if (current == 0 || current == 1) 3 else 2
    // 吸顶栏会盖住列表顶部，滚完再往下挪一点，否则录入卡片被压在栏下面
    val stickyHeightPx = with(androidx.compose.ui.platform.LocalDensity.current) { 150.dp.toPx() }
    var didScroll by remember { mutableStateOf(false) }
    LaunchedEffect(current, scrollToEntry) {
        if (scrollToEntry && !didScroll) {
            didScroll = true
            // 等首帧布局完成再滚，否则位置还没算出来
            kotlinx.coroutines.delay(150L)
            runCatching {
                listState.animateScrollToItem(entryIndex)
                listState.scrollBy(-stickyHeightPx)
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp)
    ) {
        // 分类切换吸顶：从首页跳进来滚到录入卡片后，顶部按钮仍然在，
        // 不用再滑回最上面才能换分类
        @OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
        stickyHeader {
            androidx.compose.foundation.layout.Box(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(bottom = 6.dp)
            ) {
                Column {
                    FeedModeSelector(selected = current) {
                        selectedIndex = it
                        userPicked = true
                    }
                    Spacer(Modifier.height(8.dp))
                    OtherCategoryRow(selected = current) {
                        selectedIndex = it
                        userPicked = true
                    }
                }
            }
        }
        item { Spacer(Modifier.height(6.dp)) }

        when (current) {
            0 -> {
                item { FeedingSummaryCard(viewModel) }
                item { BottleSection(viewModel) }
                item { FeedingHistorySection(viewModel) }
            }
            1 -> {
                item { FeedingSummaryCard(viewModel) }
                item { BreastSection(viewModel) }
                item { FeedingHistorySection(viewModel) }
            }
            6 -> {
                item { PumpSection(viewModel) }
                item { FeedingHistorySection(viewModel, onlyPump = true) }
            }
            2 -> item { SleepSection(viewModel) }
            3 -> item { DiaperSection(viewModel) }
            4 -> item { GrowthSection(viewModel) }
            else -> item { HealthSection(viewModel) }
        }
    }
}

private fun isBreastType(type: String): Boolean =
    type == "left" || type == "right" || type == "breast"

/** 计时结束时轻震一下：手机塞在哺乳枕下面也知道停了。 */
private fun vibrateOnce(context: android.content.Context) {
    try {
        val vibrator = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            val manager = context.getSystemService(android.content.Context.VIBRATOR_MANAGER_SERVICE)
                as? android.os.VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(android.content.Context.VIBRATOR_SERVICE)
                as? android.os.Vibrator
        }
        if (vibrator == null || !vibrator.hasVibrator()) return
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            vibrator.vibrate(
                android.os.VibrationEffect.createOneShot(
                    150L,
                    android.os.VibrationEffect.DEFAULT_AMPLITUDE
                )
            )
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(150L)
        }
    } catch (t: Throwable) {
        // 没有马达或权限被拒，静默失败即可
    }
}

/**
 * 喂养方式大按钮：瓶喂 / 亲喂。
 * 这两项是最高频的记录，做成整行大块，避免在截图里显得过小不易点。
 */
@Composable
private fun FeedModeSelector(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FeedModeButton(
            label = "瓶喂",
            hint = "奶瓶 / 奶粉",
            icon = Icons.Default.LocalDrink,
            selected = selected == 0,
            modifier = Modifier.weight(1f)
        ) { onSelect(0) }
        FeedModeButton(
            label = "亲喂",
            hint = "母乳直喂",
            icon = Icons.Default.Favorite,
            selected = selected == 1,
            modifier = Modifier.weight(1f)
        ) { onSelect(1) }
        FeedModeButton(
            label = "挤奶",
            hint = "吸奶器",
            icon = Icons.Default.WaterDrop,
            selected = selected == 6,
            modifier = Modifier.weight(1f)
        ) { onSelect(6) }
    }
}

@Composable
private fun FeedModeButton(
    label: String,
    hint: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(78.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = if (selected) null else BorderStroke(1.5.dp, PeachPink.copy(alpha = 0.5f)),
        shadowElevation = if (selected) 6.dp else 0.dp
    ) {
        Box(
            modifier = Modifier
                .background(
                    if (selected) {
                        Brush.verticalGradient(listOf(PeachPink, PeachPinkDeep))
                    } else {
                        Brush.verticalGradient(listOf(CardSurface, CardSurface))
                    },
                    RoundedCornerShape(18.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) Color.White else PeachPinkDeep,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) Color.White else PeachPinkDeep
                    )
                    Text(
                        hint,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) Color.White.copy(alpha = 0.85f)
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** 次要类别：保持小号 chip 即可。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OtherCategoryRow(selected: Int, onSelect: (Int) -> Unit) {
    val items = listOf("睡眠" to 2, "便便" to 3, "成长" to 4, "健康" to 5)
    // 等分的分段控件：比大小不一的 FilterChip 整齐，也和上面三个大按钮区分开
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEach { (label, index) ->
            val active = selected == index
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) CardSurface else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    color = if (active) PeachPinkDeep else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** 可点击修改的记录时间。internal：时间轴的编辑弹窗复用。 */
@Composable
internal fun TimePickerRow(
    value: Long,
    onPick: (Long) -> Unit,
    label: String = "记录时间",
    enabled: Boolean = true
) {
    val context = LocalContext.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            // 点整行直接调时间表盘；要改日期再点右侧日期块
            .then(
                if (enabled) Modifier.clickable {
                    DateTimePickerHelper.pickTime(context, value, onPick)
                } else Modifier
            ),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.AccessTime, null, tint = PeachPinkDeep, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.weight(1f))
            if (!enabled) {
                Text(
                    "忘记了",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                // 日期单独一块，需要时才去改
                Text(
                    timeOnlyText(value),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = PeachPinkDeep
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            DateTimePickerHelper.pickDateKeepingTime(context, value, onPick)
                        }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        dateOnlyText(value),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** 只显示「HH:mm」。 */
private fun timeOnlyText(ms: Long): String =
    java.text.SimpleDateFormat("HH:mm", java.util.Locale.CHINA)
        .format(java.util.Date(ms))

/** 只显示「M月d日」，跨年时带上年份。 */
private fun dateOnlyText(ms: Long): String {
    val cal = java.util.Calendar.getInstance()
    val now = java.util.Calendar.getInstance()
    cal.timeInMillis = ms
    val sameYear = cal.get(java.util.Calendar.YEAR) == now.get(java.util.Calendar.YEAR)
    val pattern = if (sameYear) "M月d日" else "yyyy年M月d日"
    return java.text.SimpleDateFormat(pattern, java.util.Locale.CHINA)
        .format(java.util.Date(ms))
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)
    )
}

@Composable
private fun PrimaryButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = PeachPink)
    ) { Text(text, fontWeight = FontWeight.Bold) }
}

@Composable
private fun RecordCard(
    title: String,
    subtitle: String,
    tint: Color,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = tint)
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.Edit, "修改", tint = PeachPinkDeep, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.Delete, "删除", tint = Color(0xFFB0596E), modifier = Modifier.size(18.dp))
            }
        }
    }
}

// ---------------- 瓶喂 / 亲喂（计时为主，快捷补记为辅） ----------------

@Composable
private fun BottleSection(viewModel: RecordViewModel) {
    val context = LocalContext.current
    var amountText by remember { mutableStateOf("") }
    var at by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // 补记的开始时间 + 「忘记了」开关：勾选后只记录结束时间
    var startAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var forgotStart by remember { mutableStateOf(false) }
    // 瓶喂的奶是母乳还是奶粉：母乳可以瓶喂（挤出来的），奶粉只能瓶喂
    var milkType by remember { mutableStateOf("formula") }
    // 用户手动选过之后，就不再被「上次喂的」覆盖
    var milkTouched by remember { mutableStateOf(false) }
    // 切换奶的种类：非 null = 待确认的目标种类
    var pendingMilkSwitch by remember { mutableStateOf<String?>(null) }
    // 切换对话框里「是否重新计时」
    var restartTimerOnSwitch by remember { mutableStateOf(true) }
    // 计时结束后待补记奶量的记录 id：非 null = 弹「补记奶量」对话框
    var pendingAmountId by remember { mutableStateOf<Long?>(null) }
    // 只看瓶喂类型的进行中记录，避免与亲喂的计时互相干扰
    val rawOngoing by viewModel.ongoingFeeding.collectAsState()
    val ongoing = rawOngoing?.takeIf { it.type == "bottle" }

    // 默认跟随「上次瓶喂」的奶种类，不用每次手动选
    LaunchedEffect(Unit) {
        if (!milkTouched) {
            val all = try {
                viewModel.feedings.first()
            } catch (e: Exception) {
                emptyList<Feeding>()
            }
            val lastBottle = all
                .filter { it.type == "bottle" || it.type == "mixed" }
                .maxByOrNull { it.timestamp }
            if (lastBottle != null) {
                milkType = if (lastBottle.milkType == "breastmilk") "breastmilk" else "formula"
            }
        }
    }

    // 计时刷新
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(ongoing?.id) {
        while (ongoing != null) {
            now = System.currentTimeMillis()
            delay(1000L)
        }
    }

    Column {
        if (pendingMilkSwitch != null) {
            val target = pendingMilkSwitch!!
            val targetLabel = if (target == "breastmilk") "母乳" else "奶粉"
            AlertDialog(
                onDismissRequest = { pendingMilkSwitch = null },
                title = { Text("切换到$targetLabel") },
                text = {
                    Column {
                        Text(
                            if (ongoing != null)
                                "当前正在计时，切换奶的种类后要重新开始计时吗？"
                            else "确认这次喂的是" + targetLabel + "吗？"
                        )
                        if (ongoing != null) {
                            Spacer(Modifier.height(12.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = restartTimerOnSwitch,
                                    onCheckedChange = { restartTimerOnSwitch = it }
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "重新开始计时（已计时的时长会清零）",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val wasOngoing = ongoing != null
                        val restart = wasOngoing && restartTimerOnSwitch
                        pendingMilkSwitch = null
                        milkTouched = true
                        milkType = target
                        if (restart) {
                            // 清掉旧计时并按新的奶种类重新开一段（同一个事务里完成）
                            viewModel.restartFeeding("bottle")
                        }
                    }) { Text(if (ongoing != null) "确认切换" else "确认") }
                },
                dismissButton = {
                    TextButton(onClick = { pendingMilkSwitch = null }) { Text("取消") }
                }
            )
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                // 标题 + 奶种类：放在同一行，不再让 chip 单独占一行
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "喂奶计时",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    MiniSegmented(
                        options = listOf("breastmilk" to "母乳", "formula" to "奶粉"),
                        selected = milkType,
                        onSelect = { key ->
                            // 无论是否在计时，切换都要先确认
                            if (milkType != key) {
                                restartTimerOnSwitch = true
                                pendingMilkSwitch = key
                            }
                        }
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    "点一下开始，再点一下结束。可直接补记。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))

                if (ongoing == null) {
                    Button(
                        onClick = { viewModel.startFeeding("bottle") },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PeachPink)
                    ) {
                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("开始喂奶", fontWeight = FontWeight.Bold)
                    }
                } else {
                    val elapsed = ((now - ongoing!!.startTime) / 1000L).coerceAtLeast(0)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "正在喂奶中",
                            style = MaterialTheme.typography.labelLarge,
                            color = PeachPinkDeep,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = String.format(
                                Locale.CHINA,
                                "%02d:%02d",
                                elapsed / 60,
                                elapsed % 60
                            ),
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = PeachPinkDeep
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "开始于 ${fullDateTime(ongoing!!.startTime)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = {
                                val finishedId = ongoing!!.id
                                val ml = amountText.toIntOrNull()
                                viewModel.finishFeeding(ml, System.currentTimeMillis(), milkType)
                                vibrateOnce(context)
                                amountText = ""
                                // 时长已保存，接着弹一个补记奶量的对话框
                                pendingAmountId = finishedId
                            },
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PeachPinkDeep)
                        ) {
                            Icon(Icons.Default.Stop, null, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("结束喂奶", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (pendingAmountId != null) {
            val finishedId = pendingAmountId!!
            var mlText by remember(finishedId) { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { pendingAmountId = null },
                title = { Text("喂奶结束") },
                text = {
                    Column {
                        Text("喂奶结束，记录一下奶量吧（选填）")
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = mlText,
                            onValueChange = { mlText = it },
                            label = { Text("奶量 (ml)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        pendingAmountId = null
                        val ml = mlText.toIntOrNull()
                        if (ml != null && ml > 0) viewModel.updateFeedingAmount(finishedId, ml)
                    }) { Text("保存") }
                },
                dismissButton = {
                    TextButton(onClick = { pendingAmountId = null }) { Text("跳过") }
                }
            )
        }

        Spacer(Modifier.height(16.dp))

        SectionTitle("补记之前的记录")
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                // 奶量：一行放完，单位跟在输入框里
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    placeholder = { Text("奶量") },
                    suffix = { Text("ml") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                // 常用奶量快捷块
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30, 60, 90, 120, 150).forEach { ml ->
                        val active = amountText == ml.toString()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (active) PeachPink
                                    else MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (active) PeachPink
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { amountText = ml.toString() }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "$ml",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                color = if (active) Color.White
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )
                )
                Spacer(Modifier.height(4.dp))

                // 开始时间：勾选「忘记了」后置灰
                CompactTimeRow(
                    label = "开始",
                    value = startAt,
                    enabled = !forgotStart,
                    onPick = { startAt = it }
                )
                // 「忘记了」单独一行，别和时间抢宽度
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { forgotStart = !forgotStart }
                        .padding(start = 22.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = forgotStart, onCheckedChange = { forgotStart = it })
                    Spacer(Modifier.width(2.dp))
                    Text(
                        "不记得开始时间了",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                CompactTimeRow(
                    label = "结束",
                    value = at,
                    enabled = true,
                    onPick = { at = it }
                )

                // 补记也会写时长：这里先把「按结束 − 开始算」的结果显示出来，
                // 保存后最近记录里就能看到同一串时长，不用再怀疑到底记没记上
                val previewSec = if (!forgotStart && at > startAt) {
                    ((at - startAt) / 1000L).toInt()
                } else 0
                Spacer(Modifier.height(2.dp))
                Text(
                    if (previewSec > 0) {
                        "本次时长 ${previewSec / 60}分${previewSec % 60}秒"
                    } else {
                        "没填开始时间时，这条记录不会有喂奶时长"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (previewSec > 0) PeachPinkDeep
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, bottom = 2.dp)
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                val ml = amountText.toIntOrNull()
                if (ml == null || ml <= 0) {
                    Toast.makeText(context, "请输入有效奶量", Toast.LENGTH_SHORT).show()
                } else {
                    val end = if (at <= 0L) System.currentTimeMillis() else at
                    val start = if (forgotStart) 0L else startAt
                    viewModel.saveBottleFeeding(ml, end, milkType, start)
                    amountText = ""
                    at = System.currentTimeMillis()
                    startAt = System.currentTimeMillis()
                    forgotStart = false
                    Toast.makeText(context, "已补记", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PeachPink)
        ) { Text("保存这一笔", fontWeight = FontWeight.Bold) }
    }
}

/** 紧凑时间行：一行放完「时间 + 日期」，不换行。 */
@Composable
private fun CompactTimeRow(
    label: String,
    value: Long,
    enabled: Boolean,
    onPick: (Long) -> Unit
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled) {
                DateTimePickerHelper.pickTime(context, value, onPick)
            }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.AccessTime,
            contentDescription = null,
            tint = if (enabled) PeachPinkDeep else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.weight(1f))
        if (enabled) {
            Text(
                timeOnlyText(value),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = PeachPinkDeep,
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.width(6.dp))
            Text(
                dateOnlyText(value),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        DateTimePickerHelper.pickDateKeepingTime(context, value, onPick)
                    }
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        } else {
            Text(
                "未记录",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 小节里的迷你分段控件（母乳 / 奶粉这种二选一）。 */
@Composable
private fun MiniSegmented(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEach { (key, label) ->
            val active = selected == key
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) CardSurface else Color.Transparent)
                    .clickable { onSelect(key) }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    color = if (active) PeachPinkDeep else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * 喂奶汇总：今日 + 近 7 天的瓶喂奶量与亲喂时长。
 *
 * 首页的快捷圆钮现在跳到这里，用户点「母乳」就能看到累计，
 * 而不是像以前那样凭空生成一条改不了也删不掉的记录。
 */
@Composable
private fun FeedingSummaryCard(viewModel: RecordViewModel) {
    val feedings by viewModel.feedings.collectAsState()

    val dayStart = remember {
        java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val weekStart = dayStart - 6L * 24 * 60 * 60 * 1000

    fun bottleMl(list: List<Feeding>) =
        list.filter {
            it.type != "left" && it.type != "right" && it.type != "breast" && it.type != "pump"
        }.sumOf { it.amountMl ?: 0 }

    /** 瓶喂里属于奶粉的部分。 */
    fun formulaMl(list: List<Feeding>) =
        list.filter {
            it.type != "left" && it.type != "right" && it.type != "breast" && it.type != "pump"
        }.filter { it.milkType == "formula" }.sumOf { it.amountMl ?: 0 }

    /** 瓶喂里属于母乳的部分（挤出来用奶瓶喂的）。 */
    fun breastmilkBottleMl(list: List<Feeding>) = bottleMl(list) - formulaMl(list)

    fun pumpMl(list: List<Feeding>) =
        list.filter { it.type == "pump" }.sumOf { it.amountMl ?: 0 }

    fun breastSec(list: List<Feeding>, side: String) =
        list.sumOf {
            if (side == "left") it.leftDurationSec ?: 0 else it.rightDurationSec ?: 0
        }

    val today = feedings.filter { it.timestamp >= dayStart }
    val week = feedings.filter { it.timestamp >= weekStart }

    fun mmss(sec: Int) = "${sec / 60}分${sec % 60}秒"

    Column {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "今日喂奶",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    // 近 7 天折成右上角一行小字，不再占一整行
                    Text(
                        "近 7 天 ${week.count { it.type != "pump" }} 次",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth()) {
                    SummaryCell("瓶喂", "${bottleMl(today)} ml", Modifier.weight(1f))
                    SummaryCell("挤奶", "${pumpMl(today)} ml", Modifier.weight(1f))
                    SummaryCell(
                        "亲喂",
                        mmss(breastSec(today, "left") + breastSec(today, "right")),
                        Modifier.weight(1f)
                    )
                    SummaryCell("次数", "${today.count { it.type != "pump" }} 次", Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                // 细分合并成一行，中间用分隔点，降低信息密度
                Text(
                    "母乳 ${breastmilkBottleMl(today)} · 奶粉 ${formulaMl(today)} ml" +
                        "　｜　左 ${mmss(breastSec(today, "left"))} · 右 ${mmss(breastSec(today, "right"))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun SummaryCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = PeachPinkDeep
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ---------------- 喂奶历史（瓶喂 / 亲喂共用，保证两个页签都能改和删） ----------------

@Composable
private fun FeedingHistorySection(viewModel: RecordViewModel, onlyPump: Boolean = false) {
    val feedings by viewModel.feedings.collectAsState()
    var editing by remember { mutableStateOf<Feeding?>(null) }
    // 挤奶单独一处展示，不能混进「喂奶」列表里
    val shown = remember(feedings, onlyPump) {
        feedings.filter { if (onlyPump) it.type == "pump" else it.type != "pump" }
    }

    Column {
        SectionTitle(if (onlyPump) "最近挤奶记录" else "最近喂奶记录")
        if (shown.isEmpty()) EmptyHint(if (onlyPump) "还没有挤奶记录" else "还没有喂奶记录")
        shown.take(20).forEach { f ->
            val ongoingFlag = f.isOngoing()
            val left = f.leftDurationSec ?: 0
            val right = f.rightDurationSec ?: 0
            // 补记 / 计时 / 修改三种来源都要能算出时长：只排除了挤奶（挤奶没有时长概念）
            val dur = if (f.type == "pump") 0 else f.displayDurationSec()
            val isBreast = f.type == "left" || f.type == "right" || f.type == "breast"
            val typeLabel = when {
                isBreast -> "亲喂"
                f.type == "pump" -> "挤奶"
                f.type == "mixed" -> "混合"
                else -> "瓶喂"
            }
            RecordCard(
                title = buildString {
                    append(typeLabel)
                    if (f.amountMl != null && f.amountMl > 0) append(" ${f.amountMl} ml")
                    if (ongoingFlag) {
                        append("（进行中）")
                    } else if (dur > 0) {
                        append(" · ${dur / 60}分${dur % 60}秒")
                    }
                },
                subtitle = buildString {
                    if (isBreast && (left > 0 || right > 0)) {
                        append("左 ${left / 60}分${left % 60}秒 · 右 ${right / 60}分${right % 60}秒\n")
                    }
                    if (ongoingFlag) {
                        append("开始于 ${fullDateTime(f.startTime)}")
                    } else if (f.endTime > f.startTime) {
                        append("${fullDateTime(f.startTime)} → ${fullDateTime(f.endTime)}")
                    } else {
                        append(fullDateTime(f.timestamp))
                    }
                },
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                onEdit = { editing = f },
                onDelete = { viewModel.deleteFeeding(f) }
            )
        }
    }

    editing?.let { f ->
        FeedRecordEditDialog(
            feeding = f,
            onDismiss = { editing = null },
            onSave = { type, milkType, amount, leftMin, rightMin, start, end ->
                viewModel.updateFeedingFull(
                    f, type, milkType, amount, leftMin, rightMin, start, end
                )
                editing = null
            }
        )
    }
}

/**
 * 修改一条喂奶记录：方式、奶种类、奶量、左右时长、开始与结束时间全部可改。
 */
@Composable
internal fun FeedRecordEditDialog(
    feeding: Feeding,
    onDismiss: () -> Unit,
    onSave: (
        type: String, milkType: String?, amountMl: Int?,
        leftMinutes: Int, rightMinutes: Int, startTime: Long, endTime: Long
    ) -> Unit
) {
    val initialType = when {
        feeding.type == "pump" -> "pump"
        feeding.type == "left" || feeding.type == "right" || feeding.type == "breast" -> "breast"
        else -> "bottle"
    }
    var type by remember(feeding.id) { mutableStateOf(initialType) }
    var milkType by remember(feeding.id) {
        mutableStateOf(if (feeding.milkType == "formula") "formula" else "breastmilk")
    }
    var amount by remember(feeding.id) { mutableStateOf((feeding.amountMl ?: 0).takeIf { it > 0 }?.toString() ?: "") }
    var leftMin by remember(feeding.id) {
        mutableStateOf(((feeding.leftDurationSec ?: 0) / 60).takeIf { it > 0 }?.toString() ?: "")
    }
    var rightMin by remember(feeding.id) {
        mutableStateOf(((feeding.rightDurationSec ?: 0) / 60).takeIf { it > 0 }?.toString() ?: "")
    }
    var start by remember(feeding.id) { mutableLongStateOf(if (feeding.startTime > 0) feeding.startTime else feeding.timestamp) }
    var end by remember(feeding.id) { mutableLongStateOf(if (feeding.endTime > 0) feeding.endTime else feeding.timestamp) }
    var hasEnd by remember(feeding.id) { mutableStateOf(feeding.endTime > feeding.startTime) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("修改喂奶记录") },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // 方式
                Text("方式", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("bottle" to "瓶喂", "breast" to "亲喂", "pump" to "挤奶")
                        .forEach { (key, label) ->
                            FilterChip(
                                selected = type == key,
                                onClick = { type = key },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                }

                // 奶种类：只有瓶喂能选奶粉
                if (type == "bottle") {
                    Spacer(Modifier.height(10.dp))
                    Text("奶的种类", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("breastmilk" to "母乳", "formula" to "奶粉")
                            .forEach { (key, label) ->
                                FilterChip(
                                    selected = milkType == key,
                                    onClick = { milkType = key },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                    )
                                )
                            }
                    }
                }

                // 奶量
                if (type == "bottle" || type == "pump") {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        label = { Text("奶量 (ml)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 亲喂的左右时长
                if (type == "breast") {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = leftMin,
                            onValueChange = { leftMin = it },
                            label = { Text("左侧(分)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = rightMin,
                            onValueChange = { rightMin = it },
                            label = { Text("右侧(分)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                TimePickerRow(value = start, onPick = { start = it }, label = "开始时间")

                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = hasEnd, onCheckedChange = { hasEnd = it })
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "记录结束时间",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                if (hasEnd) {
                    Spacer(Modifier.height(4.dp))
                    TimePickerRow(value = end, onPick = { end = it }, label = "结束时间")
                }

                // 改完时间也把时长算出来给用户看：修改后记录页显示的正是这个值
                val editDurSec = when {
                    type == "pump" -> 0
                    type == "breast" -> (leftMin.toIntOrNull() ?: 0) * 60 +
                        (rightMin.toIntOrNull() ?: 0) * 60
                    hasEnd && end > start -> ((end - start) / 1000L).toInt()
                    else -> 0
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (editDurSec > 0) {
                        "喂奶时长 ${editDurSec / 60}分${editDurSec % 60}秒"
                    } else if (type == "pump") {
                        "挤奶记录不计算喂奶时长"
                    } else {
                        "没有起止时间就不会有喂奶时长"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (editDurSec > 0) PeachPinkDeep
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        type,
                        if (type == "bottle") milkType else null,
                        amount.toIntOrNull(),
                        leftMin.toIntOrNull() ?: 0,
                        rightMin.toIntOrNull() ?: 0,
                        start,
                        if (hasEnd) end else 0L
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = PeachPink)
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

// ---------------- 挤奶（吸奶器挤出母乳） ----------------

@Composable
private fun PumpSection(viewModel: RecordViewModel) {
    val context = LocalContext.current
    var amountText by remember { mutableStateOf("") }
    var at by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // 本页也要能看到今天的累计，不用退回首页去查
    val allFeedings by viewModel.feedings.collectAsState()
    val todayPumpMl = remember(allFeedings) {
        val dayStart = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        allFeedings.filter { it.type == "pump" && it.timestamp >= dayStart }
            .sumOf { it.amountMl ?: 0 }
    }
    val todayPumpCount = remember(allFeedings) {
        val dayStart = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        allFeedings.count { it.type == "pump" && it.timestamp >= dayStart }
    }

    Column {
        Card(
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "今日挤奶",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "$todayPumpMl ml",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFB4639C)
                    )
                }
                Text(
                    "$todayPumpCount 次",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text(
                    "记录挤奶量",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "吸奶器挤出的母乳单独记一笔，和瓶喂、亲喂分开统计",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("挤奶量 (ml)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                TimePickerRow(value = at, onPick = { at = it })
                Spacer(Modifier.height(12.dp))
                PrimaryButton("保存挤奶记录") {
                    val ml = amountText.toIntOrNull()
                    if (ml == null || ml <= 0) {
                        Toast.makeText(context, "请输入有效挤奶量", Toast.LENGTH_SHORT).show()
                    } else {
                        viewModel.savePump(ml, at)
                        amountText = ""
                        at = System.currentTimeMillis()
                    }
                }
            }
        }
    }
}

// ---------------- 亲喂（左/右侧计时） ----------------

@Composable
private fun BreastSection(viewModel: RecordViewModel) {
    val context = LocalContext.current
    var leftText by remember { mutableStateOf("") }
    var rightText by remember { mutableStateOf("") }
    var at by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val rawOngoing by viewModel.ongoingFeeding.collectAsState()
    // 只看亲喂的进行中记录
    val ongoing = rawOngoing?.takeIf { it.type == "left" || it.type == "right" }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(ongoing?.id) {
        while (ongoing != null) {
            now = System.currentTimeMillis()
            delay(1000L)
        }
    }

    // 左右侧轮换提示：妈妈最常问「这次该喂哪边」。
    // 注意补记时两侧一起填会存成 type="breast"，此时没有明确的「最后一侧」，
    // 这种情况只提示上次两侧都喂过，不瞎猜。
    val allFeedings by viewModel.feedings.collectAsState()
    val lastBreast = remember(allFeedings) {
        allFeedings
            .filter { it.type == "left" || it.type == "right" || it.type == "breast" }
            .filter { !it.isOngoing() }
            .maxByOrNull { it.timestamp }
    }
    val lastSideText = remember(lastBreast) {
        when (lastBreast?.type) {
            "left" -> "左侧"
            "right" -> "右侧"
            "breast" -> {
                val l = lastBreast?.leftDurationSec ?: 0
                val r = lastBreast?.rightDurationSec ?: 0
                when {
                    l > 0 && r > 0 -> "两侧"
                    l > 0 -> "左侧"
                    r > 0 -> "右侧"
                    else -> null
                }
            }
            else -> null
        }
    }
    val nextSideText = when (lastSideText) {
        "左侧" -> "右侧"
        "右侧" -> "左侧"
        else -> null
    }

    Column {
        if (lastSideText != null) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                )
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.SwapHoriz,
                        contentDescription = null,
                        tint = PeachPinkDeep,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (nextSideText != null) "上次喂的是$lastSideText，这次可以试试$nextSideText"
                        else "上次两侧都喂了，这次可以先喂上次结束的那一侧",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text("亲喂计时", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "点开始后可在左/右侧间切换，结束时自动累计。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))

                if (ongoing == null) {
                    Button(
                        onClick = { viewModel.startFeeding("left") },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PeachPink)
                    ) {
                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("开始亲喂（左侧）", fontWeight = FontWeight.Bold)
                    }
                } else {
                    val cur = ongoing!!
                    val leftSec = cur.secondsFor("left", now)
                    val rightSec = cur.secondsFor("right", now)
                    Text(
                        "正在亲喂 · 当前 ${if (cur.type == "right") "右侧" else "左侧"}",
                        style = MaterialTheme.typography.labelLarge,
                        color = PeachPinkDeep,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(10.dp))
                    // 左右各一块独立计时牌：点哪块就切到哪侧
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SideTimerCard(
                            label = "左侧",
                            seconds = leftSec,
                            active = cur.type == "left",
                            modifier = Modifier.weight(1f)
                        ) { viewModel.switchFeedingSide("left") }
                        SideTimerCard(
                            label = "右侧",
                            seconds = rightSec,
                            active = cur.type == "right",
                            modifier = Modifier.weight(1f)
                        ) { viewModel.switchFeedingSide("right") }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "合计 ${fmtSec(leftSec + rightSec)} · 开始于 ${hm(cur.startTime)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            viewModel.finishFeeding(null)
                            vibrateOnce(context)
                        },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PeachPinkDeep)
                    ) {
                        Icon(Icons.Default.Stop, null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("结束亲喂", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        SectionTitle("补记之前的记录")
        Row(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = leftText,
                onValueChange = { leftText = it },
                label = { Text("左侧(分)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            OutlinedTextField(
                value = rightText,
                onValueChange = { rightText = it },
                label = { Text("右侧(分)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(10.dp))
        TimePickerRow(value = at, onPick = { at = it })
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = {
                val l = leftText.toIntOrNull() ?: 0
                val r = rightText.toIntOrNull() ?: 0
                if (l <= 0 && r <= 0) {
                    Toast.makeText(context, "请输入喂奶时长", Toast.LENGTH_SHORT).show()
                } else {
                    viewModel.saveBreastFeeding(l, r, at)
                    leftText = ""
                    rightText = ""
                    at = System.currentTimeMillis()
                    Toast.makeText(context, "已补记", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp)
        ) { Text("保存这一笔") }
    }
}

// ---------------- 睡眠（两段式） ----------------

@Composable
private fun SleepSection(viewModel: RecordViewModel) {
    val sleepContext = LocalContext.current
    var sleepType by remember { mutableStateOf(SLEEP_TYPES.first()) }
    val sleeps by viewModel.sleeps.collectAsState()
    val ongoing by viewModel.ongoingSleep.collectAsState()

    // 进行中睡眠的实时计时
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(ongoing?.id) {
        while (ongoing != null) {
            now = System.currentTimeMillis()
            delay(1000L)
        }
    }

    var editing by remember { mutableStateOf<SleepRecord?>(null) }

    Column {
        // 今日睡眠 / 清醒 汇总：
        // 清醒时长 = 今天已过去的时长 - 今天累计睡眠时长（进行中的睡眠也计入）
        val dayStart = remember {
            java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }.timeInMillis
        }
        val sleepMillisToday = sleeps
            .filter { it.timestamp >= dayStart }
            .sumOf { (it.durationMinutes.toLong() * 60_000L) }
        val ongoingMillis = ongoing?.let {
            if (it.startTime > 0L) (now - it.startTime).coerceAtLeast(0L) else 0L
        } ?: 0L
        val totalSleepMillis = sleepMillisToday + ongoingMillis
        val elapsedToday = (now - dayStart).coerceAtLeast(0L)
        val awakeMillis = (elapsedToday - totalSleepMillis).coerceAtLeast(0L)

        fun hm(ms: Long): String {
            val totalMin = ms / 60_000L
            return "${totalMin / 60}小时${totalMin % 60}分"
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                SummaryCell("今日睡眠", hm(totalSleepMillis), Modifier.weight(1f))
                SummaryCell(
                    "今日清醒",
                    hm(awakeMillis),
                    Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Text(
            "点「开始入睡」记录入睡时刻，再点「已清醒」结束。也可手动修改类型。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SLEEP_TYPES.forEach { t ->
                FilterChip(
                    selected = sleepType == t,
                    onClick = { sleepType = t },
                    label = { Text(t, style = MaterialTheme.typography.labelMedium) }
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        if (ongoing == null) {
            PrimaryButton("开始入睡（$sleepType）") {
                viewModel.startSleep(sleepType)
            }
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = PeachPinkLight)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Text(
                        "正在${ongoing!!.note ?: "睡眠"}中",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = PeachPinkDeep
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "入睡 ${fullDateTime(ongoing!!.startTime)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            viewModel.finishSleep()
                            vibrateOnce(sleepContext)
                        },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PeachPinkDeep)
                    ) { Text("已清醒，结束记录", fontWeight = FontWeight.Bold) }
                }
            }
        }

        SectionTitle("最近睡眠记录")
        if (sleeps.isEmpty()) EmptyHint("还没有睡眠记录")
        sleeps.take(20).forEach { s ->
            val type = s.note ?: "睡眠"
            val ongoingFlag = s.isOngoing()
            RecordCard(
                title = if (ongoingFlag) "$type（进行中）" else "$type ${s.durationMinutes} 分钟",
                subtitle = if (ongoingFlag) {
                    "入睡 ${fullDateTime(s.startTime)}"
                } else {
                    "${fullDateTime(s.startTime)} → ${fullDateTime(s.endTime)}"
                },
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                onEdit = { editing = s },
                onDelete = { viewModel.deleteSleep(s) }
            )
        }
    }

    editing?.let { s ->
        var start by remember(s.id) { mutableLongStateOf(if (s.startTime > 0) s.startTime else s.timestamp) }
        var end by remember(s.id) { mutableLongStateOf(s.endTime) }
        var type by remember(s.id) { mutableStateOf(s.note ?: "小睡") }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("修改睡眠记录") },
            text = {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SLEEP_TYPES.forEach { t ->
                            FilterChip(
                                selected = type == t,
                                onClick = { type = t },
                                label = { Text(t, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    TimePickerRow(value = start, onPick = { start = it }, label = "入睡时间")
                    Spacer(Modifier.height(8.dp))
                    TimePickerRow(value = if (end > 0) end else start, onPick = { end = it }, label = "清醒时间")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateSleep(s, start, if (end > 0) end else start, type)
                        editing = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PeachPink)
                ) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("取消") } }
        )
    }
}

// ---------------- 便便 ----------------

@Composable
private fun DiaperSection(viewModel: RecordViewModel) {
    val context = LocalContext.current
    var type by remember { mutableStateOf(DIAPER_TYPES[1]) }
    var consistency by remember { mutableStateOf(DIAPER_CONSISTENCY[1]) }
    var color by remember { mutableStateOf(DIAPER_COLOR.first()) }
    var at by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var photoPath by remember { mutableStateOf<String?>(null) }
    val diapers by viewModel.diapers.collectAsState()
    var editing by remember { mutableStateOf<DiaperRecord?>(null) }

    // 给大便拍照：直接调用系统相机
    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val file = com.example.xiaoouou.util.CameraHelper.resolvePhotoResult()
        if (file != null) {
            photoPath = file.absolutePath
            Toast.makeText(context, "照片已保存到本地", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "未获取到照片", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val built = com.example.xiaoouou.util.CameraHelper.buildPhotoIntent(context)
            if (built != null) photoLauncher.launch(built.first)
        } else {
            Toast.makeText(context, "未获得相机权限", Toast.LENGTH_SHORT).show()
        }
    }

    Column {
        Text("类型", style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DIAPER_TYPES.forEach { t ->
                FilterChip(
                    selected = type == t,
                    onClick = { type = t },
                    label = { Text(t, style = MaterialTheme.typography.labelMedium) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("性状", style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DIAPER_CONSISTENCY.forEach { c ->
                FilterChip(
                    selected = consistency == c,
                    onClick = { consistency = c },
                    label = { Text(c, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("颜色", style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DIAPER_COLOR.forEach { c ->
                FilterChip(
                    selected = color == c,
                    onClick = { color = c },
                    label = { Text(c, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        TimePickerRow(value = at, onPick = { at = it })

        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = {
                    val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                        context, android.Manifest.permission.CAMERA
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        val built = com.example.xiaoouou.util.CameraHelper.buildPhotoIntent(context)
                        if (built != null) photoLauncher.launch(built.first)
                    } else {
                        cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
                    }
                },
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.PhotoCamera, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (photoPath == null) "给便便拍张照" else "重新拍摄")
            }
            if (photoPath != null) {
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = { photoPath = null }) { Text("移除照片") }
            }
        }
        if (photoPath != null) {
            Spacer(Modifier.height(8.dp))
            coil.compose.AsyncImage(
                model = java.io.File(photoPath!!),
                contentDescription = "便便照片",
                modifier = Modifier
                    .size(120.dp)
                    .clip(RoundedCornerShape(12.dp)),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop
            )
        }

        Spacer(Modifier.height(12.dp))
        PrimaryButton("保存记录") {
            viewModel.saveDiaper(type, color, null, consistency, at, photoPath)
            at = System.currentTimeMillis()
            photoPath = null
            Toast.makeText(context, "已保存", Toast.LENGTH_SHORT).show()
        }

        SectionTitle("最近便便记录")
        if (diapers.isEmpty()) EmptyHint("还没有便便记录")
        diapers.take(20).forEach { d ->
            RecordCard(
                title = "${d.type}${d.stoolColor?.let { " · $it" } ?: ""}",
                subtitle = "${fullDateTime(d.timestamp)}${d.stoolConsistency?.let { " · $it" } ?: ""}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                onEdit = { editing = d },
                onDelete = { viewModel.deleteDiaper(d) }
            )
        }
    }

    editing?.let { d ->
        var t by remember(d.id) { mutableStateOf(d.type) }
        var cons by remember(d.id) { mutableStateOf(d.stoolConsistency ?: DIAPER_CONSISTENCY[1]) }
        var col by remember(d.id) { mutableStateOf(d.stoolColor ?: DIAPER_COLOR.first()) }
        var time by remember(d.id) { mutableLongStateOf(d.timestamp) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("修改便便记录") },
            text = {
                Column {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DIAPER_TYPES.forEach { x ->
                            FilterChip(
                                selected = t == x,
                                onClick = { t = x },
                                label = { Text(x, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DIAPER_CONSISTENCY.forEach { x ->
                            FilterChip(
                                selected = cons == x,
                                onClick = { cons = x },
                                label = { Text(x, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DIAPER_COLOR.forEach { x ->
                            FilterChip(
                                selected = col == x,
                                onClick = { col = x },
                                label = { Text(x, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    TimePickerRow(value = time, onPick = { time = it })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateDiaper(d, t, col, d.stoolAmount, cons, time)
                        editing = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PeachPink)
                ) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("取消") } }
        )
    }
}

// ---------------- 成长 / 健康 ----------------

@Composable
private fun GrowthSection(viewModel: RecordViewModel) {
    val context = LocalContext.current
    var weightText by remember { mutableStateOf("") }
    var heightText by remember { mutableStateOf("") }
    var at by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val records by viewModel.weights.collectAsState()
    var editing by remember { mutableStateOf<Weight?>(null) }

    Column {
        Row(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = weightText,
                onValueChange = { weightText = it },
                label = { Text("体重 (kg)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            OutlinedTextField(
                value = heightText,
                onValueChange = { heightText = it },
                label = { Text("身高 (cm)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(10.dp))
        TimePickerRow(value = at, onPick = { at = it })
        Spacer(Modifier.height(12.dp))
        PrimaryButton("保存记录") {
            val kg = weightText.toFloatOrNull()
            if (kg == null || kg <= 0f) {
                Toast.makeText(context, "请输入有效体重", Toast.LENGTH_SHORT).show()
            } else {
                val cm = heightText.toFloatOrNull()
                viewModel.saveWeight(kg, if (cm != null && cm > 0f) cm else null, at)
                weightText = ""
                heightText = ""
                at = System.currentTimeMillis()
                Toast.makeText(context, "已保存", Toast.LENGTH_SHORT).show()
            }
        }

        SectionTitle("最近成长记录")
        if (records.isEmpty()) EmptyHint("还没有成长记录")
        records.take(20).forEach { w ->
            val height = w.heightCm
            RecordCard(
                title = buildString {
                    append("体重 ${w.weightKg} kg")
                    if (height != null && height > 0f) append(" · 身高 ${height} cm")
                },
                subtitle = fullDateTime(w.timestamp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                onEdit = { editing = w },
                onDelete = { viewModel.deleteWeight(w) }
            )
        }
    }

    editing?.let { w ->
        var kg by remember(w.id) { mutableStateOf(w.weightKg.toString()) }
        var cm by remember(w.id) { mutableStateOf(w.heightCm?.toString() ?: "") }
        var time by remember(w.id) { mutableLongStateOf(w.timestamp) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("修改成长记录") },
            text = {
                Column {
                    Row(Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = kg,
                            onValueChange = { kg = it },
                            label = { Text("体重 (kg)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(10.dp))
                        OutlinedTextField(
                            value = cm,
                            onValueChange = { cm = it },
                            label = { Text("身高 (cm)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    TimePickerRow(value = time, onPick = { time = it })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val newKg = kg.toFloatOrNull()
                        if (newKg == null || newKg <= 0f) {
                            Toast.makeText(context, "请输入有效体重", Toast.LENGTH_SHORT).show()
                        } else {
                            val newCm = cm.toFloatOrNull()
                            viewModel.updateWeight(
                                w,
                                newKg,
                                if (newCm != null && newCm > 0f) newCm else null,
                                time
                            )
                            editing = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PeachPink)
                ) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("取消") } }
        )
    }
}

@Composable
private fun HealthSection(viewModel: RecordViewModel) {
    val context = LocalContext.current
    var tempText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var at by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val records by viewModel.healthRecords.collectAsState()
    var editing by remember { mutableStateOf<HealthRecord?>(null) }

    Column {
        Text(MEDICAL_NOTICE, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = tempText,
            onValueChange = { tempText = it },
            label = { Text("体温 (°C)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = noteText,
            onValueChange = { noteText = it },
            label = { Text("用药备注") },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        TimePickerRow(value = at, onPick = { at = it })
        Spacer(Modifier.height(12.dp))
        PrimaryButton("保存记录") {
            val temp = tempText.toFloatOrNull()
            when {
                temp != null && temp > 0f -> {
                    viewModel.saveTemperature(temp, at)
                    tempText = ""
                    at = System.currentTimeMillis()
                    Toast.makeText(context, "体温已保存", Toast.LENGTH_SHORT).show()
                }
                noteText.trim().isNotEmpty() -> {
                    viewModel.saveMedicine(noteText.trim(), at)
                    noteText = ""
                    at = System.currentTimeMillis()
                    Toast.makeText(context, "用药已保存", Toast.LENGTH_SHORT).show()
                }
                else -> Toast.makeText(context, "请输入体温或用药备注", Toast.LENGTH_SHORT).show()
            }
        }

        SectionTitle("最近健康记录")
        if (records.isEmpty()) EmptyHint("还没有健康记录")
        records.take(20).forEach { r ->
            RecordCard(
                title = if (r.type == "temp") "体温 ${r.value} °C" else "用药 ${r.note ?: ""}",
                subtitle = fullDateTime(r.timestamp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                onEdit = { editing = r },
                onDelete = { viewModel.deleteHealth(r) }
            )
        }
    }

    editing?.let { r ->
        var temp by remember(r.id) { mutableStateOf(if (r.type == "temp") r.value.toString() else "") }
        var note by remember(r.id) { mutableStateOf(r.note ?: "") }
        var time by remember(r.id) { mutableLongStateOf(r.timestamp) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (r.type == "temp") "修改体温记录" else "修改用药记录") },
            text = {
                Column {
                    if (r.type == "temp") {
                        OutlinedTextField(
                            value = temp,
                            onValueChange = { temp = it },
                            label = { Text("体温 (°C)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            label = { Text("用药备注") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    TimePickerRow(value = time, onPick = { time = it })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (r.type == "temp") {
                            val v = temp.toFloatOrNull()
                            if (v == null || v <= 0f) {
                                Toast.makeText(context, "请输入有效体温", Toast.LENGTH_SHORT).show()
                            } else {
                                viewModel.updateHealth(r, v, r.note, time)
                                editing = null
                            }
                        } else {
                            if (note.trim().isEmpty()) {
                                Toast.makeText(context, "请输入用药备注", Toast.LENGTH_SHORT).show()
                            } else {
                                viewModel.updateHealth(r, 0f, note, time)
                                editing = null
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PeachPink)
                ) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("取消") } }
        )
    }
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 12.dp)
    )
}
