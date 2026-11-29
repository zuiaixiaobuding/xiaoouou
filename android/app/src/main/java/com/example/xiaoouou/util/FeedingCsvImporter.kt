package com.example.xiaoouou.util

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.xiaoouou.data.BabyDatabase
import com.example.xiaoouou.data.entity.Feeding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * 从其他育儿 App 导出的 CSV 导入喂奶记录。
 *
 * 各家导出的表头五花八门（中文/英文、时间列叫法不一），所以这里不要求固定模板：
 * 1. 先按分隔符切分（自动识别逗号 / 分号 / 制表符）；
 * 2. 用「关键词模糊匹配」找时间列、奶量列、时长列、类型列；
 * 3. 时间支持多种常见格式，解析失败的行直接跳过并计数。
 *
 * 设计原则：宁可少导入，也不写错数据。解析不了的行一律计为「跳过」，
 * 最后把统计结果原样告诉用户。
 */
data class ImportResult(
    val imported: Int,
    val skipped: Int,
    val message: String
)

object FeedingCsvImporter {

    private const val TAG = "FeedingCsvImporter"

    /** 时间列的候选关键词（小写匹配）。 */
    private val TIME_KEYS = listOf(
        "时间", "日期", "开始", "start", "time", "datetime", "date", "when", "记录时间"
    )
    /** 奶量列候选关键词。 */
    private val AMOUNT_KEYS = listOf(
        "奶量", "毫升", "amount", "volume", "ml", "quantity", "qty", "份量"
    )
    /** 时长列候选关键词（分钟）。 */
    private val DURATION_KEYS = listOf(
        "时长", "分钟", "duration", "minutes", "length", "耗时"
    )
    /** 类型列候选关键词。 */
    private val TYPE_KEYS = listOf(
        "类型", "方式", "type", "method", "kind", "喂养方式"
    )

    /** 常见的时间格式，按可能性排序。 */
    private val DATE_FORMATS = listOf(
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd HH:mm",
        "yyyy/MM/dd HH:mm:ss",
        "yyyy/MM/dd HH:mm",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd'T'HH:mm:ss.SSS",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyyMMddHHmmss",
        "yyyy-MM-dd",
        "yyyy/MM/dd",
        "MM/dd/yyyy HH:mm",
        "dd/MM/yyyy HH:mm",
        "yyyy年MM月dd日 HH:mm",
        "HH:mm"
    )

    suspend fun import(
        context: Context,
        database: BabyDatabase,
        uri: Uri,
        childId: Long
    ): ImportResult = withContext(Dispatchers.IO) {
        val raw = try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            } ?: return@withContext ImportResult(0, 0, "无法读取文件")
        } catch (t: Throwable) {
            Log.e(TAG, "read failed", t)
            return@withContext ImportResult(0, 0, "读取失败：${t.message ?: t.javaClass.simpleName}")
        }

        // 去掉 BOM（Excel 导出的 CSV 常带）
        val text = raw.removePrefix("\uFEFF")
        val lines = text.lineSequence().filter { it.isNotBlank() }.toList()
        if (lines.size < 2) {
            return@withContext ImportResult(0, 0, "文件内容为空或缺少表头")
        }

        val delimiter = detectDelimiter(lines.first())
        val header = splitCsvLine(lines.first(), delimiter).map { normalize(it) }
        val timeIdx = findColumn(header, TIME_KEYS)
        val amountIdx = findColumn(header, AMOUNT_KEYS)
        val durationIdx = findColumn(header, DURATION_KEYS)
        val typeIdx = findColumn(header, TYPE_KEYS)

        if (timeIdx < 0) {
            return@withContext ImportResult(
                0, lines.size - 1,
                "没找到时间列。表头需要包含「时间 / start / time / date」之类的列名。"
            )
        }
        if (amountIdx < 0 && durationIdx < 0) {
            return@withContext ImportResult(
                0, lines.size - 1,
                "没找到奶量或时长列。表头需要包含「奶量 / amount / ml」或「时长 / duration」。"
            )
        }

        var imported = 0
        var skipped = 0
        val dao = database.feedingDao()

        for (i in 1 until lines.size) {
            val cells = splitCsvLine(lines[i], delimiter)
            val timeText = cells.getOrNull(timeIdx)?.trim().orEmpty()
            if (timeText.isEmpty()) {
                skipped++
                continue
            }
            val timestamp = parseTime(timeText)
            if (timestamp <= 0L) {
                skipped++
                continue
            }

            val amount = amountIdx.takeIf { it >= 0 }
                ?.let { cells.getOrNull(it) }
                ?.let { parseNumber(it) }
                ?.toInt() ?: 0
            val durationMin = durationIdx.takeIf { it >= 0 }
                ?.let { cells.getOrNull(it) }
                ?.let { parseNumber(it) }
                ?.toInt() ?: 0
            val typeText = typeIdx.takeIf { it >= 0 }
                ?.let { cells.getOrNull(it) }
                ?.let { normalize(it) } ?: ""

            if (amount <= 0 && durationMin <= 0) {
                skipped++
                continue
            }

            val isBreast = typeText.contains("亲") || typeText.contains("breast") ||
                typeText.contains("母乳") && durationMin > 0
            val type = when {
                isBreast && durationMin > 0 -> "breast"
                amount > 0 -> "bottle"
                else -> "breast"
            }

            try {
                dao.insert(
                    Feeding(
                        childId = childId,
                        timestamp = timestamp,
                        type = type,
                        amountMl = if (amount > 0) amount else null,
                        leftDurationSec = if (isBreast && durationMin > 0) durationMin * 60 else null,
                        rightDurationSec = null,
                        startTime = timestamp,
                        endTime = timestamp,
                        lastSwitchAt = 0L
                    )
                )
                imported++
            } catch (t: Throwable) {
                Log.w(TAG, "insert failed for line ${i + 1}", t)
                skipped++
            }
        }

        val msg = buildString {
            append("导入完成：成功 $imported 条")
            if (skipped > 0) append("，跳过 $skipped 条（时间或数值无法识别）")
        }
        ImportResult(imported, skipped, msg)
    }

    /** 自动识别分隔符：取表头里出现次数最多的那个。 */
    private fun detectDelimiter(header: String): Char {
        val candidates = listOf(',', ';', '\t')
        return candidates.maxByOrNull { c -> header.count { it == c } } ?: ','
    }

    /** 支持双引号包裹与转义引号的简单 CSV 切分。 */
    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val out = ArrayList<String>()
        var sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                c == delimiter && !inQuotes -> {
                    out.add(sb.toString())
                    sb = StringBuilder()
                }
                else -> sb.append(c)
            }
            i++
        }
        out.add(sb.toString())
        return out
    }

    private fun normalize(s: String): String =
        s.trim().lowercase(Locale.ROOT).replace(" ", "")

    private fun findColumn(header: List<String>, keys: List<String>): Int {
        // 先精确相等，再包含匹配，避免「开始时间」被「时间」抢走之类的问题
        keys.forEach { key ->
            val idx = header.indexOf(key)
            if (idx >= 0) return idx
        }
        keys.forEach { key ->
            val idx = header.indexOfFirst { it.contains(key) }
            if (idx >= 0) return idx
        }
        return -1
    }

    private fun parseNumber(text: String?): Double? {
        if (text.isNullOrBlank()) return null
        val cleaned = text.trim().replace(",", ".").replace("ml", "", ignoreCase = true)
            .replace("毫升", "").trim()
        return cleaned.toDoubleOrNull()
    }

    /**
     * 解析时间。
     * 支持常见日期格式；像 "14:30" 这种只有时间的，按「今天」补全。
     */
    private fun parseTime(text: String): Long {
        val raw = text.trim()
        if (raw.isEmpty()) return 0L

        // 纯数字的时间戳（秒或毫秒）
        raw.toLongOrNull()?.let { n ->
            if (n > 1_000_000_000_000L) return n          // 毫秒
            if (n > 1_000_000_000L) return n * 1000L      // 秒
        }

        val normalized = raw.replace('/', '-').replace('T', ' ')
            .replace("年", "-").replace("月", "-").replace("日", " ")
            .trim()

        for (pattern in DATE_FORMATS) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US)
                fmt.isLenient = false
                val date = fmt.parse(normalized) ?: continue
                // 只有时间的格式：补上今天的日期
                if (pattern == "HH:mm") {
                    val cal = java.util.Calendar.getInstance()
                    val hhmm = java.util.Calendar.getInstance().apply { time = date }
                    cal.set(java.util.Calendar.HOUR_OF_DAY, hhmm.get(java.util.Calendar.HOUR_OF_DAY))
                    cal.set(java.util.Calendar.MINUTE, hhmm.get(java.util.Calendar.MINUTE))
                    cal.set(java.util.Calendar.SECOND, 0)
                    cal.set(java.util.Calendar.MILLISECOND, 0)
                    return cal.timeInMillis
                }
                return date.time
            } catch (t: Throwable) {
                // 换下一个格式
            }
        }
        return 0L
    }
}
