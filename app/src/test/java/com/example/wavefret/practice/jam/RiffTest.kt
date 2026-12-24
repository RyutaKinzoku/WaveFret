package com.example.wavefret.practice.jam

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.LessonTimeline
import com.example.wavefret.practice.TabNote
import com.example.wavefret.practice.TabTextParser
import com.example.wavefret.practice.TabTextWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RiffTest {

    private val riff = riffOf(
        RiffNote(step = 0, lengthSteps = 2, tabNote = TabNote(0, 0)),
        RiffNote(step = 3, lengthSteps = 1, tabNote = TabNote(0, 3)),
        RiffNote(step = 4, lengthSteps = 2, tabNote = TabNote(1, 0)),
        RiffNote(step = 8, lengthSteps = 2, tabNote = TabNote(0, 0)),
        RiffNote(step = 11, lengthSteps = 1, tabNote = TabNote(0, 3))
    )

    @Test
    fun theSimplerVersionKeepsTheNotesOnTheBeat() {
        assertEquals(listOf(0, 4, 8), riff.simplified().notes.map { it.step })
    }

    @Test
    fun aRiffAlreadyOnTheBeatIsSimplifiedToEveryOtherNote() {
        val onTheBeat = riffOf(*listOf(0, 2, 4, 6).map { RiffNote(it, 2, TabNote(0, 0)) }.toTypedArray())

        assertEquals(listOf(0, 4), onTheBeat.simplified().notes.map { it.step })
    }

    @Test
    fun aRiffWithOneNoteCannotGetSimpler() {
        val single = riffOf(RiffNote(0, 2, TabNote(0, 0)))

        assertEquals(single, single.simplified())
    }

    @Test
    fun aKeptRiffBecomesALessonWithItsRestsAndTwoBarsLong() {
        val lesson = riff.toLesson(tempoBpm = 84)

        val timeline = LessonTimeline(lesson)
        assertEquals("Velvet Elevator", lesson.title)
        assertEquals(84, lesson.tempoBpm)
        assertEquals(listOf(0.0, 1.5, 2.0, 4.0, 5.5), lesson.notes.indices.map(timeline::noteStartBeat))
        assertEquals(8.0, timeline.totalBeats, 0.0)
    }

    @Test
    fun aKeptRiffSurvivesBeingSavedAsText() {
        val lesson = riff.toLesson(tempoBpm = 84)

        assertEquals(lesson, TabTextParser(BassTunings.STANDARD).parse(TabTextWriter().write(lesson)))
    }

    @Test
    fun notesMustBeInOrderAndNotOverlap() {
        assertThrows(IllegalArgumentException::class.java) {
            riffOf(RiffNote(0, 4, TabNote(0, 0)), RiffNote(2, 2, TabNote(0, 0)))
        }
        assertThrows(IllegalArgumentException::class.java) { riffOf(RiffNote(15, 2, TabNote(0, 0))) }
    }
}
