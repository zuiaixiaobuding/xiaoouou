package com.example.xiaoouou.domain

/**
 * 纯函数奶量观察引擎：不依赖 Android SDK，不输出医疗结论，不含药品名称。
 */
data class FeedingAdvice(
    val suggestedMinMl: Int,
    val suggestedMaxMl: Int,
    val intakeHint: String,
    val eveningHint: String,
)

object FeedingAdviceEngine {
    private const val LOW_FACTOR = 100f
    private const val HIGH_FACTOR = 150f
    private const val EVENING_RATIO_THRESHOLD = 0.5f

    const val HINT_LOW = "摄入量偏少，建议观察"
    const val HINT_HIGH = "摄入量偏多，建议观察"
    const val HINT_NORMAL = "摄入量正常"
    const val HINT_EVENING = "晚间喂养较频繁，可注意调整作息"
    const val HINT_EVENING_NONE = ""

    fun advise(weightKg: Float, totalMl: Int, eveningMl: Int): FeedingAdvice {
        val safeWeight = if (weightKg > 0f) weightKg else 0f
        val min = Math.round(safeWeight * LOW_FACTOR)
        val max = Math.round(safeWeight * HIGH_FACTOR)

        val intake = when {
            totalMl < min -> HINT_LOW
            totalMl > max -> HINT_HIGH
            else -> HINT_NORMAL
        }

        val evening = if (totalMl > 0 && eveningMl.toFloat() / totalMl.toFloat() > EVENING_RATIO_THRESHOLD) {
            HINT_EVENING
        } else {
            HINT_EVENING_NONE
        }

        return FeedingAdvice(min, max, intake, evening)
    }
}
