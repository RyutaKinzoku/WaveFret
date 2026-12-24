package com.example.wavefret.common.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class DrumSynthesizerTest {

    private val sampleRate = 44_100
    private val drums = DrumSynthesizer(sampleRate)

    private fun energy(samples: FloatArray) = samples.sumOf { it.toDouble() * it }

    private fun shareAbove(cutoffHz: Double, samples: FloatArray) =
        energy(BiquadFilter.highPass(cutoffHz, sampleRate).process(samples)) / energy(samples)

    @Test
    fun everyDrumIsLoudEnoughNeverClipsAndDiesAway() {
        DrumSound.entries.forEach { sound ->
            val hit = drums.hit(sound)
            val peak = hit.maxOf { abs(it) }
            assertTrue("$sound peaks at $peak", peak in 0.5f..1.0f)
            assertTrue("$sound ends at ${hit.last()}", abs(hit.last()) < 0.01f)
        }
    }

    @Test
    fun theKickIsLowAndTheHatsAreHigh() {
        assertTrue(shareAbove(200.0, drums.hit(DrumSound.KICK)) < 0.15)
        assertTrue(shareAbove(4_000.0, drums.hit(DrumSound.CLOSED_HAT)) > 0.8)
    }

    @Test
    fun anOpenHatRingsLongerThanAClosedOne() {
        assertTrue(drums.hit(DrumSound.OPEN_HAT).size > 2 * drums.hit(DrumSound.CLOSED_HAT).size)
    }

    @Test
    fun theSameDrumAlwaysSoundsTheSame() {
        assertArrayEquals(drums.hit(DrumSound.SNARE), DrumSynthesizer(sampleRate).hit(DrumSound.SNARE), 0f)
    }
}
