package com.example.wavefret.practice

import com.example.wavefret.practice.progression.TimingSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClickDelayTest {

    private fun run(usualOffset: Long, spread: Long = 80, hits: Int = 13) = TimingSummary(onTimeCount = 2, hitCount = hits, usualOffsetMillis = usualOffset, spreadMillis = spread)

    @Test
    fun aSteadyRunThatWasLateByTheSameAmountShowsThePhonesDelay() =
        assertEquals(ClickDelay.STARTING_MILLIS + 50, ClickDelay.after(run(usualOffset = 50), currentMillis = null))

    @Test
    fun oneRunNeverUndoesWhatWasLearned() = assertEquals(120L, ClickDelay.after(run(usualOffset = 40), currentMillis = 100))

    @Test
    fun aRunAllOverThePlaceSaysNothingAboutThePhone() {
        assertNull(ClickDelay.after(run(usualOffset = 150, spread = 150), currentMillis = null))
        assertEquals(100L, ClickDelay.after(run(usualOffset = 150, spread = 150), currentMillis = 100))
    }

    @Test
    fun aFewHitsSayNothing() {
        assertEquals(100L, ClickDelay.after(run(usualOffset = 90, hits = 7), currentMillis = 100))
        assertNull(ClickDelay.after(null, currentMillis = null))
    }

    @Test
    fun theDelayStaysPossible() {
        assertEquals(0L, ClickDelay.after(run(usualOffset = -300), currentMillis = null))
        assertEquals(500L, ClickDelay.after(run(usualOffset = 300), currentMillis = 450))
    }
}
