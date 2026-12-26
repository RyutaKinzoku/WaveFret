package com.example.wavefret.practice.progression

import com.example.wavefret.practice.TimingJudgement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    private fun run(spread: Long, hits: Int = 13) = TimingSummary(onTimeCount = 0, hitCount = hits, usualOffsetMillis = 0, spreadMillis = spread)

    /** The two runs at Habanera that were let through although the notes fell anywhere near the beat. */
    @Test
    fun notesAnywhereNearTheBeatAreNotSteady() {
        assertFalse(run(spread = 180).isSteadyAt(tempoBpm = 64))
        assertFalse(run(spread = 170).isSteadyAt(tempoBpm = 90))
    }

    @Test
    fun aBeginnerGetsRoomAndMoreOfItAtSlowSpeeds() {
        assertTrue(run(spread = 150).isSteadyAt(tempoBpm = 60))
        assertFalse(run(spread = 150).isSteadyAt(tempoBpm = 90))
        assertTrue("no stricter than the listening is exact", run(spread = 100).isSteadyAt(tempoBpm = 180))
    }

    @Test
    fun beingLateByTheSameAmountIsSteady() {
        assertTrue(TimingSummary.of(List(10) { 200L })!!.isSteadyAt(tempoBpm = 90))
    }

    @Test
    fun aFewNotesAreTooFewToTell() {
        assertTrue(run(spread = 300, hits = 5).isSteadyAt(tempoBpm = 90))
    }
}
