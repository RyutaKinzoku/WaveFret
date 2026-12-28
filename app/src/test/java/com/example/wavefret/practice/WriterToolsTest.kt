package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.StaffPitch.Accidental
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What makes copying a song from paper quicker: repeated bars, triplets, key signatures and bar numbers. */
class WriterToolsTest {

    private val parser = TabTextParser(BassTunings.STANDARD)
    private val start = LessonWriter(LessonWriter.newSong("My song"))

    private fun writer(tab: String, selected: Int = 0) = LessonWriter(parser.parse(tab)).select(selected)
    private fun LessonWriter.frets() = lesson.notes.map { it.fret }
    private fun LessonWriter.beats() = lesson.rhythm!!.noteBeats
    private fun LessonWriter.rests() = lesson.rhythm!!.rests
    private val none = emptyList<Double>()

    @Test
    fun aBarIsRepeatedAtTheEnd() {
        val copied = writer("A1 A2 /A3 A4\nbeats: 1 1 1 4\nrests: 0 0 0 0.5+0.5 0\nbar: 4", selected = 1).copyBar()

        assertEquals(listOf(1, 2, 3, 4, 1, 2, 3), copied.frets())
        assertEquals(listOf(none, none, none, listOf(0.5, 0.5), none, none, none, listOf(0.5, 0.5)), copied.rests())
        assertEquals(12.0, LessonTimeline(copied.lesson).totalBeats, 1e-6)
        assertEquals("the slide too", Arrival.SLIDE, copied.lesson.arrivalAt(6))
        assertEquals("ready to change the copy", 4, copied.selectedIndex)
        assertEquals("one step to undo", 4, copied.undo().lesson.noteCount)
    }

    @Test
    fun anUnfinishedBarIsFilledWithARestFirst() {
        val copied = writer("A1 A2\nbeats: 1 1\nrests: 0 0 0\nbar: 4").copyBar()

        assertEquals(listOf(none, none, listOf(2.0), none, listOf(2.0)), copied.rests())
        assertEquals(8.0, LessonTimeline(copied.lesson).totalBeats, 0.0)
    }

    @Test
    fun aNoteThatCrossesTheBarLineIsCutInTheCopyOnly() {
        val song = "A1 /A2 A3\nbeats: 3 2 3\nrests: 0 0 0 0\nbar: 4"
        val first = writer(song).copyBar()
        assertEquals(listOf(3.0, 2.0, 3.0, 3.0, 1.0), first.beats())
        val second = writer(song, selected = 2).copyBar()
        assertEquals("what sounds as the bar begins is plucked in the copy", listOf(3.0, 2.0, 3.0, 1.0, 3.0), second.beats())
        assertNull(second.lesson.notes[3].arrival)
    }

    @Test
    fun aPickupIsRepeatedAsAWholeBar() {
        val copied = writer("A1 A2\nbeats: 1 3\nrests: 0 0 0\nbar: 3 1").copyBar()

        assertEquals(listOf(1, 2, 1), copied.frets())
        assertEquals(listOf(none, none, listOf(2.0), none), copied.rests())
    }

    @Test
    fun onlyWrittenBarsAreCopied() {
        assertTrue(start.canCopyBar)
        assertFalse(LessonWriter(start.lesson.copy(rhythm = null)).canCopyBar)
        assertFalse("a recording has its own timing", LessonWriter(start.lesson.copy(noteOnsetsMillis = listOf(0L))).canCopyBar)
    }

    @Test
    fun aNoteGoesBeforeTheFirstOne() {
        val writer = start.chooseFret(5).chooseLength(0.5).addFirstRest().select(0).addFirstNote()

        assertEquals(2, writer.lesson.noteCount)
        assertEquals("the rest stays after it", listOf(none, listOf(0.5), none), writer.rests())
        assertEquals(0, writer.selectedIndex)
        assertEquals(listOf(7, 5), writer.chooseFret(7).frets())
    }

    @Test
    fun threeNotesFitInTheTimeOfTwo() {
        val triplet = start.chooseSymbol(NoteSymbol(NoteValue.EIGHTH)).toggleTriplet()
        val three = triplet.addNote().addNote()

        assertTrue(three.isTriplet)
        assertEquals(1.0, three.beats().sum(), 1e-9)
        assertEquals(List(3) { listOf(NoteSymbol(NoteValue.EIGHTH, isTriplet = true)) }, StaffScore(three.lesson).pieces.map { pieces -> pieces.map { it.symbol } })
        assertEquals("another length stays in the triplet", 2.0 / 3, three.chooseSymbol(NoteSymbol(NoteValue.QUARTER)).noteBeats, 1e-9)
        assertEquals(0.5, three.toggleTriplet().noteBeats, 1e-9)
        assertEquals("a half has no triplet here", 2.0, start.chooseSymbol(NoteSymbol(NoteValue.HALF)).toggleTriplet().noteBeats, 0.0)
        assertEquals("saved", three.lesson, parser.parse(TabTextWriter().write(three.lesson)))
        assertEquals("an eighth rest on the tab", listOf(NoteValue.EIGHTH), LessonTimeline(triplet.addRest().lesson).rests.single().spelling)
    }

    /** G major: every F is sharp and carries no sign; a plain F does. */
    @Test
    fun theKeySignatureSaysWhichNotesAreRaised() {
        val inG = writer("E2 E1 E2 E3").chooseKey(1)
        val score = StaffScore(inG.lesson)

        assertEquals(listOf("F♯", "F", "F♯", "G"), score.heads.map { it.single().name })
        assertEquals(listOf(null, Accidental.NATURAL, Accidental.SHARP, null), score.shownHeads.map { it.single().accidental })
        assertEquals("a tap on the F line is an F sharp", 42, inG.tap(StaffPlace(null, step = 6)).lesson.notes.last().let { listOf(28, 33, 38, 43)[it.stringIndex] + it.fret })
        assertEquals(1, parser.parse(TabTextWriter().write(inG.lesson)).keyFifths)
        assertEquals("three flats: B, E and A", listOf(2, 5, 1), KeySignature(-3).steps)
        assertEquals(listOf("B♭", "E♭"), StaffScore(parser.parse("A1 D1\nkey: -2")).heads.map { it.single().name })
        assertEquals(listOf(null, null), StaffScore(parser.parse("A1 D1\nkey: -2")).shownHeads.map { it.single().accidental })
    }

    @Test
    fun barsAreNumbered() {
        val numbers = StaffScore(parser.parse("A1 A2 A3\nbeats: 1 5 3\nrests: 0 0 0 0\nbar: 3 1")).pieces.flatten().mapNotNull { it.barNumber }

        assertEquals("the pickup is not a bar", listOf(1, 2, 3), numbers)
    }
}
