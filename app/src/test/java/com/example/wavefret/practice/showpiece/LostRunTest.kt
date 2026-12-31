package com.example.wavefret.practice.showpiece

import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A run without the tab that fell apart: the click went on without the player. */
class LostRunTest {

    private val title = "Riff"
    private val atLastStep = Showpiece(title, stepsDone = 3)

    private fun run(score: Int, name: String = title, hits: Int = score / 4, mode: PracticeMode = PracticeMode.TEMPO) =
        PracticeResult(name, mode, score, hitCount = hits, missCount = 25 - hits, completedAtMillis = 0)

    private val memorized = run(70, title + PracticeResult.MEMORIZED_SUFFIX, mode = PracticeMode.WAIT)

    private fun after(vararg runsToday: PracticeResult, piece: Showpiece = atLastStep, knowsEverything: Boolean = false) =
        LostRun.of(piece, knowsEverything, runsToday.toList())

    @Test
    fun phrasesComeFirstWhenSomeAreMissing() = assertEquals(LostRun.MEMORIZE, after(run(16)))

    @Test
    fun onceMemorizedTodayItIsEnoughForToday() = assertEquals(LostRun.ENOUGH, after(memorized, run(16)))

    @Test
    fun aSongKnownIsTriedSlowerOnceAndThenItIsEnough() {
        assertEquals(LostRun.SLOWER, after(memorized, run(16), knowsEverything = true))
        assertEquals("not in a row", LostRun.ENOUGH, after(run(16), run(60), run(24, title + PracticeResult.PART_SUFFIX), knowsEverything = true))
        assertEquals("another song does not count", LostRun.SLOWER, after(run(4, "Other"), run(16), knowsEverything = true))
    }

    @Test
    fun onlyACollapseWithoutTheTabCounts() {
        assertNull(after(run(50)))
        assertNull("the tab was there", after(run(16), piece = Showpiece(title, stepsDone = 2)))
        assertNull("a riff learned before has its own card", after(run(16), piece = Showpiece(title, stepsDone = 4)))
        assertNull(after())
    }

    /** Nothing heard at all says more about the microphone than about the player. */
    @Test
    fun silenceIsNotALostRun() = assertNull(after(run(0, hits = 0)))
}
