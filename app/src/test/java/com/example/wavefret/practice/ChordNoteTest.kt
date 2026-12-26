package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.songimport.AsciiTabParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Notes plucked together stay together, from the tab they come in to the file they are kept in. */
class ChordNoteTest {

    private val tenth = TabNote(0, 3, chordTones = listOf(TabNote(3, 4)))
    private val lesson = Exercise(
        "Tenths", BassTunings.STANDARD, 80, listOf(tenth, TabNote(1, 0), tenth),
        rhythm = LessonRhythm(listOf(1.0, 1.0, 2.0), listOf(0.0, 0.0, 0.0), beatsPerBar = 4)
    )

    @Test
    fun aChordKnowsEveryNoteInItLowestFirst() {
        assertTrue(tenth.isChord)
        assertFalse(TabNote(0, 3).isChord)
        assertEquals(listOf(TabNote(0, 3), TabNote(3, 4)), tenth.allTones)
    }

    @Test
    fun oneStringCannotPlayTwoNotesAtOnce() {
        assertThrows(IllegalArgumentException::class.java) { TabNote(1, 3, chordTones = listOf(TabNote(1, 5))) }
        assertThrows("the lowest string comes first", IllegalArgumentException::class.java) { TabNote(1, 3, chordTones = listOf(TabNote(0, 5))) }
    }

    @Test
    fun aChordNeedsStringsTheBassHas() {
        assertThrows(IllegalArgumentException::class.java) {
            Exercise("Five", BassTunings.STANDARD, 80, listOf(TabNote(0, 0, chordTones = listOf(TabNote(4, 0)))))
        }
    }

    @Test
    fun chordsSurviveBeingStored() {
        val text = TabTextWriter().write(lesson)

        assertTrue(text, text.contains("E3+G4 A0 E3+G4"))
        assertEquals(lesson, TabTextParser(BassTunings.STANDARD).parse(text))
    }

    @Test
    fun chordsSurviveBeingCutOutOfASong() = assertEquals(listOf(TabNote(1, 0), tenth), lesson.excerpt(1..2).notes)

    @Test
    fun aTabKeepsItsChords() {
        val tab = "G|-4-----|\nD|-----2-|\nA|---0-2-|\nE|-3-----|"

        assertEquals(listOf(tenth, TabNote(1, 0), TabNote(1, 2, chordTones = listOf(TabNote(2, 2)))), AsciiTabParser(BassTunings.STANDARD).parse("T", tab).notes)
    }
}
