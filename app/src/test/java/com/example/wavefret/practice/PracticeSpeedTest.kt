package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class PracticeSpeedTest {

    private val lesson = Exercise("Scale", BassTunings.STANDARD, 70, listOf(TabNote(0, 0), TabNote(0, 3)), noteOnsetsMillis = listOf(100, 600))

    private fun run(speed: PracticeSpeed, score: Int, mode: PracticeMode = PracticeMode.TEMPO, title: String = "Scale") =
        PracticeResult(speed.resultTitle(title), mode, score, hitCount = 0, missCount = 0, completedAtMillis = 0)

    @Test
    fun aSlowerSpeedStretchesTheWholeLessonAndKeepsItsNotes() {
        val slow = PracticeSpeed.SLOW.applyTo(lesson)

        assertEquals(35, slow.tempoBpm)
        assertEquals(listOf(200L, 1_200L), slow.noteOnsetsMillis)
        assertEquals(lesson.notes, slow.notes)
        assertEquals(53, PracticeSpeed.MEDIUM.applyTo(lesson).tempoBpm)
        assertSame(lesson, PracticeSpeed.FULL.applyTo(lesson))
    }

    @Test
    fun aLessonNeverPlayedInTimeStartsSlow() {
        assertEquals(PracticeSpeed.SLOW, PracticeSpeed.startingFor("Scale", emptyList()))
        assertEquals(PracticeSpeed.SLOW, PracticeSpeed.startingFor("Scale", listOf(run(PracticeSpeed.FULL, 100, PracticeMode.WAIT))))
    }

    /** The player who asked for this had already tried the full speed and found it too quick. */
    @Test
    fun aRoughRunAtFullSpeedStillStartsSlow() {
        assertEquals(PracticeSpeed.SLOW, PracticeSpeed.startingFor("Scale", listOf(run(PracticeSpeed.FULL, 40))))
    }

    /** One good run can be luck. */
    @Test
    fun threeGoodRunsMoveTheStartingSpeedUpAndABadDayNeverMovesItDown() {
        val passedSlow = List(3) { run(PracticeSpeed.SLOW, 85) } + run(PracticeSpeed.SLOW, 20)

        assertEquals(PracticeSpeed.SLOW, PracticeSpeed.startingFor("Scale", passedSlow.drop(1)))
        assertEquals(PracticeSpeed.MEDIUM, PracticeSpeed.startingFor("Scale", passedSlow))
        assertEquals(PracticeSpeed.FULL, PracticeSpeed.startingFor("Scale", passedSlow + List(3) { run(PracticeSpeed.MEDIUM, 80) }))
        assertEquals(PracticeSpeed.FULL, PracticeSpeed.startingFor("Scale", listOf(run(PracticeSpeed.FULL, 90))))
        assertEquals("other lessons don't count", PracticeSpeed.SLOW, PracticeSpeed.startingFor("Riff", passedSlow))
    }

    /** Earlier versions moved on after one good run; nobody is sent back for that. */
    @Test
    fun aSpeedAlreadyReachedIsKept() {
        val movedOn = listOf(run(PracticeSpeed.SLOW, 85), run(PracticeSpeed.MEDIUM, 40))

        assertEquals(PracticeSpeed.MEDIUM, PracticeSpeed.startingFor("Scale", movedOn))
    }

    @Test
    fun slowRunsAreKeptApartFromTheLessonsOwnScore() {
        assertEquals("Scale", PracticeSpeed.FULL.resultTitle("Scale"))
        assertEquals(3, PracticeSpeed.entries.map { it.resultTitle("Scale") }.distinct().size)
    }

    @Test
    fun afterThreeGoodRunsTheNextSpeedIsSuggested() {
        assertNull(PracticeSpeed.SLOW.suggestedAfter(80, goodRuns = 2))
        assertEquals(PracticeSpeed.MEDIUM, PracticeSpeed.SLOW.suggestedAfter(80, goodRuns = 3))
        assertEquals(PracticeSpeed.FULL, PracticeSpeed.MEDIUM.suggestedAfter(95, goodRuns = 4))
        assertEquals(PracticeSpeed.MEDIUM, PracticeSpeed.FULL.suggestedAfter(45, goodRuns = 0))
        assertNull("nothing faster", PracticeSpeed.FULL.suggestedAfter(100, goodRuns = 3))
        assertNull("nothing slower", PracticeSpeed.SLOW.suggestedAfter(10, goodRuns = 0))
        assertNull("nearly there, so once more", PracticeSpeed.MEDIUM.suggestedAfter(70, goodRuns = 3))
    }

    @Test
    fun goodRunsAreCountedForThisLessonAndSpeed() {
        val results = listOf(run(PracticeSpeed.SLOW, 85), run(PracticeSpeed.SLOW, 79), run(PracticeSpeed.MEDIUM, 90), run(PracticeSpeed.SLOW, 90, title = "Riff"))

        assertEquals(1, PracticeSpeed.SLOW.goodRuns("Scale", results))
    }

    @Test
    fun anUnevenRunIsNoGoodRunAndNeverLeadsToAFasterSpeed() {
        val results = List(3) { run(PracticeSpeed.SLOW, 100).copy(isSteady = false) }

        assertEquals(0, PracticeSpeed.SLOW.goodRuns("Scale", results))
        assertEquals(PracticeSpeed.SLOW, PracticeSpeed.startingFor("Scale", results))
        assertNull(PracticeSpeed.SLOW.suggestedAfter(100, goodRuns = 3, isSteady = false))
        assertEquals("too fast is still too fast", PracticeSpeed.SLOW, PracticeSpeed.MEDIUM.suggestedAfter(40, goodRuns = 0, isSteady = false))
    }
}
