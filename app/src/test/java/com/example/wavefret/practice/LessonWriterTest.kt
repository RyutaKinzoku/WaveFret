package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.StaffPitch.Accidental
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Writing a song by tapping where its notes go. */
class LessonWriterTest {

    private val start = LessonWriter(LessonWriter.newSong("My song"))

    @Test
    fun aNewSongStartsWithOneNoteInFourFour() {
        assertEquals(listOf(TabNote(0, 0)), start.lesson.notes)
        assertEquals(4, start.lesson.rhythm?.beatsPerBar)
    }

    @Test
    fun aTapAfterTheEndAddsANoteOnThatString() {
        val writer = start.chooseLength(0.5).tap(StaffPlace(null, stringIndex = 1))

        assertEquals(listOf(TabNote(0, 0), TabNote(1, 0)), writer.lesson.notes)
        assertEquals("the chosen length stays for the next note", listOf(0.5, 0.5), writer.lesson.rhythm?.noteBeats)
        assertEquals(1, writer.selectedIndex)
    }

    @Test
    fun aTapOnTheStaffAddsThatPitch() {
        val writer = start.tap(StaffPlace(null, step = 4))

        assertEquals("the middle line is D", 38, midiOf(writer.lesson.notes.last()))
    }

    @Test
    fun theSelectedNoteMovesWhereItsColumnIsTapped() {
        val written = start.tap(StaffPlace(null, stringIndex = 2)).chooseFret(5)

        val selected = written.tap(StaffPlace(0, stringIndex = 3))
        assertEquals("the first tap only selects", written.lesson, selected.lesson)
        assertEquals(TabNote(3, 0), selected.tap(StaffPlace(0, stringIndex = 3)).lesson.notes[0])
    }

    @Test
    fun signsRaiseAndLowerTheSelectedNote() {
        val d = start.tap(StaffPlace(null, step = 4))

        assertEquals(39, midiOf(d.chooseAccidental(Accidental.SHARP).lesson.notes.last()))
        assertEquals(37, midiOf(d.chooseAccidental(Accidental.SHARP).chooseAccidental(Accidental.FLAT).lesson.notes.last()))
        assertEquals(38, midiOf(d.chooseAccidental(Accidental.FLAT).chooseAccidental(Accidental.NATURAL).lesson.notes.last()))
    }

    @Test
    fun aNoteBelowTheLowestStringIsNotAdded() {
        assertEquals(start.lesson, start.tap(StaffPlace(null, step = -6)).lesson)
    }

    /** The rest was written before the new note, so it stays before it. */
    @Test
    fun aRestIsWrittenBetweenTwoNotes() {
        val rhythm = start.chooseLength(1.0).addRest().tap(StaffPlace(null, stringIndex = 0)).lesson.rhythm!!

        assertEquals(listOf(0.0, 1.0), rhythm.restBeatsBefore)
        assertEquals(0.0, rhythm.restBeatsAtEnd, 0.0)
    }

    @Test
    fun chordsAreBuiltStringByString() {
        val chord = start.chooseFret(3).copy(addsToChord = true).tap(StaffPlace(0, stringIndex = 3)).chooseFret(4)

        assertEquals(TabNote(0, 3, chordTones = listOf(TabNote(3, 4))), chord.lesson.notes.single())
        assertEquals("tapped again, the string is left out", TabNote(0, 3), chord.tap(StaffPlace(0, stringIndex = 3)).lesson.notes.single())
    }

    @Test
    fun everyEditCanBeUndone() {
        val edited = start.tap(StaffPlace(null, stringIndex = 1)).chooseFret(2)

        assertEquals(TabNote(1, 0), edited.undo().lesson.notes.last())
        assertEquals(start.lesson, edited.undo().undo().lesson)
        assertEquals("nothing left to undo", start.lesson, edited.undo().undo().undo().lesson)
    }

    @Test
    fun deletingTheLastNoteWrittenSelectsTheOneBefore() {
        val writer = start.tap(StaffPlace(null, stringIndex = 1)).delete()

        assertEquals(0, writer.selectedIndex)
        assertEquals("the only note stays", 1, writer.delete().lesson.noteCount)
    }

    @Test
    fun theBarCanHaveThreeBeats() {
        assertEquals(3, start.chooseMeter(3, 4).lesson.rhythm?.beatsPerBar)
    }

    /** A recorded song's own timing is not overwritten by adding a note to it. */
    @Test
    fun aRecordedSongKeepsItsTiming() {
        val recorded = Exercise("Song", BassTunings.STANDARD, 60, listOf(TabNote(0, 0)), noteOnsetsMillis = listOf(0L))
        val lesson = LessonWriter(recorded).tap(StaffPlace(null, stringIndex = 1)).lesson

        assertEquals(listOf(0L, 1000L), lesson.noteOnsetsMillis)
        assertNull(lesson.rhythm)
    }

    private fun midiOf(note: TabNote): Int = listOf(28, 33, 38, 43)[note.stringIndex] + note.fret

    @Test
    fun theNextNoteIsOneTapAway() {
        val writer = start.chooseFret(3).chooseLength(0.5).addNote()

        assertEquals("the same place, ready to be moved", listOf(TabNote(0, 3), TabNote(0, 3)), writer.lesson.notes)
        assertEquals(listOf(0.5, 0.5), writer.lesson.rhythm?.noteBeats)
        assertEquals(1, writer.selectedIndex)
        assertEquals(listOf(TabNote(0, 3), TabNote(0, 5)), writer.chooseFret(5).lesson.notes)
    }

    @Test
    fun aNoteIsAddedAfterTheSelectedOne() {
        val three = start.addNote().chooseFret(1).addNote().chooseFret(2)

        assertEquals(listOf(0, 7, 1, 2), three.select(0).addNote().chooseFret(7).lesson.notes.map { it.fret })
    }

    @Test
    fun aRestHasItsOwnLength() {
        val rest = start.addRest()
        assertEquals("the rest is selected", 1, rest.selectedRest)

        val long = rest.chooseLength(4.0)
        assertEquals(4.0, long.lesson.rhythm!!.restBeatsAtEnd, 0.0)
        assertEquals("the note keeps its length", listOf(1.0), long.lesson.rhythm?.noteBeats)
        assertEquals("another one makes it longer", 8.0, long.addRest().lesson.rhythm!!.restBeatsAtEnd, 0.0)

        val next = long.addNote()
        assertEquals(listOf(0.0, 4.0), next.lesson.rhythm?.restBeatsBefore)
        assertEquals("as long as the note before the rest", listOf(1.0, 1.0), next.lesson.rhythm?.noteBeats)
        assertNull(next.selectedRest)
    }

    @Test
    fun aRestIsSelectedChangedAndDeletedLikeANote() {
        val written = start.addRest().addNote()
        val rest = written.tap(StaffPlace(null, stringIndex = 2, restBefore = 1))

        assertEquals(1, rest.selectedRest)
        assertEquals(listOf(0.0, 1.5), rest.chooseLength(1.5).lesson.rhythm?.restBeatsBefore)
        assertEquals(listOf(0.0, 0.0), rest.delete().lesson.rhythm?.restBeatsBefore)
        assertNull(rest.delete().selectedRest)
        assertNull("a tap on the note lets go of the rest", rest.tap(StaffPlace(0, stringIndex = 0)).selectedRest)
        assertEquals("a note added in the middle comes after the rest", listOf(0.0, 1.0, 0.0), rest.addNote().lesson.rhythm?.restBeatsBefore)
    }

    @Test
    fun aBarCanCountEighths() {
        val rhythm = start.chooseMeter(7, 8).lesson.rhythm!!
        assertEquals(7 to 8, rhythm.beatsPerBar to rhythm.beatUnit)
        assertEquals("tapping the rhythm keeps the bars", 8, LessonEditor(start.chooseMeter(7, 8).lesson).applyTappedRhythm(0, LessonRhythm.oneBeatPerNote(1)).lesson.rhythm?.beatUnit)
    }
}
