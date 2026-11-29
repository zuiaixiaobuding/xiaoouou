package com.example.xiaoouou.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedingAdviceEngineTest {

    @Test
    fun rangeIs100To150PerKg() {
        val advice = FeedingAdviceEngine.advise(6.0f, 900, 300)
        assertEquals(600, advice.suggestedMinMl)
        assertEquals(900, advice.suggestedMaxMl)
    }

    @Test
    fun lowIntakeHint() {
        val advice = FeedingAdviceEngine.advise(6.0f, 500, 200)
        assertEquals(FeedingAdviceEngine.HINT_LOW, advice.intakeHint)
        assertEquals("摄入量偏少，建议观察", advice.intakeHint)
    }

    @Test
    fun highIntakeHint() {
        val advice = FeedingAdviceEngine.advise(6.0f, 1000, 200)
        assertEquals(FeedingAdviceEngine.HINT_HIGH, advice.intakeHint)
        assertEquals("摄入量偏多，建议观察", advice.intakeHint)
    }

    @Test
    fun normalIntakeHint() {
        val advice = FeedingAdviceEngine.advise(6.0f, 800, 300)
        assertEquals(FeedingAdviceEngine.HINT_NORMAL, advice.intakeHint)
        assertEquals("", advice.eveningHint)
    }

    @Test
    fun boundaryValuesAreNormal() {
        assertEquals(FeedingAdviceEngine.HINT_NORMAL, FeedingAdviceEngine.advise(6.0f, 600, 0).intakeHint)
        assertEquals(FeedingAdviceEngine.HINT_NORMAL, FeedingAdviceEngine.advise(6.0f, 900, 0).intakeHint)
    }

    @Test
    fun eveningHeavyHint() {
        val advice = FeedingAdviceEngine.advise(6.0f, 800, 500)
        assertEquals(FeedingAdviceEngine.HINT_EVENING, advice.eveningHint)
        assertEquals("晚间喂养较频繁，可注意调整作息", advice.eveningHint)
    }

    @Test
    fun eveningExactlyHalfIsNotFlagged() {
        val advice = FeedingAdviceEngine.advise(6.0f, 800, 400)
        assertEquals("", advice.eveningHint)
    }

    @Test
    fun zeroTotalDoesNotDivideByZero() {
        val advice = FeedingAdviceEngine.advise(6.0f, 0, 0)
        assertEquals(FeedingAdviceEngine.HINT_LOW, advice.intakeHint)
        assertEquals("", advice.eveningHint)
    }

    @Test
    fun hintsContainNoDiagnosisOrMedicineWords() {
        val advice = FeedingAdviceEngine.advise(8.5f, 1300, 900)
        assertTrue(advice.intakeHint.contains("建议观察"))
        assertTrue(!advice.intakeHint.contains("诊断"))
        assertTrue(!advice.eveningHint.contains("药"))
    }
}
