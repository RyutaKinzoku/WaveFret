package com.example.wavefret.common.audio

import android.media.AudioManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs

/** The chime must reach a player who is looking at the tuning pegs, not at the phone. */
@RunWith(RobolectricTestRunner::class)
class ChimeTest {

    private fun peakOf(chime: Chime) = chime.samples().maxOf { abs(it.toInt()) }

    private fun secondsOf(chime: Chime) = chime.samples().size.toDouble() / Chime.SAMPLE_RATE_HZ

    @Test
    fun aPhoneOnVibrateStillChimes() = assertEquals(AudioManager.STREAM_MUSIC, ChimePlayer.ATTRIBUTES.volumeControlStream)

    @Test
    fun theChimesAreLoudWithoutDistorting() = Chime.entries.forEach { chime ->
        assertTrue("$chime peaks at ${peakOf(chime)}", peakOf(chime) in 19_000..32_000)
    }

    @Test
    fun aStringsChimeIsOverBeforeTheTunerListensAgain() = assertTrue(secondsOf(Chime.RIGHT) in 0.4..0.9)

    @Test
    fun finishingTheLastStringSoundsDifferent() = assertTrue(secondsOf(Chime.ALL_DONE) > secondsOf(Chime.RIGHT) * 1.5)

    @Test
    fun aChimeFadesOutInsteadOfClicking() = Chime.entries.forEach { chime ->
        assertTrue("$chime", chime.samples().takeLast(20).all { abs(it.toInt()) < 700 })
    }

    /** Screens keep listening while a chime sounds, so it must never pass for a note of the bass. */
    @Test
    fun aChimeIsNotHeardAsABassNote() = Chime.entries.forEach { chime ->
        val detector = LowPassFilteredPitchDetector(LowPassFilter(1_000.0), DecimatingPitchDetector(YinPitchDetector()))
        val gate = AdaptiveSilenceGate()
        val listener = PlayedNoteListener()
        val room = FloatArray(20_000) + chime.samples().map { it / 32_768f }.toFloatArray() + FloatArray(20_000)

        val heard = (0..room.size - 4_096 step 2_048).mapNotNull { start ->
            val window = room.copyOfRange(start, start + 4_096)
            listener.onPitch(if (gate.hasSignal(window)) detector.detectPitch(window, 44_100) else null)
        }

        assertEquals("$chime", emptyList<Int>(), heard)
    }
}
