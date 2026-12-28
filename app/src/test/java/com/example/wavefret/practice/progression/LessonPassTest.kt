package com.example.wavefret.practice.progression

import com.example.wavefret.practice.PracticeSpeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonPassTest {

    private fun run(
        notes: Int = 16, misses: Int = 0, isSteady: Boolean = true, mode: PracticeMode = PracticeMode.TEMPO,
        speed: PracticeSpeed = PracticeSpeed.MEDIUM, day: Long = TODAY
    ) = PracticeResult(
        speed.resultTitle("Scale"), mode, (notes - misses) * 100 / notes, notes - misses, misses, day * MILLIS_PER_DAY + NOON, isSteady
    )

    private fun progress(vararg runs: PracticeResult) = LessonPass.progressOf("Scale", runs.toList(), TODAY)

    /** The microphone misses a note now and then, so a longer lesson may miss a few. */
    @Test
    fun allRightLeavesRoomForWhatTheMicrophoneMisses() {
        assertTrue(LessonPass.isAllRight(run(notes = 16, misses = 1)))
        assertFalse(LessonPass.isAllRight(run(notes = 16, misses = 2)))
        assertEquals(listOf(0, 1, 1, 2, 3), listOf(7, 8, 29, 30, 50).map(LessonPass::missesAllowed))
    }

    @Test
    fun onlyEvenRunsWithTheMetronomeAreAllRight() {
        assertFalse(LessonPass.isAllRight(run(isSteady = false)))
        assertFalse(LessonPass.isAllRight(run(mode = PracticeMode.WAIT)))
        assertFalse("nothing was played", LessonPass.isAllRight(run().copy(hitCount = 0)))
    }

    @Test
    fun threeRunsAtMediumOrFullSpeedPassTheLesson() {
        val twoYesterday = arrayOf(run(day = TODAY - 1), run(day = TODAY - 1, speed = PracticeSpeed.MEDIUM))

        assertFalse(progress(*twoYesterday).isPassed)
        assertTrue(progress(*twoYesterday, run(speed = PracticeSpeed.FULL)).isPassed)
    }

    /** A song played at half speed is not the song yet, and a band does not wait. */
    @Test
    fun slowRunsArePracticeAndDoNotCount() {
        val slow = progress(*Array(3) { run(speed = PracticeSpeed.SLOW, day = TODAY - it) })

        assertEquals(0, slow.dots)
        assertTrue("it was played today all the same", slow.wasPlayedToday)
    }

    @Test
    fun noMoreThanTwoCountPerDay() {
        val today = progress(run(), run(), run())

        assertEquals(2, today.dots)
        assertFalse(today.isPassed)
        assertTrue(today.isDoneForToday)
    }

    @Test
    fun aBadRunTakesNothingAway() {
        assertEquals(1, progress(run(), run(misses = 9), run(isSteady = false)).dots)
    }

    @Test
    fun fourRunsAreEnoughForOneDay() {
        assertFalse(progress(run(misses = 9), run(misses = 9), run(misses = 9)).isDoneForToday)
        assertTrue(progress(run(misses = 9), run(misses = 9), run(misses = 9), run(misses = 9)).isDoneForToday)
        assertFalse("yesterday's don't count", progress(*Array(4) { run(misses = 9, day = TODAY - 1) }).isDoneForToday)
    }

    private companion object {
        const val TODAY = 20_000L
        const val MILLIS_PER_DAY = 86_400_000L
        const val NOON = 43_200_000L
    }

    /** Recorded with the run, so changing the setting later takes nothing back. */
    @Test
    fun anExperiencedPlayersCleanRunAtFullSpeedPassesByItself() {
        val clean = run(speed = PracticeSpeed.FULL).copy(passesAlone = true)

        assertTrue(progress(clean).isPassed)
        assertTrue(progress(clean).isDoneForToday)
        assertTrue(progress(clean.copy(completedAtMillis = clean.completedAtMillis - MILLIS_PER_DAY)).wasPassedBeforeToday)
        assertFalse("uneven", progress(clean.copy(isSteady = false)).isPassed)
        assertFalse("not at full speed", progress(run(speed = PracticeSpeed.MEDIUM).copy(passesAlone = true)).isPassed)
    }
}
