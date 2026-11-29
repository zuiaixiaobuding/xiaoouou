package com.example.xiaoouou.ui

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BabyChangingStation
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.xiaoouou.data.entity.DiaperRecord
import com.example.xiaoouou.data.entity.Feeding
import com.example.xiaoouou.data.entity.SleepRecord
import com.example.xiaoouou.data.entity.Weight
import com.example.xiaoouou.ui.theme.CardSurface
import com.example.xiaoouou.ui.theme.PeachPink
import com.example.xiaoouou.ui.theme.PeachPinkDeep
import java.util.Calendar

/** 一个统计周期内的各项数据。 */
data class BucketStats(
    val feedingCount: Int = 0,
    val bottleMl: Int = 0,
    val pumpMl: Int = 0,
    val breastSeconds: Int = 0,
    val sleepMinutes: Int = 0,
    val sleepCount: Int = 0,
    val diaperCount: Int = 0,
    val stoolCount: Int = 0,
    val latestWeight: Float? = null,
    val latestHeight: Float? = null
)

/** 把时间轴按时间范围聚合成统计。 */
fun aggregate(timeline: List<HistoryItem>, from: Long, to: Long): BucketStats {
    val inRange = timeline.filter { it.timestamp in from..to }
    var feedingCount = 0
    var bottleMl = 0
    var pumpMl = 0
    var breastSeconds = 0
    var sleepMinutes = 0
    var sleepCount = 0
    var diaperCount = 0
    var stoolCount = 0

    inRange.forEach { item ->
        when (val s = item.source) {
            is Feeding -> {
                feedingCount++
                when {
                    s.type == "pump" -> pumpMl += s.amountMl ?: 0
                    s.type == "left" || s.type == "right" || s.type == "breast" ->
                        breastSeconds += (s.leftDurationSec ?: 0) + (s.rightDurationSec ?: 0)
                    else -> bottleMl += s.amountMl ?: 0
                }
            }
            is SleepRecord -> {
                sleepCount++
                sleepMinutes += s.durationMinutes
            }
            is DiaperRecord -> {
                diaperCount++
                if (s.type == "便便" || s.type == "混合") stoolCount++
            }
            else -> Unit
        }
    }

    val weightItems = inRange.mapNotNull { it.source as? Weight }
    val fallbackWeights = timeline.mapNotNull { it.source as? Weight }
    val latest = (weightItems + fallbackWeights).sortedByDescending { it.timestamp }.firstOrNull()

    return BucketStats(
        feedingCount = feedingCount,
        bottleMl = bottleMl,
        pumpMl = pumpMl,
        breastSeconds = breastSeconds,
        sleepMinutes = sleepMinutes,
        sleepCount = sleepCount,
        diaperCount = diaperCount,
        stoolCount = stoolCount,
        latestWeight = latest?.weightKg,
        latestHeight = latest?.heightCm
    )
}

fun startOfDay(offsetDays: Int = 0): Long {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, offsetDays)
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

/** 本周一 00:00；offsetWeeks=-1 表示上周一。 */
fun startOfWeek(offsetWeeks: Int = 0): Long {
    val cal = Calendar.getInstance()
    cal.add(Calendar.WEEK_OF_YEAR, offsetWeeks)
    val dow = cal.get(Calendar.DAY_OF_WEEK)
    val shift = if (dow == Calendar.SUNDAY) -6 else Calendar.MONDAY - dow
    cal.add(Calendar.DAY_OF_YEAR, shift)
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

fun startOfMonth(): Long {
    val cal = Calendar.getInstance()
    cal.set(Calendar.DAY_OF_MONTH, 1)
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

private fun hm(minutes: Int) = "${minutes / 60}小时${minutes % 60}分"

private fun duration(seconds: Int) = "${seconds / 60}分${seconds % 60}秒"

@Composable
private fun StatRow(
    icon: ImageVector,
    label: String,
    today: String,
    week: String,
    month: String
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(30.dp).clip(CircleShape).background(Color(0xFFFDE7EF)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = PeachPinkDeep, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.width(52.dp)
        )
        Text(
            today,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = PeachPinkDeep,
            modifier = Modifier.weight(1f)
        )
        Text(
            week,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.weight(1f)
        )
        Text(
            month,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}

/** 汇总：今日 / 本周 / 本月 三列对比。 */
@Composable
fun SummaryTab(timeline: List<HistoryItem>) {
    val now = System.currentTimeMillis()
    val today = aggregate(timeline, startOfDay(), now)
    val week = aggregate(timeline, startOfWeek(), now)
    val month = aggregate(timeline, startOfMonth(), now)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Card(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        "指标",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.width(92.dp)
                    )
                    Text(
                        "今日",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "本周",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "本月",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(4.dp))

                StatRow(
                    Icons.Default.LocalDrink, "瓶喂",
                    "${today.bottleMl} ml", "${week.bottleMl} ml", "${month.bottleMl} ml"
                )
                StatRow(
                    Icons.Default.Favorite, "亲喂",
                    duration(today.breastSeconds),
                    duration(week.breastSeconds),
                    duration(month.breastSeconds)
                )
                StatRow(
                    Icons.Default.WaterDrop, "挤奶",
                    "${today.pumpMl} ml", "${week.pumpMl} ml", "${month.pumpMl} ml"
                )
                StatRow(
                    Icons.Default.Bedtime, "睡眠",
                    hm(today.sleepMinutes), hm(week.sleepMinutes), hm(month.sleepMinutes)
                )
                StatRow(
                    Icons.Default.BabyChangingStation, "尿布",
                    "${today.diaperCount} 次",
                    "${week.diaperCount} 次",
                    "${month.diaperCount} 次"
                )
                StatRow(
                    Icons.Default.BabyChangingStation, "大便",
                    "${today.stoolCount} 次",
                    "${week.stoolCount} 次",
                    "${month.stoolCount} 次"
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            "统计按本地时间 0 点切分，本周以周一为起点。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun WeekCompareRow(
    label: String,
    lastWeek: String,
    thisWeek: String,
    deltaText: String,
    deltaColor: Color
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(56.dp))
        Text(
            lastWeek,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            thisWeek,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        Text(
            deltaText,
            style = MaterialTheme.typography.labelSmall,
            color = deltaColor,
            modifier = Modifier.width(70.dp)
        )
    }
}

/** 周报：上周 vs 本周，逐项给出变化。 */
@Composable
fun WeeklyReportTab(timeline: List<HistoryItem>) {
    val now = System.currentTimeMillis()
    val thisWeekStart = startOfWeek()
    val lastWeekStart = startOfWeek(-1)
    val lastWeekEnd = thisWeekStart - 1

    val thisWeek = aggregate(timeline, thisWeekStart, now)
    val lastWeek = aggregate(timeline, lastWeekStart, lastWeekEnd)

    @Composable
    fun delta(current: Int, previous: Int, unit: String): Pair<String, Color> {
        val neutral = MaterialTheme.colorScheme.onSurfaceVariant
        if (previous == 0 && current == 0) return "—" to neutral
        if (previous == 0) return "+$current$unit" to Color(0xFF3F9A5F)
        val diff = current - previous
        if (diff == 0) return "持平" to neutral
        val pct = (diff.toFloat() / previous * 100).toInt()
        val text = if (diff > 0) "↑$pct%" else "↓${-pct}%"
        return text to if (diff > 0) Color(0xFF3F9A5F) else Color(0xFFC0554F)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Card(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Text(
                    "本周 vs 上周",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "本周从周一 0 点开始统计",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                Row(Modifier.fillMaxWidth()) {
                    Text(
                        "指标",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.width(56.dp)
                    )
                    Text(
                        "上周",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "本周",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "周变化",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.width(70.dp)
                    )
                }

                val feed = delta(thisWeek.feedingCount, lastWeek.feedingCount, " 次")
                WeekCompareRow(
                    "喂奶",
                    "${lastWeek.feedingCount} 次",
                    "${thisWeek.feedingCount} 次",
                    feed.first, feed.second
                )

                val ml = delta(thisWeek.bottleMl, lastWeek.bottleMl, " ml")
                WeekCompareRow(
                    "瓶喂量",
                    "${lastWeek.bottleMl} ml",
                    "${thisWeek.bottleMl} ml",
                    ml.first, ml.second
                )

                val pump = delta(thisWeek.pumpMl, lastWeek.pumpMl, " ml")
                WeekCompareRow(
                    "挤奶量",
                    "${lastWeek.pumpMl} ml",
                    "${thisWeek.pumpMl} ml",
                    pump.first, pump.second
                )

                val breast = delta(thisWeek.breastSeconds / 60, lastWeek.breastSeconds / 60, " 分")
                WeekCompareRow(
                    "亲喂时长",
                    duration(lastWeek.breastSeconds),
                    duration(thisWeek.breastSeconds),
                    breast.first, breast.second
                )

                val sleep = delta(thisWeek.sleepMinutes, lastWeek.sleepMinutes, " 分")
                WeekCompareRow(
                    "睡眠",
                    hm(lastWeek.sleepMinutes),
                    hm(thisWeek.sleepMinutes),
                    sleep.first, sleep.second
                )

                val diaper = delta(thisWeek.diaperCount, lastWeek.diaperCount, " 次")
                WeekCompareRow(
                    "尿布",
                    "${lastWeek.diaperCount} 次",
                    "${thisWeek.diaperCount} 次",
                    diaper.first, diaper.second
                )

                val stool = delta(thisWeek.stoolCount, lastWeek.stoolCount, " 次")
                WeekCompareRow(
                    "大便",
                    "${lastWeek.stoolCount} 次",
                    "${thisWeek.stoolCount} 次",
                    stool.first, stool.second
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            "周对比只反映记录量的变化，不能作为健康判断依据；宝宝状态有异常请咨询医生。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
    }
}

/** 顶部五个标签。 */
enum class HistoryTab(val label: String) {
    DETAIL("明细"),
    TREND("趋势"),
    SUMMARY("汇总"),
    WEEKLY("周报"),
    GROWTH("生长")
}

@Composable
fun HistoryTabRow(selected: HistoryTab, onSelect: (HistoryTab) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        HistoryTab.entries.forEach { tab ->
            val isSelected = tab == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (isSelected) PeachPink else CardSurface)
                    .clickable { onSelect(tab) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    tab.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
