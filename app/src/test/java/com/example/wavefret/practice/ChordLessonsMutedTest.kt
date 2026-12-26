package com.example.wavefret.practice

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Chords from a player who mutes the strings between them, as many do without meaning to. */
class ChordLessonsMutedTest : PluckedLessons() {

    @Test
    fun everyMutedChordCountsOnce() = runTest {
        for (chordLesson in lessons.filter { candidate -> candidate.notes.any { it.isChord } }) {
            lesson = chordLesson
            for (heldSeconds in listOf(0.35, 0.6)) {
                val plucks = List(lesson.noteCount) { Pluck(0.5 + it * 0.8, it, heldSeconds) }
                assertEachPluckCountsOnce(plucks, isTempo = false, "${lesson.title} held $heldSeconds s")
            }
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    /** One string of the chord alone must not pass for it. */
    @Test
    fun theLowestNoteAloneIsNotTheChord() = runTest {
        lesson = lessons.first { it.title == "Two-note chords" }

        assertEquals(emptyList<Double>(), hitTimes(listOf(Pluck(0.5, 0, 3.0, playedInstead = lesson.notes.first().copy(chordTones = emptyList()))), isTempo = false))
    }
}
