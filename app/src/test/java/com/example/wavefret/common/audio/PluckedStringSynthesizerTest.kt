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

    /**
     * @param samples A note. Type: FloatArray
     * @param fromSeconds Where to listen. Type: Double
     * @param seconds How long to listen. Type: Double
     * @return How loud it is there. Type: Double
     */
    private fun loudnessOf(samples: FloatArray, fromSeconds: Double, seconds: Double = 0.1): Double {
        val start = (fromSeconds * sampleRate).toInt()
        val window = samples.copyOfRange(start, start + (seconds * sampleRate).toInt())
        return sqrt(window.sumOf { it.toDouble() * it } / window.size)
    }

    @Test
    fun aHeldNoteDiesAwaySlowlyLikeAString() {
        listOf(41.2, 98.0, 196.0).forEach { frequencyHz ->
            val samples = synthesizer.pluck(frequencyHz, 3 * sampleRate, sampleRate)
            val left = loudnessOf(samples, 2.0) / loudnessOf(samples, 0.1)

            assertTrue("$frequencyHz Hz kept $left of its loudness", left in 0.05..0.5)
        }
    }

    @Test
    fun theBrightnessFadesBeforeTheNoteDoes() {
        val samples = synthesizer.pluck(41.2, 3 * sampleRate, sampleRate)
        val toneAtFirst = toneHzOf(samples)
        val toneLater = toneHzOf(samples.copyOfRange(3 * sampleRate / 2, 2 * sampleRate))

        assertTrue("$toneAtFirst Hz, then $toneLater Hz", toneLater < toneAtFirst * 0.75)
    }

    @Test
    fun repeatedNotesAreNotCopiesOfEachOther() {
        val strokes = (0 until 4).map { synthesizer.pluck(55.0, sampleRate / 2, sampleRate, strokeIndex = it) }

        assertEquals(4, strokes.map { it.toList() }.distinct().size)
        val loudness = strokes.map { loudnessOf(it, 0.05) }
        assertTrue("$loudness", loudness.max() / loudness.min() < 1.3)
        assertEquals(strokes[1].toList(), synthesizer.pluck(55.0, sampleRate / 2, sampleRate, strokeIndex = 1).toList())
    }

    @Test
    fun aStoppedNoteIsDampedByTheHandNotCutOff() {
        val samples = synthesizer.pluck(98.0, sampleRate / 2, sampleRate)
        val whileStopping = loudnessOf(samples, 0.47, 0.012) / loudnessOf(samples, 0.42, 0.02)

        assertTrue("$whileStopping of the loudness was left", whileStopping in 0.1..0.8)
    }
}
