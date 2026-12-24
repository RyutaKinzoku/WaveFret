package com.example.wavefret.common.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

class BiquadFilterTest {

    private val sampleRate = 44_100

    private fun tone(frequencyHz: Double) = FloatArray(sampleRate / 2) { sin(2 * PI * frequencyHz * it / sampleRate).toFloat() }

    /** Level of the second half, once the filter has settled. */
    private fun settledRms(samples: FloatArray): Double {
        val settled = samples.copyOfRange(samples.size / 2, samples.size)
        return sqrt(settled.sumOf { it.toDouble() * it } / settled.size)
    }

    @Test
    fun aHighPassTakesOutTheBassAndLeavesTheTreble() {
        val bass = settledRms(BiquadFilter.highPass(400.0, sampleRate).process(tone(82.4)))
        val treble = settledRms(BiquadFilter.highPass(400.0, sampleRate).process(tone(2_000.0)))

        assertTrue("bass left: $bass", bass < 0.002)
        assertTrue("treble left: $treble", treble > 0.68)
    }

    @Test
    fun aLowPassTakesOutTheTrebleAndLeavesTheBass() {
        val bass = settledRms(BiquadFilter.lowPass(350.0, sampleRate).process(tone(82.4)))
        val treble = settledRms(BiquadFilter.lowPass(350.0, sampleRate).process(tone(2_000.0)))

        assertTrue("bass left: $bass", bass > 0.68)
        assertTrue("treble left: $treble", treble < 0.002)
    }

    @Test
    fun filteringInPiecesGivesTheSameSoundAsFilteringItWhole() {
        val sound = tone(300.0)
        val whole = BiquadFilter.lowPass(350.0, sampleRate).process(sound)

        val inPieces = BiquadFilter.lowPass(350.0, sampleRate)
        val joined = sound.toList().chunked(1_000).flatMap { inPieces.process(it.toFloatArray()).toList() }.toFloatArray()

        assertArrayEquals(whole, joined, 1e-6f)
    }
}
