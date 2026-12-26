package com.example.wavefret.practice.chords

import com.example.wavefret.practice.BuiltInExercises
import com.example.wavefret.practice.TabNote
import com.example.wavefret.practice.TabTextParser
import com.example.wavefret.common.music.BassTunings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChordShapeTest {

    private val openStrings = listOf(28, 33, 38, 43)

    private fun intervals(chord: TabNote) = chord.allTones.map { openStrings[it.stringIndex] + it.fret }.let { midis -> midis.map { it - midis.first() } }

    @Test
    fun everyShapeHasItsNotesOnEveryRoot() {
        for (shape in ChordShape.entries) for (root in 0..11) {
            val chord = shape.on(root)
            assertEquals("$shape on $root", shape.semitones, intervals(chord))
            assertEquals(root, (openStrings[chord.stringIndex] + chord.fret) % 12)
            val fretted = chord.allTones.map { it.fret }.filter { it > 0 }
            assertTrue("$shape on $root is out of a hand's reach: $chord", (fretted.maxOrNull() ?: 0) - (fretted.minOrNull() ?: 0) <= 2)
        }
    }

    @Test
    fun aGMajorTenthIsWhereBassPlayersPutIt() {
        assertEquals(TabNote(0, 3, listOf(TabNote(3, 4))), ChordShape.MAJOR_TENTH.on(7))
    }

    @Test
    fun theChordLessonsAreInTheLibrary() {
        val lessons = BuiltInExercises(TabTextParser(BassTunings.STANDARD)).all().filter { lesson -> lesson.notes.any { it.isChord } }

        assertEquals(ChordTabs.titles, lessons.map { it.title })
    }
}
