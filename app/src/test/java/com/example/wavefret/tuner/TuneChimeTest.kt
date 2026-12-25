package com.example.wavefret.tuner

import android.media.AudioManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs

/** The chime must reach a player who is looking at the tuning pegs, not at the phone. */
@RunWith(RobolectricTestRunner::class)
class TuneChimeTest {

    private fun peakOf(chime: TuneChime) = chime.samples().maxOf { abs(it.toInt()) }

    private fun secondsOf(chime: TuneChime) = chime.samples().size.toDouble() / TuneChime.SAMPLE_RATE_HZ

    @Test
    fun aPhoneOnVibrateStillChimes() = assertEquals(AudioManager.STREAM_MUSIC, TuneChimePlayer.ATTRIBUTES.volumeControlStream)

    @Test
    fun theChimesAreLoudWithoutDistorting() = TuneChime.entries.forEach { chime ->
        assertTrue("$chime peaks at ${peakOf(chime)}", peakOf(chime) in 19_000..32_000)
    }

    @Test
    fun aStringsChimeIsOverBeforeTheTunerListensAgain() = assertTrue(secondsOf(TuneChime.STRING_TUNED) in 0.4..0.9)

    @Test
    fun finishingTheLastStringSoundsDifferent() = assertTrue(secondsOf(TuneChime.ALL_TUNED) > secondsOf(TuneChime.STRING_TUNED) * 1.5)

    @Test
    fun aChimeFadesOutInsteadOfClicking() = TuneChime.entries.forEach { chime ->
        assertTrue("$chime", chime.samples().takeLast(20).all { abs(it.toInt()) < 700 })
    }
}
