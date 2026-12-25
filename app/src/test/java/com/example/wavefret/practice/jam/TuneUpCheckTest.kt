package com.example.wavefret.practice.jam

import org.junit.Assert.assertEquals
import org.junit.Test

class TuneUpCheckTest {

    private fun after(vararg pitches: Double?): TuneUp {
        val check = TuneUpCheck()
        return pitches.map(check::onPitch).last()
    }

    @Test
    fun aSteadyOpenEStartsTheBand() {
        assertEquals(TuneUp.Ready, after(41.2, 41.3, 41.2))
    }

    @Test
    fun aPassingReadingDoesNot() {
        assertEquals(TuneUp.Waiting, after(41.2, null, 41.2))
    }

    @Test
    fun aStringOutOfTuneSaysWhichWayInsteadOfSpoilingTheJam() {
        assertEquals(TuneUp.OutOfTune(isLow = true), after(39.4, 39.4, 39.4))
        assertEquals(TuneUp.OutOfTune(isLow = false), after(42.8, 42.8, 42.8))
    }

    @Test
    fun theOctaveAboveIsStillTheEString() {
        assertEquals(TuneUp.Ready, after(82.4, 82.4, 82.4))
    }

    @Test
    fun anotherStringIsRecognisedAsSuch() {
        assertEquals(TuneUp.OtherString, after(55.0, 55.0, 55.0))
    }

    @Test
    fun aStringStillRingingFromTheLastSetDoesNotStartTheNext() {
        val check = TuneUpCheck(needsQuietFirst = true)
        val stillRinging = List(20) { check.onPitch(41.2) }
        repeat(TuneUpCheck.QUIET_READINGS) { check.onPitch(null) }

        assertEquals(setOf<TuneUp>(TuneUp.Waiting), stillRinging.toSet())
        assertEquals(TuneUp.Ready, List(3) { check.onPitch(41.2) }.last())
    }

    /** On a riff's screen people try its notes: an F is not an E gone sharp there. */
    @Test
    fun whereOtherNotesArePlayedOnlyAnEThatIsNearlyRightIsOutOfTune() {
        fun afterOnARiffScreen(pitchHz: Double): TuneUp {
            val check = TuneUpCheck(outOfTuneCents = OpenEPluck.OUT_OF_TUNE_CENTS)
            return List(3) { check.onPitch(pitchHz) }.last()
        }

        assertEquals("F", TuneUp.OtherString, afterOnARiffScreen(43.65))
        assertEquals("D sharp", TuneUp.OtherString, afterOnARiffScreen(77.78))
        assertEquals("E, 40 cents flat", TuneUp.OutOfTune(isLow = true), afterOnARiffScreen(40.26))
    }
}
