package com.example.wavefret.common.audio

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayedNoteListenerTest {

    private val a2 = 110.0
    private val g2 = 98.0

    /** Feeds readings and keeps what the listener reports. */
    private fun heard(vararg readings: Double?): List<Int> {
        val listener = PlayedNoteListener(steadyReadings = 3)
        return readings.mapNotNull(listener::onPitch)
    }

    @Test
    fun aNoteIsHeardOnceItIsSteady() {
        assertEquals(listOf(45), heard(a2, a2, a2))
    }

    @Test
    fun aNoteHeldOnIsHeardOnlyOnce() {
        assertEquals(listOf(45), heard(a2, a2, a2, a2, a2, a2))
    }

    @Test
    fun theSameNotePluckedAgainAfterSilenceIsHeardAgain() {
        assertEquals(listOf(45, 45), heard(a2, a2, a2, null, a2, a2, a2))
    }

    @Test
    fun aNewSteadyNoteIsHeard() {
        assertEquals(listOf(45, 43), heard(a2, a2, a2, g2, g2, g2))
    }

    @Test
    fun aBriefWrongReadingDoesNotCount() {
        assertEquals(listOf(45), heard(a2, a2, g2, a2, a2, a2))
    }
}
