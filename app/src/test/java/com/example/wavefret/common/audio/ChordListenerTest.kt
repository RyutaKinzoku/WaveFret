package com.example.wavefret.common.audio

import org.junit.Assert.assertEquals
import org.junit.Test

/** Each strum is told once, after it has rung long enough to be sure. */
class ChordListenerTest {

    private val gFifth = listOf(31, 38)
    private val aFifth = listOf(33, 40)

    /** What is told while the strums ring, each for so many seconds, with silence after them. */
    private fun told(vararg strums: Pair<List<Int>, Double>): List<List<Int>> {
        val sound = strums.flatMapIndexed { index, (midis, seconds) -> RoughBass.play(midis, seconds, 500L + index).asList() }.toFloatArray()
        val listener = ChordListener(RoughBass.SAMPLE_RATE)
        val windows = (0..sound.size - WINDOW step HOP).map { sound.copyOfRange(it, it + WINDOW) }
        return (listOf(null) + windows + null).mapNotNull(listener::onSound)
    }

    @Test
    fun aStrumIsToldOnce() = assertEquals(listOf(gFifth), told(gFifth to 3.0))

    @Test
    fun theNextStrumIsToldToo() = assertEquals(listOf(gFifth, aFifth, gFifth), told(gFifth to 1.8, aFifth to 1.8, gFifth to 1.8))

    @Test
    fun aStrumStoppedAtOnceIsNotGuessed() {
        val listener = ChordListener(RoughBass.SAMPLE_RATE)
        val sound = RoughBass.play(gFifth, 0.4, 1)
        val windows = (0..sound.size - WINDOW step HOP).map { sound.copyOfRange(it, it + WINDOW) }
        assertEquals(emptyList<List<Int>>(), (windows + null + windows + null + windows + null).mapNotNull(listener::onSound))
    }

    private companion object {
        const val WINDOW = 4096
        const val HOP = 2048
    }
}
