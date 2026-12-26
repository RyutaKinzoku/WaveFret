package com.example.wavefret.practice.jam

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The hand-over TLA+ found a hole in; the model is docs/tla/JamThreads.tla. */
class TuneUpWatchTest {

    private val openE = 41.2
    private var setsEnded = 0
    private val watch = TuneUpWatch { setsEnded }

    private fun hear(pitchHz: Double?, times: Int): List<TuneUp> = List(times) { watch.onPitch(pitchHz) }

    @Test
    fun anOpenEStartsTheFirstSetAtOnce() = assertTrue(TuneUp.Ready in hear(openE, 5))

    @Test
    fun aStringLeftRingingFromAnotherScreenDoesNotStartTheFirstSet() {
        val watch = TuneUpWatch(needsQuietFirst = true) { 0 }

        assertEquals(setOf<TuneUp>(TuneUp.Waiting), List(200) { watch.onPitch(openE) }.toSet())
        repeat(60) { watch.onPitch(null) }
        assertTrue(TuneUp.Ready in List(5) { watch.onPitch(openE) })
    }

    @Test
    fun aStringLeftRingingWhenASetEndsNeverStartsTheNextOne() {
        hear(openE, 5)

        setsEnded++

        assertEquals(setOf<TuneUp>(TuneUp.Waiting), hear(openE, 200).toSet())
    }

    /** What the first idea for a fix got wrong: a silence before or during the set must not count as one after it. */
    @Test
    fun onlyASilenceAfterTheSetCounts() {
        hear(null, 60)

        setsEnded++

        assertEquals(setOf<TuneUp>(TuneUp.Waiting), hear(openE, 60).toSet())
        hear(null, 60)
        assertTrue(TuneUp.Ready in hear(openE, 5))
    }
}
