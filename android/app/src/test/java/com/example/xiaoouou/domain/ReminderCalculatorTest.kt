package com.example.xiaoouou.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderCalculatorTest {
    private val threeHours = 3L * 60L * 60L * 1000L

    @Test
    fun nextReminderAddsThreeHours() {
        val last = 1_700_000_000_000L
        assertEquals(last + threeHours, ReminderCalculator.nextReminder(last))
    }

    @Test
    fun intervalConstantIsThreeHours() {
        assertEquals(threeHours, ReminderCalculator.FEEDING_INTERVAL_MS)
    }

    @Test
    fun zeroTimestampStillAddsInterval() {
        assertEquals(threeHours, ReminderCalculator.nextReminder(0L))
    }

    @Test
    fun medicineTextFollowsDoctorOrders() {
        assertEquals("请按医嘱执行", ReminderCalculator.MEDICINE_REMINDER_TEXT)
        assertTrue(ReminderCalculator.MEDICINE_REMINDER_TEXT.contains("请按医嘱执行"))
    }
}
