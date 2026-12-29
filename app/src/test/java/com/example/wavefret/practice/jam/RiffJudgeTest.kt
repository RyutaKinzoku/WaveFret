package com.example.wavefret.practice.jam

import com.example.wavefret.practice.TabNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RiffJudgeTest {

    private val openE = 28
    private val pulse = Pulse(tempoBpm = 60, swing = 0.5)

    /** E on the first beat (10 s), E again a beat later (11 s), A a beat after that (12 s). */
    private val riff = riffOf(RiffNote(0, 1, TabNote(0, 0)), RiffNote(2, 1, TabNote(0, 0)), RiffNote(4, 1, TabNote(1, 0)))

    /** What a listener would report at one moment. */
    private class Heard(override val nowSeconds: Double, private val midi: Int?, private val pluck: Pluck? = null) : Hearing {
        override fun isSounding(midiNumber: Int, ringingMidiNumber: Int?) = midi == midiNumber
        override fun pluckBetween(fromSeconds: Double, toSeconds: Double) = pluck?.takeIf { it.seconds in fromSeconds..toSeconds }
    }

    private fun judge() = RiffJudge(riff, pulse, startSeconds = 10.0)

    @Test
    fun theRightNoteOnTheBeatIsAHitWithItsTiming() {
        val results = judge().judge(Heard(10.1, openE, Pluck(10.02, rise = 5.0)))

        assertEquals(1, results.size)
        assertEquals(0, results.single().noteIndex)
        assertEquals(0.02, results.single().offsetSeconds!!, 1e-9)
    }

    @Test
    fun aWrongNoteIsNotAHitAndMayStillBeCorrected() {
        val judge = judge()

        assertTrue(judge.judge(Heard(10.05, midi = 30, pluck = Pluck(10.0, 5.0))).isEmpty())
        assertEquals(0, judge.judge(Heard(10.14, openE, Pluck(10.1, 5.0))).single().noteIndex)
    }

    @Test
    fun aNoteNobodyPlayedIsMissedOnceItsMomentHasPassed() {
        val judge = judge()

        assertTrue(judge.judge(Heard(10.2, midi = null)).isEmpty())
        val missed = judge.judge(Heard(10.5, midi = null)).single()
        assertEquals(0, missed.noteIndex)
        assertEquals(null, missed.offsetSeconds)
    }

    @Test
    fun aStringStillRingingDoesNotPlayTheNextNoteForYou() {
        val judge = judge()
        judge.judge(Heard(10.1, openE, Pluck(10.0, 5.0)))

        assertTrue(judge.judge(Heard(11.05, openE, Pluck(10.95, rise = 1.02))).isEmpty())
        assertEquals(null, judge.judge(Heard(11.4, midi = null)).single().offsetSeconds)
    }

    @Test
    fun aFaintSecondPluckIsGivenTheBenefitOfTheDoubt() {
        val judge = judge()
        judge.judge(Heard(10.1, openE, Pluck(10.0, 5.0)))

        assertTrue(judge.judge(Heard(11.05, openE, Pluck(11.0, rise = 1.2))).isEmpty())
        assertEquals(1, judge.judge(Heard(11.27, openE, Pluck(11.0, rise = 1.2))).single().noteIndex)
    }

    @Test
    fun everyNoteIsJudgedExactlyOnce() {
        val judge = judge()
        val moments = (0..150).map { 9.8 + it * 0.02 }

        val results = moments.flatMap { judge.judge(Heard(it, openE, Pluck(it - 0.03, 5.0))) }

        assertEquals(listOf(0, 1, 2), results.map { it.noteIndex })
        assertTrue(judge.isFinished)
        assertEquals(TurnScore(hits = 2, notes = 3), judge.score)
    }

    @Test
    fun aWarmUpReachesFurtherSoAnUnknownDelayStillCounts() {
        val late = Heard(10.4, openE, Pluck(10.3, 5.0))

        assertTrue(judge().judge(late).none { it.offsetSeconds != null })
        assertEquals(0.3, RiffJudge(riff, pulse, 10.0, reachSeconds = 0.4).judge(late).single().offsetSeconds!!, 1e-9)
    }
}
