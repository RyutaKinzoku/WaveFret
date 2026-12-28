package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class PracticeSpeedTest {

    private val lesson = Exercise("Scale", BassTunings.STANDARD, 70, listOf(TabNote(0, 0), TabNote(0, 3)), noteOnsetsMillis = listOf(100, 600))

    private fun run(speed: PracticeSpeed, score: Int, mode: PracticeMode = PracticeMode.TEMPO, title: String = "Scale", day: Long = 0) =
        PracticeResult(speed.resultTitle(title), mode, score, hitCount = score, missCount = 100 - score, completedAtMillis = day * 86_400_000L)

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

    @Test
    fun oneAllRightRunMovesTheStartingSpeedUpAndABadDayNeverMovesItDown() {
        val slowDone = listOf(run(PracticeSpeed.SLOW, 100), run(PracticeSpeed.SLOW, 20))

        assertEquals(PracticeSpeed.MEDIUM, PracticeSpeed.startingFor("Scale", slowDone))
        assertEquals("not all right", PracticeSpeed.SLOW, PracticeSpeed.startingFor("Scale", listOf(run(PracticeSpeed.SLOW, 85))))
        assertEquals("other lessons don't count", PracticeSpeed.SLOW, PracticeSpeed.startingFor("Riff", slowDone))
    }

    @Test
    fun aLessonStaysAtMediumUntilItIsPassed() {
        val twice = List(2) { run(PracticeSpeed.MEDIUM, 100) }

        assertEquals(PracticeSpeed.MEDIUM, PracticeSpeed.startingFor("Scale", twice))
        assertEquals(PracticeSpeed.FULL, PracticeSpeed.startingFor("Scale", twice + run(PracticeSpeed.MEDIUM, 100, day = 3)))
        assertEquals("already plays it", PracticeSpeed.FULL, PracticeSpeed.startingFor("Scale", listOf(run(PracticeSpeed.FULL, 100))))
    }

    @Test
    fun slowRunsAreKeptApartFromTheLessonsOwnScore() {
        assertEquals("Scale", PracticeSpeed.FULL.resultTitle("Scale"))
        assertEquals(3, PracticeSpeed.entries.map { it.resultTitle("Scale") }.distinct().size)
    }

    @Test
    fun anExperiencedPlayerStartsAtFullSpeed() =
        assertEquals(PracticeSpeed.FULL, PracticeSpeed.startingFor("Scale", emptyList(), isExperienced = true))
}
