package com.example.wavefret.practice.chords

import com.example.wavefret.practice.BuiltInExercises
import com.example.wavefret.practice.LessonTimeline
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

    @Test
    fun everyKindOfChordHasALesson() {
        val lessons = ChordTabs.all.map(TabTextParser(BassTunings.STANDARD)::parse)
        val taught = lessons.flatMap { it.notes }.filter { it.isChord }.map(::intervals).toSet()

        assertEquals(emptyList<ChordShape>(), ChordShape.entries.filter { it.semitones !in taught })
        assertTrue("and one slides", lessons.any { lesson -> lesson.notes.indices.any { lesson.notes[it].isChord && lesson.arrivalAt(it) != null } })
        for (lesson in lessons) {
            assertEquals("${lesson.title}: every mark can be played", lesson.notes.count { it.arrival != null }, lesson.notes.indices.count { lesson.arrivalAt(it) != null })
            assertEquals("${lesson.title}: whole bars", 0.0, LessonTimeline(lesson).totalBeats % lesson.rhythm!!.barBeats!!, 0.0)
        }
    }

    /** The same notes as high up the E string, where a beginner's hand can reach them. */
    @Test
    fun chordsAreAsNearTheOpenStringsAsTheyCan() {
        assertEquals("A", TabNote(1, 0, listOf(TabNote(2, 2))), ChordShape.FIFTH.on(9))
        assertEquals("C", TabNote(1, 3, listOf(TabNote(2, 5))), ChordShape.FIFTH.on(0))
        assertEquals("D", TabNote(2, 0, listOf(TabNote(3, 2))), ChordShape.FIFTH.on(2))
        assertEquals("G", TabNote(0, 3, listOf(TabNote(1, 5))), ChordShape.FIFTH.on(7))
        assertEquals("a chord of the E and G strings stays there", 0, ChordShape.MINOR_TENTH.on(0).stringIndex)
    }
}
