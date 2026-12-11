package com.example.wavefret.practice.progression

import com.example.wavefret.practice.TimingJudgement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimingSummaryTest {

    @Test
    fun countsTheHitsOnTime() {
        val summary = TimingSummary.of(listOf(0L, 40L, -30L, 120L))!!

        assertEquals(3, summary.onTimeCount)
        assertEquals(4, summary.hitCount)
    }

    @Test
    fun theUsualOffsetIsTheMedianSoOneSlipDoesNotSkewIt() {
        val summary = TimingSummary.of(listOf(80L, 90L, 70L, 400L))!!

        assertEquals(90L, summary.usualOffsetMillis)
        assertEquals(TimingJudgement.LATE, summary.tendency)
    }

    @Test
    fun steadinessIsHowCloseTheHitsAreToTheirUsualOffset() {
        val summary = TimingSummary.of(listOf(80L, 90L, 70L, 100L))!!

        assertEquals(10L, summary.spreadMillis)
    }

    @Test
    fun aRunWithoutHitsHasNoTimingSummary() {
        assertNull(TimingSummary.of(emptyList()))
    }
}
