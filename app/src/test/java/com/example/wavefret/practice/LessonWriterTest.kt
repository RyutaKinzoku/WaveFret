package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.StaffPitch.Accidental
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
        assertEquals("another one is a rest of its own", listOf(4.0, 4.0), long.addRest().lesson.rhythm!!.rests.last())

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

    /** An eighth rest, then B flat as an eighth tied to a dotted half: one bar of four, plucked once. */
    @Test
    fun twoNotesTiedAreOnePluck() {
        val firstNote = start.addFirstRest().chooseLength(0.5).select(0).tap(StaffPlace(0, step = 2)).chooseAccidental(Accidental.FLAT).chooseLength(0.5)
        val tied = firstNote.addNote().chooseLength(3.0).tie()

        assertEquals("B flat", 34, midiOf(tied.lesson.notes.single()))
        assertEquals(listOf(3.5), tied.lesson.rhythm?.noteBeats)
        assertEquals(listOf(0.5), tied.lesson.rhythm?.restBeatsBefore)
        assertEquals(listOf(0.5, 3.0), tied.writtenLength().map { it.beats })
        assertEquals("one step to undo", 2, tied.undo().lesson.noteCount)
    }

    @Test
    fun onlyTheSameNoteWithoutARestBetweenIsTied() {
        assertFalse("the first note has none before it", start.canTie)
        assertTrue(start.addNote().canTie)
        assertFalse("another pitch", start.addNote().chooseFret(2).canTie)
        assertFalse("silence between them", start.addRest().addNote().canTie)
        assertFalse("a rest", start.addNote().addRest().canTie)
        assertEquals(2, start.addNote().chooseFret(2).tie().lesson.noteCount)
        val samePitchElsewhere = start.chooseFret(5).addNote().chooseString(1)
        assertEquals("tied to the first, so played where it is", listOf(TabNote(0, 5)), samePitchElsewhere.tie().lesson.notes)
    }

    @Test
    fun theNoteAfterATiedOneHasALengthThatCanBeChosen() {
        val tied = start.chooseLength(0.5).addNote().chooseLength(3.0).tie()

        for (next in listOf(tied.addNote(), tied.tap(StaffPlace(null, stringIndex = 1)))) assertEquals(listOf(3.5, 3.0), next.lesson.rhythm?.noteBeats)
        assertEquals(3.0, tied.addRest().lesson.rhythm!!.restBeatsAtEnd, 0.0)
    }

    @Test
    fun aSongCanStartWithARest() {
        val rest = start.chooseLength(0.5).addFirstRest()

        assertEquals(0, rest.selectedRest)
        assertEquals(listOf(0.5), rest.lesson.rhythm?.restBeatsBefore)
        assertEquals(listOf(2.0), rest.chooseLength(2.0).lesson.rhythm?.restBeatsBefore)
        assertEquals(listOf(0.0), rest.delete().lesson.rhythm?.restBeatsBefore)
    }

    @Test
    fun aNoteIsAddedAfterTheFirstRestOfATimedSong() {
        val timed = start.lesson.copy(noteOnsetsMillis = listOf(1000L))

        assertEquals(listOf(500L, 1000L), LessonWriter(timed).addFirstRest().addNote().lesson.noteOnsetsMillis)
    }

    @Test
    fun aNoteOnTheStaffCanMoveToAnotherString() {
        val d = start.tap(StaffPlace(null, step = 4))
        assertEquals(listOf(TabNote(0, 10), TabNote(1, 5), TabNote(2, 0)), d.places())

        val onA = d.chooseString(1)
        assertEquals(TabNote(1, 5), onA.lesson.notes.last())
        assertEquals("signs keep it there", TabNote(1, 4), onA.chooseAccidental(Accidental.FLAT).lesson.notes.last())
        assertEquals(TabNote(1, 5), onA.chooseAccidental(Accidental.FLAT).chooseAccidental(Accidental.NATURAL).lesson.notes.last())
        assertEquals("the G string has no D that low", onA.lesson, onA.chooseString(3).lesson)
        assertEquals("an open string has nothing lower", TabNote(1, 4), d.chooseAccidental(Accidental.FLAT).lesson.notes.last())
    }

    @Test
    fun aStringTheChordAlreadyUsesIsNotOffered() {
        val chord = start.chooseFret(3).copy(addsToChord = true).tap(StaffPlace(0, stringIndex = 1)).chooseFret(5)

        assertEquals(listOf(TabNote(1, 5), TabNote(2, 0)), chord.places())
    }

    /** The bar a player copied: an eighth rest, an eighth note, a quarter rest and a half rest. */
    @Test
    fun restsFollowEachOtherInTheOrderTheyAreWritten() {
        val bar = start.chooseLength(0.5).addFirstRest().select(0).addRest().chooseLength(1.0).addRest().chooseLength(2.0)

        assertEquals(listOf(listOf(0.5), listOf(1.0, 2.0)), bar.lesson.rhythm!!.rests)
        assertEquals(4.0, LessonTimeline(bar.lesson).totalBeats, 0.0)
        assertEquals("three rests to see and tap", listOf(0.5, 1.0, 2.0), LessonTimeline(bar.lesson).rests.map { it.beats })
        assertEquals("they are saved", bar.lesson, TabTextParser(BassTunings.STANDARD).parse(TabTextWriter().write(bar.lesson)))
    }

    @Test
    fun oneRestOfSeveralIsChangedOrDeletedAlone() {
        val rests = start.addRest().chooseLength(1.0).addRest().chooseLength(2.0).addRest().chooseLength(0.5)
        val middle = rests.tap(StaffPlace(null, restBefore = 1, restPart = 1))

        assertEquals("its own length", 2.0, middle.noteBeats, 0.0)
        assertEquals(listOf(2.0), middle.writtenLength().map { it.beats })
        assertEquals(listOf(1.0, 4.0, 0.5), middle.chooseLength(4.0).lesson.rhythm!!.rests.last())
        assertEquals(listOf(1.0, 0.5), middle.delete().lesson.rhythm!!.rests.last())
        assertEquals("the rest before it is next", 1 to 0, middle.delete().run { selectedRest to selectedRestPart })
        assertEquals(listOf(1.0, 2.0, 2.0, 0.5), middle.addRest().lesson.rhythm!!.rests.last())
        assertEquals(listOf(listOf(), listOf(1.0, 2.0), listOf(0.5)), middle.addNote().lesson.rhythm!!.rests)
    }

    @Test
    fun aRestIsAddedRightAfterTheSelectedNote() {
        val later = start.addRest().chooseLength(4.0).select(0).addRest()

        assertEquals(listOf(1.0, 4.0), later.lesson.rhythm!!.rests.last())
        assertEquals(1 to 0, later.run { selectedRest to selectedRestPart })
    }
}
