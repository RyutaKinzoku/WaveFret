package com.example.wavefret.common.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.sqrt

class PluckedStringSynthesizerTest {

    private val sampleRate = 44_100
    private val synthesizer = PluckedStringSynthesizer()

    private fun pitchOf(samples: FloatArray): Double {
        val window = samples.copyOfRange(sampleRate / 10, sampleRate / 10 + 8_192)
        val pitch = YinPitchDetector().detectPitch(window, sampleRate)
        assertNotNull(pitch)
        return pitch!!
    }

    /**
     * The frequency of the sine wave that changes from sample to sample as
     * fast as these samples do on average: near the pitch for a smooth,
     * round note, far above it for a bright, strident one.
     *
     * @param samples The start of a note. Type: FloatArray
     * @return The note's tone, in Hz. Type: Double
     */
    private fun toneHzOf(samples: FloatArray): Double {
        val window = samples.copyOfRange(0, 8_192)
        val signalPower = window.sumOf { it.toDouble() * it } / window.size
        val changePower = (1 until window.size).sumOf { index ->
            val change = (window[index] - window[index - 1]).toDouble()
            change * change
        } / (window.size - 1)
        return sampleRate / PI * asin((sqrt(changePower / signalPower) / 2).coerceAtMost(1.0))
    }

    @Test
    fun aLowNoteSoundsSmoothNotStrident() {
        val tone = toneHzOf(synthesizer.pluck(41.2, sampleRate, sampleRate))

        assertTrue("tone was $tone Hz", tone < 400.0)
    }

    @Test
    fun aHighNoteSoundsSmoothNotStrident() {
        val tone = toneHzOf(synthesizer.pluck(196.0, sampleRate, sampleRate))

        assertTrue("tone was $tone Hz", tone < 600.0)
    }

    @Test
    fun aLowNoteKeepsTheOvertonesAPhoneSpeakerCanPlay() {
        val tone = toneHzOf(synthesizer.pluck(41.2, sampleRate, sampleRate))

        assertTrue("tone was $tone Hz", tone > 41.2 * 3)
    }

    @Test
    fun aNoteHasTheRequestedLength() {
        assertEquals(22_050, synthesizer.pluck(98.0, 22_050, sampleRate).size)
    }

    @Test
    fun theLowEStringSoundsAtItsPitch() {
        val pitch = pitchOf(synthesizer.pluck(41.2, sampleRate, sampleRate))

        assertEquals(41.2, pitch, 41.2 * 0.01)
    }

    @Test
    fun aHigherNoteSoundsAtItsPitch() {
        val pitch = pitchOf(synthesizer.pluck(196.0, sampleRate, sampleRate))

        assertEquals(196.0, pitch, 196.0 * 0.01)
    }

    @Test
    fun aNoteIsAudibleAndNeverClips() {
        val samples = synthesizer.pluck(55.0, sampleRate, sampleRate)

        assertTrue(samples.maxOf { abs(it) } in 0.3f..1.0f)
    }

    @Test
    fun aNoteEndsInSilenceSoTheNextOneDoesNotClick() {
        val samples = synthesizer.pluck(55.0, sampleRate / 4, sampleRate)

        assertTrue(abs(samples.last()) < 0.001f)
    }
}
