package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** What can be written on a note besides its string and fret, and how it is kept. */
class NotationTest {

    private val tuning = BassTunings.STANDARD
    private val rhythm = LessonRhythm.oneBeatPerNote(8).copy(beatsPerBar = 4)
    private val song = Exercise("Song", tuning, 100, List(8) { TabNote(1, 5) }, rhythm = rhythm)

    private fun Exercise.with(noteIndex: Int, notation: Notation) =
        copy(notes = notes.mapIndexed { index, note -> if (index == noteIndex) note.copy(notation = notation) else note })

    private fun marked(vararg marks: NoteMark) = Notation(marks = marks.toSet())

    private fun savedAndOpened(exercise: Exercise) = TabTextParser(tuning).parse(TabTextWriter().write(exercise))

    @Test
    fun everyMarkSurvivesBeingSaved() {
        for (mark in NoteMark.entries) {
            val written = song.with(2, marked(mark))
            assertEquals(written, savedAndOpened(written))
        }
    }

    @Test
    fun chordNamesLyricsTemposAndRepeatsSurviveBeingSaved() {
        val written = song
            .with(0, Notation(startsRepeat = true, chordName = "F#m7/C#", lyric = "Feliz cumpleaños, 100% = tú # + más"))
            .with(5, Notation(marks = setOf(NoteMark.SLAP, NoteMark.ACCENT), repeatTimes = 3, tempoBpm = 72))

        assertEquals(written, savedAndOpened(written))
    }

    @Test
    fun aSongWithoutMarksIsSavedAsBefore() {
        assertFalse(TabTextWriter().write(song).contains("mark"))
    }

    @Test
    fun brokenMarksInAFileAreRefused() {
        val text = TabTextWriter().write(song)
        for (line in listOf("mark: 9 slap", "mark: 0 slap", "mark: x slap", "mark: 1 shout", "mark: 1 tempo=0", "mark: 1 tempo=9999", "mark: 1 repeat-end=1", "mark: 1 repeat-end=99", "mark: 1 chord=%zz", "mark: 1 lyric=" + "a".repeat(500))) {
            assertThrows(line, TabParseException::class.java) { TabTextParser(tuning).parse("$text$line\n") }
        }
    }

    @Test
    fun aHarmonicSoundsHigherThanItsFret() {
        val open = TabNote(1, 0).expectedFrequencyHz(tuning)
        for ((fret, multiple) in mapOf(12 to 2, 7 to 3, 5 to 4)) {
            val harmonic = TabNote(1, fret, notation = marked(NoteMark.HARMONIC))
            assertEquals(open * multiple, harmonic.expectedFrequencyHz(tuning), 0.01)
            assertEquals(open * multiple, harmonic.allTones.single().expectedFrequencyHz(tuning), 0.01)
        }
    }

    @Test
    fun aMarkThatCannotBePlayedThereIsKeptButHasNoEffect() {
        val moved = TabNote(1, 6, notation = marked(NoteMark.HARMONIC))
        assertTrue(moved.marks.isEmpty())
        assertEquals(TabNote(1, 6).expectedFrequencyHz(tuning), moved.expectedFrequencyHz(tuning), 0.01)
        assertTrue(TabNote(1, 0, notation = marked(NoteMark.FULL_BEND)).marks.isEmpty())
    }

    @Test
    fun marksThatExcludeEachOtherReplaceEachOther() {
        val slapped = Notation().toggle(NoteMark.SLAP)
        assertEquals(setOf(NoteMark.POP), slapped.toggle(NoteMark.POP).marks)
        assertEquals(setOf(NoteMark.DEAD), marked(NoteMark.FULL_BEND).toggle(NoteMark.DEAD).marks)
        assertEquals(setOf(NoteMark.SLAP, NoteMark.DEAD), slapped.toggle(NoteMark.DEAD).marks)
        assertEquals(emptySet<NoteMark>(), slapped.toggle(NoteMark.SLAP).marks)
    }

    @Test
    fun nothingSlidesToOrFromADeadNote() {
        val slide = song.copy(notes = listOf(TabNote(1, 5), TabNote(1, 7, arrival = Arrival.SLIDE)), rhythm = null)
        assertEquals(Arrival.SLIDE, slide.arrivalAt(1))
        assertNull(slide.with(0, marked(NoteMark.DEAD)).arrivalAt(1))
        assertNull(slide.copy(notes = listOf(slide.notes[0], slide.notes[1].copy(notation = marked(NoteMark.DEAD)))).arrivalAt(1))
    }

    @Test
    fun movingANoteKeepsWhatIsWrittenOnIt() {
        val notation = Notation(marks = setOf(NoteMark.SLAP), chordName = "Am", startsRepeat = true)
        val moved = LessonEditor(song.with(4, notation)).changeNote(4, TabNote(0, 3)).lesson
        assertEquals(TabNote(0, 3, notation = notation), moved.notes[4])
    }

    @Test
    fun deletingANoteLeavesItsBarsSignsOnAnotherNoteOfTheBar() {
        val written = song.with(4, Notation(marks = setOf(NoteMark.SLAP), chordName = "Am", lyric = "la", tempoBpm = 90, startsRepeat = true))
        val next = LessonEditor(written).deleteNote(4).lesson
        assertEquals(Notation(chordName = "Am", tempoBpm = 90, startsRepeat = true), next.notes[4].notation)

        val last = LessonEditor(song.with(3, Notation(repeatTimes = 2))).deleteNote(3).lesson
        assertEquals(2, last.notes[2].notation.repeatTimes)
        assertNull(last.notes[3].notation.repeatTimes)
    }

    @Test
    fun tyingANoteKeepsItsBarsSigns() {
        val tied = LessonEditor(song.with(5, Notation(repeatTimes = 2, chordName = "D"))).tieToPrevious(5).lesson
        assertEquals(2, tied.notes[5].notation.repeatTimes)
    }

    @Test
    fun aCopiedBarDoesNotCopyRepeatSignsOrTempos() {
        val written = song.with(4, Notation(marks = setOf(NoteMark.POP), startsRepeat = true, repeatTimes = 2, tempoBpm = 90))
        val copy = BarRepeater(written).repeat(slot = 4).lesson
        assertEquals(marked(NoteMark.POP), copy.notes[8].notation)
    }
}
