package com.example.xiaoouou.util

import java.util.Calendar

/**
 * 国家免疫规划的官方建议接种时间。
 *
 * 出处：国家卫健委《国家免疫规划儿童免疫程序及说明（2021 年版）》。
 * 月龄按「出生满 N 个月」计算；0 表示出生时。
 *
 * 这里只提供时间点，用于新增疫苗提醒时一键填入，
 * 实际接种以当地接种门诊安排和医生意见为准。
 */
data class VaccineDose(
    /** 疫苗简称，如「乙肝」。 */
    val name: String,
    /** 第几剂。 */
    val dose: Int,
    /** 建议月龄；0 = 出生时。 */
    val monthAge: Int,
    /** 补充说明，如「出生 24 小时内」。 */
    val note: String = ""
) {
    val label: String get() = "$name 第${dose}剂"
    val ageText: String get() = when {
        monthAge == 0 -> "出生时"
        monthAge < 12 -> "${monthAge} 月龄"
        monthAge % 12 == 0 -> "${monthAge / 12} 岁"
        else -> "${monthAge / 12} 岁 ${monthAge % 12} 月"
    }
}

object VaccineSchedule {

    val doses: List<VaccineDose> = listOf(
        VaccineDose("乙肝", 1, 0, "出生 24 小时内"),
        VaccineDose("卡介苗", 1, 0, "出生时"),
        VaccineDose("乙肝", 2, 1),
        VaccineDose("脊灰", 1, 2),
        VaccineDose("脊灰", 2, 3),
        VaccineDose("百白破", 1, 3),
        VaccineDose("脊灰", 3, 4),
        VaccineDose("百白破", 2, 4),
        VaccineDose("百白破", 3, 5),
        VaccineDose("流脑 A", 1, 6),
        VaccineDose("乙肝", 3, 6),
        VaccineDose("麻腮风", 1, 8),
        VaccineDose("乙脑", 1, 8),
        VaccineDose("流脑 A", 2, 9),
        VaccineDose("麻腮风", 2, 18),
        VaccineDose("甲肝", 1, 18),
        VaccineDose("百白破", 4, 18),
        VaccineDose("乙脑", 2, 24),
        VaccineDose("流脑 A+C", 1, 36),
        VaccineDose("脊灰", 4, 48),
        VaccineDose("流脑 A+C", 2, 72),
        VaccineDose("白破", 1, 72)
    )

    /**
     * 按出生日期算出某一剂建议接种的日期（当天 9:00）。
     */
    fun dateFor(birthDate: Long, monthAge: Int): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = birthDate
            add(Calendar.MONTH, monthAge)
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    /**
     * 还没到的剂次，按时间排序；已经过了很久的（超过 30 天）不推荐，
     * 避免妈妈在列表里翻到一堆过期的。
     */
    fun upcoming(birthDate: Long, now: Long = System.currentTimeMillis()): List<Triple<VaccineDose, Long, Boolean>> {
        return doses.map { dose ->
            val at = dateFor(birthDate, dose.monthAge)
            Triple(dose, at, at < now)
        }.filter { (_, at, overdue) ->
            // 保留未来 12 个月内的，以及近 30 天内刚过期的（提醒补种）
            at >= now - 30L * 24 * 3600 * 1000 || !overdue
        }.sortedBy { it.second }
            .take(8)
    }
}
