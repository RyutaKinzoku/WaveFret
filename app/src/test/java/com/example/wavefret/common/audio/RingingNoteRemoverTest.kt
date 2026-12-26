package com.example.wavefret.common.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RingingNoteRemoverTest {

    private val ringingA = SyntheticSignals.bassLikeTone(110.0, SAMPLE_RATE, SAMPLE_COUNT)
    private val lowF = SyntheticSignals.bassLikeTone(87.31, SAMPLE_RATE, SAMPLE_COUNT)

    @Test
    fun theNotePlayedOverARingingOneIsHeard() {
        val both = FloatArray(SAMPLE_COUNT) { ringingA[it] + lowF[it] }

        val remaining = RingingNoteRemover().without(both, SAMPLE_RATE, ringingHz = 110.0)!!

        assertNull(TargetedPitchDetector().detectNear(both, SAMPLE_RATE, 87.31))
        assertEquals(87.31, TargetedPitchDetector().detectNear(remaining, SAMPLE_RATE / 2, 87.31)!!, 0.5)
    }

    @Test
    fun aRingingNoteOnItsOwnLeavesNothing() {
        assertNull(RingingNoteRemover().without(ringingA, SAMPLE_RATE, ringingHz = 110.0))
    }

    @Test
    fun aWindowShorterThanOnePeriodLeavesNothing() {
        assertNull(RingingNoteRemover().without(FloatArray(100), SAMPLE_RATE, ringingHz = 110.0))
    }

    private companion object {
        const val SAMPLE_RATE = 44100
        const val SAMPLE_COUNT = 4096
    }
}
