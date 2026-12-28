package com.example.wavefret.practice

import com.example.wavefret.practice.progression.LessonProgress
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonVerdictTest {

    private fun verdict(
        speed: PracticeSpeed = PracticeSpeed.MEDIUM, misses: Int = 0, isSteady: Boolean = true, mode: PracticeMode = PracticeMode.TEMPO,
        before: LessonProgress = LessonProgress(), after: LessonProgress = LessonProgress(dotsToday = 1, runsToday = 1)
    ) = LessonVerdict.of(PracticeResult("Scale", mode, (16 - misses) * 100 / 16, 16 - misses, misses, 0, isSteady), speed, before, after)

    @Test
    fun oneAllRightSlowRunLeadsToTheMediumSpeedAndItStaysThere() {
        val slow = verdict(PracticeSpeed.SLOW, after = LessonProgress(runsToday = 1))

        assertEquals(LessonOutcome.READY_FOR_SPEED, slow.outcome)
        assertEquals(PracticeSpeed.MEDIUM, slow.nextSpeed)
        assertEquals(LessonOutcome.ALL_RIGHT, verdict(PracticeSpeed.MEDIUM).outcome)
        assertNull(verdict(PracticeSpeed.MEDIUM).nextSpeed)
    }

    /** Playing every note right must never leave the player with nothing else to try. */
    @Test
    fun unevenTimingLeadsToASlowerSpeed() {
        val uneven = verdict(PracticeSpeed.MEDIUM, isSteady = false, after = LessonProgress(runsToday = 1))

        assertEquals(LessonOutcome.UNEVEN, uneven.outcome)
        assertEquals(PracticeSpeed.SLOW, uneven.nextSpeed)
        assertNull("nothing slower", verdict(PracticeSpeed.SLOW, isSteady = false, after = LessonProgress(runsToday = 1)).nextSpeed)
    }

    @Test
    fun aRunThatFellApartWasTooFast() {
        assertEquals(PracticeSpeed.SLOW, verdict(misses = 9, after = LessonProgress(runsToday = 1)).nextSpeed)
        assertEquals(LessonOutcome.MISSED, verdict(misses = 3, after = LessonProgress(runsToday = 1)).outcome)
        assertNull(verdict(misses = 3, after = LessonProgress(runsToday = 1)).nextSpeed)
    }

    @Test
    fun theThirdRunPassesTheLessonAndMovesOn() {
        val passed = verdict(before = LessonProgress(dotsBeforeToday = 2), after = LessonProgress(dotsBeforeToday = 2, dotsToday = 1, runsToday = 1))

        assertEquals(LessonOutcome.PASSED, passed.outcome)
        assertTrue(passed.movesOn)
    }

    @Test
    fun theAppSaysWhenItIsEnoughForToday() {
        assertFalse(verdict().movesOn)
        assertTrue(verdict(before = LessonProgress(dotsToday = 1, runsToday = 1), after = LessonProgress(dotsToday = 2, runsToday = 2)).movesOn)
        assertTrue(verdict(misses = 9, after = LessonProgress(runsToday = 4)).movesOn)
    }

    @Test
    fun findingTheNotesLeadsToTheMetronome() {
        assertEquals(LessonOutcome.NOTES_FOUND, verdict(PracticeSpeed.FULL, mode = PracticeMode.WAIT, after = LessonProgress()).outcome)
    }

    @Test
    fun aPassedLessonCanStillGetFaster() {
        val passed = LessonProgress(dotsBeforeToday = 3)

        assertEquals(PracticeSpeed.FULL, verdict(before = passed, after = passed).nextSpeed)
        assertTrue(verdict(PracticeSpeed.FULL, before = passed, after = passed).movesOn)
    }

    /** One clean run at full speed is what passes a lesson for them, so that is where medium leads. */
    @Test
    fun anExperiencedPlayerGoesFromMediumStraightToFull() {
        val clean = PracticeResult("Scale", PracticeMode.TEMPO, 100, 16, 0, 1)
        val oneDot = LessonProgress(dotsToday = 1, runsToday = 1)

        assertEquals(PracticeSpeed.FULL, LessonVerdict.of(clean, PracticeSpeed.MEDIUM, LessonProgress(), oneDot, isExperienced = true).nextSpeed)
        assertNull(LessonVerdict.of(clean, PracticeSpeed.MEDIUM, LessonProgress(), oneDot).nextSpeed)
    }
}
