package com.example.xiaoouou.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.xiaoouou.data.entity.Weight
import com.example.xiaoouou.ui.theme.CardSurface
import com.example.xiaoouou.ui.theme.PeachPink
import com.example.xiaoouou.ui.theme.PeachPinkDeep
import com.example.xiaoouou.ui.theme.PeachPinkLight
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

/**
 * 生长曲线。
 *
 * 参考线基于 WHO 儿童生长标准（0-24 月龄）的分月龄中位数与标准差，
 * 用正态分布近似换算出各百分位（3/10/25/50/75/90/97）。
 *
 * ⚠️ 这是「简化参考线」，不是 WHO 原始 LMS 参数的精确复现；
 * 仅用于看趋势，不能用于诊断生长迟缓，判读请交给儿科医生。
 */
private data class GrowthPoint(val month: Int, val median: Float, val sd: Float)

/** WHO 体重（kg）0-24 月龄，男女合并近似值。 */
private val WEIGHT_REFERENCE = listOf(
    GrowthPoint(0, 3.3f, 0.45f), GrowthPoint(1, 4.5f, 0.55f), GrowthPoint(2, 5.6f, 0.65f),
    GrowthPoint(3, 6.4f, 0.72f), GrowthPoint(4, 7.0f, 0.78f), GrowthPoint(5, 7.5f, 0.84f),
    GrowthPoint(6, 7.9f, 0.89f), GrowthPoint(7, 8.3f, 0.94f), GrowthPoint(8, 8.6f, 0.98f),
    GrowthPoint(9, 8.9f, 1.02f), GrowthPoint(10, 9.2f, 1.06f), GrowthPoint(11, 9.4f, 1.10f),
    GrowthPoint(12, 9.6f, 1.13f), GrowthPoint(15, 10.3f, 1.20f), GrowthPoint(18, 10.9f, 1.26f),
    GrowthPoint(21, 11.5f, 1.32f), GrowthPoint(24, 12.2f, 1.38f)
)

/** WHO 身长/身高（cm）0-24 月龄。 */
private val HEIGHT_REFERENCE = listOf(
    GrowthPoint(0, 49.9f, 1.9f), GrowthPoint(1, 54.7f, 2.0f), GrowthPoint(2, 58.4f, 2.1f),
    GrowthPoint(3, 61.4f, 2.1f), GrowthPoint(4, 63.9f, 2.2f), GrowthPoint(5, 65.9f, 2.2f),
    GrowthPoint(6, 67.6f, 2.3f), GrowthPoint(7, 69.2f, 2.3f), GrowthPoint(8, 70.6f, 2.4f),
    GrowthPoint(9, 72.0f, 2.4f), GrowthPoint(10, 73.3f, 2.5f), GrowthPoint(11, 74.5f, 2.5f),
    GrowthPoint(12, 75.7f, 2.6f), GrowthPoint(15, 79.1f, 2.7f), GrowthPoint(18, 82.3f, 2.8f),
    GrowthPoint(21, 85.1f, 2.9f), GrowthPoint(24, 87.8f, 3.0f)
)

/** 百分位 -> 正态分位数（双侧）。 */
private val PERCENTILE_Z = listOf(
    "3%" to -1.881,
    "10%" to -1.282,
    "25%" to -0.674,
    "50%" to 0.0,
    "75%" to 0.674,
    "90%" to 1.282,
    "97%" to 1.881
)

private enum class GrowthMetric(val label: String, val unit: String) {
    WEIGHT("体重", "kg"),
    HEIGHT("身高", "cm")
}

private fun referenceFor(metric: GrowthMetric) =
    if (metric == GrowthMetric.WEIGHT) WEIGHT_REFERENCE else HEIGHT_REFERENCE

/** 按生日算月龄（小数月）：先取整月，再用锚点后的天数补小数，避免 31 号出生算偏。 */
private fun ageInMonths(birthDate: Long, at: Long): Float {
    val birth = Calendar.getInstance().apply {
        timeInMillis = birthDate
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    val point = Calendar.getInstance().apply {
        timeInMillis = at
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    var months = (point.get(Calendar.YEAR) - birth.get(Calendar.YEAR)) * 12 +
        (point.get(Calendar.MONTH) - birth.get(Calendar.MONTH))
    if (point.get(Calendar.DAY_OF_MONTH) < birth.get(Calendar.DAY_OF_MONTH)) months -= 1
    if (months < 0) return 0f

    val anchor = Calendar.getInstance().apply {
        timeInMillis = birth.timeInMillis
        add(Calendar.MONTH, months)
    }
    val days = ((point.timeInMillis - anchor.timeInMillis) / 86_400_000L).toFloat()
    // 余数按 30.44 天/月折算成小数月
    return (months + days / 30.44f).coerceAtLeast(0f)
}

/** 在参考表里插值取中位数与标准差。 */
private fun interpolate(ref: List<GrowthPoint>, month: Float): GrowthPoint {
    if (month <= ref.first().month) return ref.first()
    if (month >= ref.last().month) return ref.last()
    for (i in 0 until ref.size - 1) {
        val a = ref[i]
        val b = ref[i + 1]
        if (month >= a.month && month <= b.month) {
            val t = (month - a.month) / (b.month - a.month).toFloat()
            return GrowthPoint(
                month.toInt(),
                a.median + (b.median - a.median) * t,
                a.sd + (b.sd - a.sd) * t
            )
        }
    }
    return ref.last()
}

/**
 * 生长曲线卡片：百分位参考线 + 宝宝自己的记录点。
 */
@Composable
fun GrowthChartCard(weights: List<Weight>, birthDate: Long?) {
    var metric by remember { mutableStateOf(GrowthMetric.WEIGHT) }

    val points: List<Pair<Float, Float>> = remember(weights, metric, birthDate) {
        if (birthDate == null) emptyList()
        else weights.mapNotNull { w ->
            val v = if (metric == GrowthMetric.WEIGHT) w.weightKg else w.heightCm ?: return@mapNotNull null
            if (v <= 0f) null else ageInMonths(birthDate, w.timestamp) to v
        }.filter { it.first <= 24f }.sortedBy { it.first }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "生长曲线",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.weight(1f))
                GrowthMetric.entries.forEach { m ->
                    FilterChip(
                        selected = metric == m,
                        onClick = { metric = m },
                        label = { Text(m.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PeachPinkLight
                        )
                    )
                    Spacer(Modifier.width(6.dp))
                }
            }

            Spacer(Modifier.height(10.dp))

            if (birthDate == null) {
                Box(
                    Modifier.fillMaxWidth().height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "请先在宝宝档案里填写出生日期",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                return@Column
            }

            GrowthCanvas(metric = metric, points = points)

            // ---------- 同龄参考：粗算百分位，只说区间，不下诊断 ----------
            val latest = points.lastOrNull()
            if (latest != null) {
                val ref = interpolate(referenceFor(metric), latest.first)
                val z = ((latest.second - ref.median) / ref.sd).toDouble()
                val percentile = (normalCdf(z) * 100)
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "同龄参考",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = PeachPinkDeep
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "${percentile.toInt().coerceIn(1, 99)} 百分位 · ${levelLabel(percentile)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "最近一次：${latest.first.toInt()} 月龄 · " +
                                String.format(Locale.CHINA, "%.1f", latest.second) + metric.unit,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "按 WHO 中位数粗略换算，仅供参考，不能作为发育或健康结论。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                "参考线为 WHO 简化百分位，仅供看趋势；判读请以儿科医生评估为准。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 正态分布累积概率，用于把 z 值换算成百分位。 */
private fun normalCdf(z: Double): Double {
    // Abramowitz-Stegun 近似，误差 < 1e-7，够用
    val x = abs(z) / kotlin.math.sqrt(2.0)
    val t = 1.0 / (1.0 + 0.3275911 * x)
    val a1 = 0.254829592
    val a2 = -0.284496736
    val a3 = 1.421413741
    val a4 = -1.453152027
    val a5 = 1.061405429
    val erf = 1.0 - (((((a5 * t + a4) * t) + a3) * t + a2) * t + a1) * t * kotlin.math.exp(-x * x)
    val signedErf = if (z < 0) -erf else erf
    return 0.5 * (1.0 + signedErf)
}

/** 把百分位翻译成好懂的一档，不给医学结论。 */
private fun levelLabel(percentile: Double): String = when {
    percentile < 3 -> "偏低"
    percentile < 15 -> "偏下"
    percentile < 85 -> "中等"
    percentile < 97 -> "偏上"
    else -> "偏高"
}

@Composable
private fun GrowthCanvas(metric: GrowthMetric, points: List<Pair<Float, Float>>) {
    val ref = referenceFor(metric)
    // Y 轴范围：参考线极值 + 宝宝数据一起决定
    val allValues = ArrayList<Float>()
    ref.forEach { p ->
        PERCENTILE_Z.forEach { (_, z) -> allValues.add(p.median + p.sd * z.toFloat()) }
    }
    points.forEach { allValues.add(it.second) }
    val minV = (allValues.minOrNull() ?: 0f) * 0.95f
    val maxV = (allValues.maxOrNull() ?: 1f) * 1.05f
    val range = (maxV - minV).coerceAtLeast(0.001f)

    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val medianColor = PeachPinkDeep
    val pointColor = PeachPink
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(240.dp)
    ) {
        val leftPad = 30.dp.toPx()
        val bottomPad = 24.dp.toPx()
        val topPad = 10.dp.toPx()
        val rightPad = 40.dp.toPx()
        val chartW = size.width - leftPad - rightPad
        val chartH = size.height - topPad - bottomPad

        fun xOf(month: Float) = leftPad + chartW * (month / 24f)
        fun yOf(value: Float) = topPad + chartH * (1f - (value - minV) / range)

        // 横向网格（5 条）
        for (i in 0..4) {
            val y = topPad + chartH * i / 4f
            drawLine(gridColor, Offset(leftPad, y), Offset(leftPad + chartW, y), 1f)
        }

        // 百分位曲线
        PERCENTILE_Z.forEach { (label, z) ->
            val isMedian = label == "50%"
            val path = Path()
            var started = false
            var m = 0f
            while (m <= 24f) {
                val p = interpolate(ref, m)
                val v = p.median + p.sd * z.toFloat()
                val x = xOf(m)
                val y = yOf(v)
                if (!started) {
                    path.moveTo(x, y)
                    started = true
                } else {
                    path.lineTo(x, y)
                }
                m += 0.5f
            }
            drawPath(
                path,
                color = if (isMedian) medianColor else lineColor,
                style = Stroke(width = if (isMedian) 2.5f else 1.2f)
            )
        }

        // 右侧百分位标签：先算出各自的 y，再按最小间距往下推，
        // 避免曲线在顶部收拢时 97%/90%/75% 糊成一团
        val labelPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.argb(
                (labelColor.alpha * 255).toInt().coerceIn(0, 255),
                (labelColor.red * 255).toInt().coerceIn(0, 255),
                (labelColor.green * 255).toInt().coerceIn(0, 255),
                (labelColor.blue * 255).toInt().coerceIn(0, 255)
            )
            textSize = 9.dp.toPx()
            isAntiAlias = true
        }
        val endRef = interpolate(ref, 24f)
        val labelGap = 12.dp.toPx()
        var lastLabelY = -10_000f
        PERCENTILE_Z
            .map { (label, z) ->
                val v = endRef.median + endRef.sd * z.toFloat()
                label to yOf(v)
            }
            .sortedBy { it.second }
            .forEach { (label, rawY) ->
                val y = maxOf(rawY, lastLabelY + labelGap)
                lastLabelY = y
                drawContext.canvas.nativeCanvas.drawText(
                    label,
                    leftPad + chartW + 4.dp.toPx(),
                    y + 3.dp.toPx(),
                    labelPaint
                )
            }

        // X 轴刻度（0/6/12/18/24 月）
        val axisPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.argb(170, 130, 120, 125)
            textSize = 9.dp.toPx()
            isAntiAlias = true
        }
        listOf(0, 6, 12, 18, 24).forEach { m ->
            drawContext.canvas.nativeCanvas.drawText(
                "${m}月",
                xOf(m.toFloat()) - 10.dp.toPx(),
                size.height - 5.dp.toPx(),
                axisPaint
            )
        }

        // 宝宝自己的点与连线
        if (points.size >= 2) {
            val path = Path()
            points.forEachIndexed { i, (month, value) ->
                val x = xOf(month)
                val y = yOf(value)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = pointColor, style = Stroke(width = 2.5f))
        }
        points.forEach { (month, value) ->
            drawCircle(pointColor, radius = 3.5.dp.toPx(), center = Offset(xOf(month), yOf(value)))
            drawCircle(Color.White, radius = 1.6.dp.toPx(), center = Offset(xOf(month), yOf(value)))
        }
    }
}
