package com.example.xiaoouou.ui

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BabyChangingStation
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.xiaoouou.data.entity.DiaperRecord
import com.example.xiaoouou.data.entity.Feeding
import com.example.xiaoouou.data.entity.SleepRecord
import com.example.xiaoouou.data.entity.Weight
import com.example.xiaoouou.ui.theme.CardSurface
import com.example.xiaoouou.ui.theme.PeachPink
import com.example.xiaoouou.ui.theme.PeachPinkDeep
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun kindStyle(kind: HistoryKind): Triple<ImageVector, Color, Color> = when (kind) {
    HistoryKind.FEEDING -> Triple(Icons.Default.LocalDrink, Color(0xFFFDE7EF), Color(0xFFE8557E))
    HistoryKind.SLEEP -> Triple(Icons.Default.Bedtime, Color(0xFFE3F3E8), Color(0xFF3F9A5F))
    HistoryKind.DIAPER -> Triple(Icons.Default.BabyChangingStation, Color(0xFFFFF2DC), Color(0xFFC98A22))
    HistoryKind.GROWTH -> Triple(Icons.Default.MonitorWeight, Color(0xFFE7EEFC), Color(0xFF4A72C4))
}

/** 顶部右上角可切换的图表指标。 */
private enum class ChartMetric(val label: String, val unit: String) {
    COUNT("喂奶次数", "次"),
    ML("奶量", "ml"),
    SLEEP("睡眠", "分"),
    WEIGHT("体重", "kg"),
    HEIGHT("身高", "cm")
}

/** 图表中的一根柱子。 */
private data class ChartBar(val label: String, val value: Float)

@Composable
fun HistoryScreen(viewModel: HistoryViewModel, recordViewModel: RecordViewModel? = null) {
    val timeline by viewModel.timeline.collectAsState()
    var pendingDelete by remember { mutableStateOf<HistoryItem?>(null) }
    // 点一条记录直接改：喂奶 / 睡眠 / 便便 / 成长各自复用记录页的字段
    var editing by remember { mutableStateOf<HistoryItem?>(null) }
    var metric by remember { mutableStateOf(ChartMetric.COUNT) }
    var tab by remember { mutableStateOf(HistoryTab.DETAIL) }
    // 让「几分钟前」自己走动；从后台/桌面回来也会立刻刷新
    val now = com.example.xiaoouou.ui.util.rememberNowTicker()

    val grouped = remember(timeline) {
        // 按「结束时刻」分组，和每条记录的「多久之前」保持同一口径
        timeline.groupBy { dayKey(it.endAt) }
    }
    val bars = remember(timeline, metric) { buildBars(timeline, metric) }

    Column(modifier = Modifier.fillMaxSize()) {
        // ---------- 顶部标题 ----------
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "时间轴",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = PeachPinkDeep
                )
                Text(
                    if (timeline.isEmpty()) "还没有任何记录" else "共 ${timeline.size} 条 · 点一条可修改",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (tab == HistoryTab.TREND) {
                MetricSelector(current = metric, onSelect = { metric = it })
            }
        }

        // ---------- 五个标签 ----------
        HistoryTabRow(selected = tab, onSelect = { tab = it })

        when (tab) {
            HistoryTab.TREND -> {
                Column(Modifier.fillMaxSize()) {
                    ChartCard(metric = metric, bars = bars)
                    RecentTrendStats(timeline = timeline, metric = metric)
                    Spacer(Modifier.height(24.dp))
                }
            }
            HistoryTab.SUMMARY -> SummaryTab(timeline)
            HistoryTab.WEEKLY -> WeeklyReportTab(timeline)
            HistoryTab.GROWTH -> {
                val weights by viewModel.weights.collectAsState()
                val child by viewModel.child.collectAsState()
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                ) {
                    Spacer(Modifier.height(8.dp))
                    GrowthChartCard(weights = weights, birthDate = child?.birthDate)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "记录体重/身高时填了数值，这里才会出现数据点。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(24.dp))
                }
            }
            HistoryTab.DETAIL -> DetailList(
                timeline = timeline,
                grouped = grouped,
                now = now,
                onDelete = { pendingDelete = it },
                onEdit = { editing = it }
            )
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除这条记录？") },
            text = { Text("${target.title} · ${target.description}\n删除后无法恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(target)
                    pendingDelete = null
                }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            }
        )
    }

    // 点记录直接改：字段和记录页完全一致，改完时间轴/首页立即刷新
    val recordVm = recordViewModel
    val target = editing
    if (recordVm != null && target != null) {
        when (val src = target.source) {
            is Feeding -> FeedRecordEditDialog(
                feeding = src,
                onDismiss = { editing = null },
                onSave = { type, milkType, amount, leftMin, rightMin, start, end ->
                    recordVm.updateFeedingFull(
                        src, type, milkType, amount, leftMin, rightMin, start, end
                    )
                    editing = null
                }
            )

            is SleepRecord -> SleepRecordEditDialog(
                record = src,
                onDismiss = { editing = null },
                onSave = { start, end, type ->
                    // 结束时间必须晚于开始，否则会被当成「还在睡」
                    val safeEnd = if (end > start) end else start + 60_000L
                    recordVm.updateSleep(src, start, safeEnd, type)
                    editing = null
                }
            )

            is DiaperRecord -> DiaperRecordEditDialog(
                record = src,
                onDismiss = { editing = null },
                onSave = { type, color, consistency, at ->
                    recordVm.updateDiaper(src, type, color, src.stoolAmount, consistency, at)
                    editing = null
                }
            )

            is Weight -> GrowthRecordEditDialog(
                record = src,
                onDismiss = { editing = null },
                onSave = { kg, height, at ->
                    recordVm.updateWeight(src, kg, height, at)
                    editing = null
                }
            )

            else -> Unit
        }
    }
}

/** 明细列表（原来历史页的主体）。 */
@Composable
private fun DetailList(
    timeline: List<HistoryItem>,
    grouped: Map<String, List<HistoryItem>>,
    now: Long,
    onDelete: (HistoryItem) -> Unit,
    onEdit: (HistoryItem) -> Unit = {}
) {
    if (timeline.isEmpty()) {
        Box(
            Modifier.fillMaxWidth().padding(top = 40.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "去「记录」页添加第一条吧",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        // 每天一条吃奶小结，先算好再渲染
        val summaries = remember(grouped) {
            grouped.mapValues { (_, items) -> dailyFeedingSummary(items) }
        }
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp
            )
        ) {
            grouped.forEach { (day, items) ->
                item(key = "day-$day") {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(6.dp).clip(CircleShape).background(PeachPink)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            day,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = PeachPinkDeep
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${items.size} 条",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                // 每日小结放在当天记录的最上面，一眼看到今天吃了多少
                summaries[day]?.let { summary ->
                    item(key = "day-summary-$day") {
                        DailyFeedingSummaryCard(summary)
                    }
                }
                items(items, key = { "${it.kind}-${it.id}" }) { item ->
                    HistoryRow(
                        item = item,
                        onDelete = { onDelete(item) },
                        onClick = { onEdit(item) },
                        now = now
                    )
                }            }
        }
    }
}

/** 一天的吃奶小结（挤奶不算吃奶，单独排除）。 */
private data class DailyFeedingSummary(
    val feedCount: Int,
    val totalMl: Int,
    val breastMilkCount: Int,
    val breastMilkMl: Int,
    val formulaCount: Int,
    val formulaMl: Int,
    val breastFeedCount: Int,
    /** 没标母乳/奶粉的旧记录，单独兜底 */
    val unknownCount: Int,
    val unknownMl: Int,
    /** 挤奶：单独统计，不算进「吃奶」 */
    val pumpCount: Int,
    val pumpMl: Int,
    /** 当天是否有任何一条记录填过奶量（用来决定要不要显示「瓶喂 X ml」） */
    val hasAmount: Boolean
)

private fun dailyFeedingSummary(items: List<HistoryItem>): DailyFeedingSummary? {
    val allFeeds = items.mapNotNull { it.source as? com.example.xiaoouou.data.entity.Feeding }
    val feeds = allFeeds.filter { it.type != "pump" }
    val pumps = allFeeds.filter { it.type == "pump" }
    if (feeds.isEmpty() && pumps.isEmpty()) return null

    var breastCount = 0
    var breastMl = 0
    var formulaCount = 0
    var formulaMl = 0
    var breastFeed = 0
    var unknownCount = 0
    var unknownMl = 0
    var totalMl = 0

    feeds.forEach { f ->
        val ml = f.amountMl ?: 0
        totalMl += ml
        when {
            f.type == "left" || f.type == "right" || f.type == "breast" -> breastFeed++
            f.milkType == "formula" -> {
                formulaCount++
                formulaMl += ml
            }
            f.milkType == null || f.milkType == "breastmilk" -> {
                breastCount++
                breastMl += ml
            }
            else -> {
                unknownCount++
                unknownMl += ml
            }
        }
    }
    return DailyFeedingSummary(
        feedCount = feeds.size,
        totalMl = totalMl,
        breastMilkCount = breastCount,
        breastMilkMl = breastMl,
        formulaCount = formulaCount,
        formulaMl = formulaMl,
        breastFeedCount = breastFeed,
        unknownCount = unknownCount,
        unknownMl = unknownMl,
        pumpCount = pumps.size,
        pumpMl = pumps.sumOf { it.amountMl ?: 0 },
        hasAmount = feeds.any { (it.amountMl ?: 0) > 0 }
    )
}

@Composable
private fun DailyFeedingSummaryCard(s: DailyFeedingSummary) {
    // 总计 + 其中明细：
    //   总计喂奶3次 340ml，其中母乳 2次 210ml · 配方奶 1次 130ml · 挤奶 1次 100ml
    val lineColor = Color(0xFFE07B4E)
    val segments = buildList {
        if (s.breastMilkCount > 0) add("母乳 ${s.breastMilkCount}次 ${s.breastMilkMl}ml")
        if (s.breastFeedCount > 0) add("亲喂 ${s.breastFeedCount}次")
        if (s.formulaCount > 0) add("配方奶 ${s.formulaCount}次 ${s.formulaMl}ml")
        if (s.unknownCount > 0) add("未标 ${s.unknownCount}次 ${s.unknownMl}ml")
        if (s.pumpCount > 0) add("挤奶 ${s.pumpCount}次 ${s.pumpMl}ml")
    }
    val line = buildString {
        append("总计喂奶${s.feedCount}次")
        if (s.totalMl > 0) append(" ${s.totalMl}ml")
        if (segments.isNotEmpty()) {
            append("，其中")
            append(segments.joinToString(" · "))
        }
    }

    Text(
        text = line,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(CardSurface)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = lineColor
    )
}

/** 趋势标签下的文字摘要：近 7 天总量 / 日均 / 峰值。 */
@Composable
private fun RecentTrendStats(timeline: List<HistoryItem>, metric: ChartMetric) {
    val recent = remember(timeline, metric) {
        buildBars(timeline, metric).takeLast(7)
    }
    if (recent.isEmpty()) return
    val total = recent.sumOf { it.value.toDouble() }.toFloat()
    val avg = total / recent.size
    val max = recent.maxOf { it.value }
    val min = recent.minOf { it.value }

    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(
            "近 7 天 · ${metric.label}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = PeachPinkDeep
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "合计 ${formatValue(metric, total)} · " +
                "日均 ${formatAverage(metric, avg)} · " +
                "最高 ${formatValue(metric, max)} · 最低 ${formatValue(metric, min)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** 右上角的指标切换按钮 + 下拉菜单。 */
@Composable
private fun MetricSelector(current: ChartMetric, onSelect: (ChartMetric) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }) {
            Text(
                current.label,
                style = MaterialTheme.typography.labelLarge,
                color = PeachPinkDeep,
                fontWeight = FontWeight.Bold
            )
            Icon(
                Icons.Default.ArrowDropDown,
                contentDescription = "切换图表",
                tint = PeachPinkDeep
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ChartMetric.entries.forEach { m ->
                DropdownMenuItem(
                    text = {
                        Text(
                            m.label,
                            fontWeight = if (m == current) FontWeight.Bold else FontWeight.Normal,
                            color = if (m == current) PeachPinkDeep
                            else MaterialTheme.colorScheme.onSurface
                        )
                    },
                    onClick = {
                        onSelect(m)
                        expanded = false
                    }
                )
            }
        }
    }
}

/** 图表卡片：柱状图 + 最大值/平均值说明。 */
@Composable
private fun ChartCard(metric: ChartMetric, bars: List<ChartBar>) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when (metric) {
                        ChartMetric.COUNT -> "每天喂奶次数"
                        ChartMetric.ML -> "每天奶量"
                        ChartMetric.SLEEP -> "每天睡眠时长"
                        ChartMetric.WEIGHT -> "体重变化（按记录时间）"
                        ChartMetric.HEIGHT -> "身高变化（按记录时间）"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.weight(1f))
                if (bars.isNotEmpty()) {
                    val total = bars.sumOf { it.value.toDouble() }.toFloat()
                    val max = bars.maxOf { it.value }
                    Text(
                        when (metric) {
                            ChartMetric.WEIGHT, ChartMetric.HEIGHT ->
                                "最新 ${formatValue(metric, bars.last().value)}"
                            else -> "合计 ${formatValue(metric, total)} · " +
                                "日均 ${formatAverage(metric, total / bars.size)} · " +
                                "最多 ${formatValue(metric, max)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            if (bars.isEmpty() || bars.all { it.value <= 0f }) {
                Box(
                    Modifier.fillMaxWidth().height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "这段时间还没有数据",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                BarChart(metric = metric, bars = bars)
            }
        }
    }
}

/** 简易柱状图：等宽柱子 + 顶部数值 + 底部日期。 */
@Composable
private fun BarChart(metric: ChartMetric, bars: List<ChartBar>) {
    val maxValue = bars.maxOf { it.value }.coerceAtLeast(0.0001f)
    val barAreaHeight = 110.dp

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        bars.forEach { bar ->
            val ratio = (bar.value / maxValue).coerceIn(0f, 1f)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    formatValue(metric, bar.value),
                    style = MaterialTheme.typography.labelSmall,
                    color = PeachPinkDeep,
                    maxLines = 1
                )
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .height((barAreaHeight.value * ratio).dp.coerceAtLeast(3.dp))
                        .fillMaxWidth(0.55f)
                        // 记录条数很少时柱子会过宽，限制一个上限看起来更协调
                        .widthIn(max = 46.dp)
                        .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                        .background(
                            Brush.verticalGradient(listOf(PeachPink, PeachPinkDeep))
                        )
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    bar.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

/** 日均用一位小数，避免「合计 3 次、日均 0」这种看着像出错的结果。 */
private fun formatAverage(metric: ChartMetric, v: Float): String = when (metric) {
    ChartMetric.COUNT -> String.format(Locale.CHINA, "%.1f 次", v)
    ChartMetric.ML -> String.format(Locale.CHINA, "%.0f ml", v)
    ChartMetric.SLEEP -> {
        val m = v.toInt()
        if (m >= 60) "${m / 60}h${m % 60}" else "${m}m"
    }
    ChartMetric.WEIGHT -> String.format(Locale.CHINA, "%.2f", v)
    ChartMetric.HEIGHT -> String.format(Locale.CHINA, "%.1f", v)
}

private fun formatValue(metric: ChartMetric, v: Float): String = when (metric) {
    ChartMetric.COUNT -> "${v.toInt()}"
    ChartMetric.ML -> "${v.toInt()}"
    ChartMetric.SLEEP -> {
        val m = v.toInt()
        if (m >= 60) "${m / 60}h${m % 60}" else "${m}m"
    }
    ChartMetric.WEIGHT -> String.format(Locale.CHINA, "%.1f", v)
    ChartMetric.HEIGHT -> String.format(Locale.CHINA, "%.0f", v)
}

/**
 * 构造柱状图数据。
 *
 * 次数 / 奶量 / 睡眠：按「最近 7 天」逐日汇总；
 * 体重 / 身高：记录时间不规律，改为按记录时间先后排列，直接画每条记录的值。
 */
private fun buildBars(timeline: List<HistoryItem>, metric: ChartMetric): List<ChartBar> {
    if (timeline.isEmpty()) return emptyList()

    fun dayStart(offsetDays: Int): Long {
        val c = Calendar.getInstance()
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        c.add(Calendar.DAY_OF_YEAR, offsetDays)
        return c.timeInMillis
    }

    fun labelOf(ts: Long): String =
        SimpleDateFormat("M/d", Locale.CHINA).format(Date(ts))

    return when (metric) {
        ChartMetric.COUNT, ChartMetric.ML, ChartMetric.SLEEP -> {
            (6 downTo 0).map { offset ->
                val from = dayStart(-offset)
                val to = dayStart(-offset + 1)
                val inDay = timeline.filter { it.timestamp >= from && it.timestamp < to }
                val value = when (metric) {
                    ChartMetric.COUNT -> inDay.count { it.kind == HistoryKind.FEEDING }.toFloat()
                    ChartMetric.ML -> inDay
                        .filter { it.kind == HistoryKind.FEEDING }
                        .sumOf { ((it.source as? Feeding)?.amountMl ?: 0).toDouble() }
                        .toFloat()
                    else -> inDay
                        .filter { it.kind == HistoryKind.SLEEP }
                        .sumOf { ((it.source as? SleepRecord)?.durationMinutes ?: 0).toDouble() }
                        .toFloat()
                }
                ChartBar(labelOf(from), value)
            }
        }
        ChartMetric.WEIGHT, ChartMetric.HEIGHT -> {
            val points = timeline
                .filter { it.kind == HistoryKind.GROWTH }
                .mapNotNull { item ->
                    val w = item.source as? Weight ?: return@mapNotNull null
                    val v = if (metric == ChartMetric.WEIGHT) w.weightKg
                    else w.heightCm ?: return@mapNotNull null
                    if (v <= 0f) null else item.timestamp to v
                }
                .sortedBy { it.first }
                .takeLast(8)
            points.map { (ts, v) -> ChartBar(labelOf(ts), v) }
        }
    }
}

/**
 * 「距现在多久」：
 * - 1 小时内按分钟；
 * - 1 天内按「x小时x分钟」，把分钟也写出来，别让人心算；
 * - 超过 1 天只给日期。
 */
private fun agoText(ts: Long, now: Long): String {
    val diff = (now - ts).coerceAtLeast(0L)
    val minutes = (diff / 60_000L).toInt()
    val hours = minutes / 60
    val restMin = minutes % 60
    return when {
        minutes < 1 -> "刚刚"
        hours < 1 -> "${minutes}分钟前"
        hours < 24 && restMin == 0 -> "${hours}小时前"
        hours < 24 -> "${hours}小时${restMin}分钟前"
        else -> android.text.format.DateFormat.format("M月d日 HH:mm", ts).toString()
    }
}

@Composable
private fun HistoryRow(
    item: HistoryItem,
    onDelete: () -> Unit,
    onClick: () -> Unit = {},
    now: Long = System.currentTimeMillis()
) {
    val (icon, bgColor, fgColor) = kindStyle(item.kind)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            // 整张卡可点：点开就是这条记录的编辑弹窗
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(bgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = fgColor, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(8.dp))
                    if (!item.hideClock) {
                        Text(
                            hm(item.endAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        "· ${agoText(item.endAt, now)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PeachPinkDeep
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "删除",
                    tint = PeachPinkDeep.copy(alpha = 0.7f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

private fun hm(ts: Long): String =
    SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(ts))

private fun dayKey(ts: Long): String =
    SimpleDateFormat("yyyy年MM月dd日", Locale.CHINA).format(Date(ts))
