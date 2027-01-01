package com.example.wavefret.tuner

import com.example.wavefret.common.music.BassTunings
import org.junit.Assert.assertEquals
import org.junit.Test

class TargetedTuningEvaluatorTest {

    private val evaluator = TargetedTuningEvaluator()
    private val lowE = BassTunings.STANDARD.strings[0]
    private val gString = BassTunings.STANDARD.strings[3]

    @Test
    fun measuresAgainstTheChosenStringOnly() {
        val result = evaluator.centsFrom(lowE, 41.2)!!

        assertEquals(0.0, result, 0.5)
    }

    @Test
    fun theOctaveHarmonicCountsAsTheChosenString() {
        assertEquals(0.0, evaluator.centsFrom(lowE, 82.4)!!, 0.5)
    }

    @Test
    fun theThirdHarmonicMayBeAnotherNoteSoItSaysNothing() {
        assertEquals("a B is not an E", null, evaluator.centsFrom(lowE, 123.6))
    }

    @Test
    fun aReadingAnOctaveLowMayBeAnotherStringSoItSaysNothing() {
        assertEquals(null, evaluator.centsFrom(gString, 49.0))
    }

    @Test
    fun aStringTwoFretsLowIsMeasured() {
        assertEquals(-200.0, evaluator.centsFrom(lowE, 36.71)!!, 1.0)
    }

    /** Halved, these would say "loosen" to a string that is too low. */
    @Test
    fun theThirdOvertoneOfALowStringNeverTellsTheWrongWay() {
        for ((string, hz) in listOf(0 to 110.1, 1 to 138.7, 3 to 262.0)) {
            assertEquals("$hz", null, evaluator.centsFrom(BassTunings.STANDARD.strings[string], hz))
        }
    }

    @Test
    fun stringsAtTheWrongNoteAreMeasuredTheRightWay() {
        for ((string, hz, cents) in listOf(Triple(0, 36.7, -200.0), Triple(1, 46.25, -300.0), Triple(2, 87.3, 300.0), Triple(3, 87.3, -200.0))) {
            assertEquals("$hz", cents, evaluator.centsFrom(BassTunings.STANDARD.strings[string], hz)!!, 3.0)
        }
    }

    @Test
    fun aSharpStringReadsPositive() {
        // 43 Hz is about 74 cents above low E
        assertEquals(74.0, evaluator.centsFrom(lowE, 43.0)!!, 1.0)
    }

    @Test
    fun aFlatHarmonicReadsFlat() {
        // 80 Hz is the octave harmonic of a string about 51 cents flat
        assertEquals(-51.0, evaluator.centsFrom(lowE, 80.0)!!, 1.0)
    }
}
