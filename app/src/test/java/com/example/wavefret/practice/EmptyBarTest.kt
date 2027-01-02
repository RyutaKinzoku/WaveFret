package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** A forgotten bar is added where it belongs, and filling it leaves the bars after it in place. */
class EmptyBarTest {

    private val parser = TabTextParser(BassTunings.STANDARD)
    private val twoBars = "A1 A2 A3 A4\nbeats: 2 2 2 2\nrests: 0 0 0 0 0\nbar: 4"
    private val none = emptyList<Double>()

    private fun writer(tab: String, selected: Int = 0) = LessonWriter(parser.parse(tab)).select(selected)
    private fun LessonWriter.frets() = lesson.notes.map { it.fret }
    private fun LessonWriter.beats() = lesson.rhythm!!.noteBeats
    private fun LessonWriter.rests() = lesson.rhythm!!.rests
    private fun LessonWriter.startOfFret(fret: Int) = LessonTimeline(lesson).noteStartBeat(frets().indexOf(fret))

    @Test
    fun anEmptyBarGoesAfterTheSelectedOne() {
        val longer = writer(twoBars, selected = 1).addEmptyBarAfter()

        assertEquals(listOf(none, none, listOf(4.0), none, none), longer.rests())
        assertTrue("ready to be filled", longer.isEmptyBarSelected)
        assertEquals("one step to undo", parser.parse(twoBars), longer.undo().lesson)
        assertEquals("saved", longer.lesson, parser.parse(TabTextWriter().write(longer.lesson)))
    }

    @Test
    fun anEmptyBarGoesBeforeTheSelectedOne() {
        assertEquals(listOf(none, none, listOf(4.0), none, none), writer(twoBars, selected = 3).addEmptyBarBefore().rests())
        assertEquals("before the first bar", listOf(listOf(4.0), none, none, none, none), writer(twoBars, selected = 1).addEmptyBarBefore().rests())
    }

    @Test
    fun anUnfinishedLastBarIsFilledFirst() {
        assertEquals(listOf(none, listOf(3.0, 4.0)), writer("A1\nbeats: 1\nrests: 0 0\nbar: 4").addEmptyBarAfter().rests())
    }

    @Test
    fun theBarOfASelectedRestIsUsedAndNotThatOfTheNoteBefore() {
        val song = writer("A1 A2\nbeats: 4 2\nrests: 0 2 0\nbar: 4")
        val onRest = song.tap(StaffPlace(null, restBefore = 1))

        assertEquals(listOf(none, listOf(2.0), listOf(4.0)), onRest.addEmptyBarAfter().rests())
        val before = onRest.addEmptyBarBefore()
        assertEquals("apart from the rest already there", listOf(none, listOf(4.0, 2.0), none), before.rests())
        assertTrue(before.isEmptyBarSelected)
    }

    @Test
    fun theEmptyBarIsAsLongAsTheOthers() {
        assertEquals(listOf(3.0), writer("A1 A2\nbeats: 3 3\nrests: 0 0 0\nbar: 3").addEmptyBarAfter().rests()[1])
        val sixEight = LessonWriter(writer("A1 A2\nbeats: 3 3\nrests: 0 0 0\nbar: 4").chooseMeter(6, 8).lesson)
        assertEquals(listOf(3.0), sixEight.addEmptyBarAfter().rests()[1])
    }

    @Test
    fun aPickupOnlyHasABarAfterIt() {
        val song = writer("A1 A2\nbeats: 1 3\nrests: 0 0 0\nbar: 3 1")

        assertFalse(song.canAddEmptyBarBefore)
        assertSame(song, song.addEmptyBarBefore())
        assertEquals(listOf(none, listOf(3.0), none), song.addEmptyBarAfter().rests())
    }

    @Test
    fun aNoteHeldOverTheBarLineIsSplitThere() {
        val longer = writer("A1 A2 A3\nbeats: 3 2 3\nrests: 0 0 0 0\nbar: 4").addEmptyBarAfter()

        assertEquals(listOf(1, 2, 2, 3), longer.frets())
        assertEquals(listOf(3.0, 1.0, 1.0, 3.0), longer.beats())
        assertEquals(listOf(4.0), longer.rests()[2])
    }

    @Test
    fun whatSlidOverTheNewBarIsPlucked() {
        val longer = writer("A1 /A3\nbeats: 4 4\nrests: 0 0 0\nbar: 4").addEmptyBarAfter()

        assertNull(longer.lesson.notes[1].arrival)
    }

    @Test
    fun signsStayOnTheirOwnBar() {
        val signs = Notation(tempoBpm = 120, keyFifths = 2, startsRepeat = true, repeatTimes = 3)
        val longer = writer(twoBars, selected = 2).write(signs).select(2).addEmptyBarBefore()

        assertEquals(signs, LessonEditor(longer.lesson).notationAt(2))
        assertEquals(Notation(), LessonEditor(longer.lesson).notationAt(0))
        assertEquals(8.0, longer.startOfFret(3), 1e-6)
    }

    @Test
    fun fillingTheBarLeavesTheNextOneInPlace() {
        var song = writer(twoBars, selected = 1).addEmptyBarAfter().chooseLength(1.0)
        assertEquals("only chosen for the next note", listOf(4.0), song.rests()[2])

        for (left in listOf(3.0, 2.0, 1.0, 0.0)) {
            val before = song
            song = song.addNote()
            assertEquals(8.0, song.startOfFret(3), 1e-6)
            assertEquals(if (left == 0.0) none else listOf(left), song.rests()[song.selectedIndex + 1])
            assertEquals("one step to undo", before, song.undo())
        }
        assertEquals(listOf(2.0, 2.0, 1.0, 1.0, 1.0, 1.0, 2.0, 2.0), song.beats())
        assertEquals("then a note goes between, as anywhere", 9.0, song.addNote().startOfFret(3), 1e-6)
    }

    @Test
    fun tappingTheEmptyPartPutsANoteThere() {
        val empty = writer(twoBars, selected = 1).addEmptyBarAfter().chooseLength(2.0)
        val one = empty.tap(StaffPlace(null, stringIndex = 3, restBefore = 2))
        val two = one.tap(StaffPlace(null, step = 4, restBefore = 3))

        assertEquals(TabNote(3, 0), one.lesson.notes[2])
        assertEquals("the middle line is D", TabNote(2, 0), two.lesson.notes[3])
        assertEquals(6, two.lesson.noteCount)
        assertEquals(8.0, two.startOfFret(3), 1e-6)
    }

    @Test
    fun aTapOnAnotherNoteDoesNotEndTheFilling() {
        val song = writer(twoBars, selected = 1).addEmptyBarAfter().chooseLength(1.0).addNote().select(0)

        assertEquals(8.0, song.tap(StaffPlace(null, stringIndex = 0, restBefore = 3)).startOfFret(3), 1e-6)
    }

    @Test
    fun aLengthChangedInTheBarIsTakenFromTheEmptyPart() {
        val one = writer(twoBars, selected = 1).addEmptyBarAfter().chooseLength(1.0).addNote()

        assertEquals(listOf(1.0), one.chooseLength(3.0).rests()[3])
        assertEquals(listOf(3.5), one.chooseLength(3.0).chooseLength(0.5).rests()[3])
        assertEquals(8.0, one.chooseLength(4.0).startOfFret(3), 1e-6)
    }

    @Test
    fun aNoteIsNoLongerThanTheRoomLeft() {
        val song = writer(twoBars, selected = 1).addEmptyBarAfter().chooseLength(3.0).addNote().addNote()

        assertEquals(listOf(2.0, 2.0, 3.0, 1.0, 2.0, 2.0), song.beats())
    }

    @Test
    fun restsFillTheBarToo() {
        val rest = writer(twoBars, selected = 1).addEmptyBarAfter().chooseLength(1.0).addRest()
        assertEquals(listOf(1.0, 3.0), rest.rests()[2])
        assertFalse("the new rest is selected", rest.isEmptyBarSelected)

        val note = rest.addNote()
        assertEquals(listOf(listOf(1.0), listOf(3.0 - note.noteBeats)), note.rests().subList(2, 4))
        assertEquals(8.0, note.addRest().startOfFret(3), 1e-6)
    }

    @Test
    fun aDeletedNoteLeavesItsTimeEmpty() {
        val song = writer("A1 A3\nbeats: 2 4\nrests: 0 2 0\nbar: 4").addEmptyBarAfter().chooseLength(1.0).addNote()
        val deleted = song.delete()

        assertEquals(listOf(none, listOf(2.0, 4.0), none), deleted.rests())
        assertTrue(deleted.isEmptyBarSelected)
        assertEquals(8.0, deleted.addNote().startOfFret(3), 1e-6)
    }

    @Test
    fun theEmptyBarCanBeTakenOutAgain() {
        val song = writer(twoBars, selected = 1).addEmptyBarAfter().delete()

        assertEquals(parser.parse(twoBars), song.lesson)
        assertNull(song.emptyBarEnd)
    }

    @Test
    fun editsElsewhereEndTheFilling() {
        val song = writer(twoBars, selected = 1).addEmptyBarAfter()

        assertNull(song.select(0).chooseLength(1.0).emptyBarEnd)
        assertNull(song.chooseMeter(3, 4).emptyBarEnd)
        assertNull(song.addFirstRest().emptyBarEnd)
    }

    @Test
    fun songsWithoutWrittenBarsHaveNone() {
        val noRhythm = LessonWriter(parser.parse(twoBars).copy(rhythm = null))
        val recorded = LessonWriter(parser.parse(twoBars).copy(noteOnsetsMillis = listOf(0L, 1L, 2L, 3L)))

        for (song in listOf(noRhythm, recorded)) {
            assertFalse(song.canCopyBar)
            assertFalse(song.canAddEmptyBarBefore)
            assertSame(song, song.addEmptyBarAfter())
        }
    }

    private val empty = writer(twoBars, selected = 1).addEmptyBarAfter()
    private val twoQuarters = empty.chooseLength(1.0).addNote().addNote()

    /** Checks that the bar after the added one didn't move, and that one undo takes the edit back. */
    private fun LessonWriter.leavesTheNextBar(edit: (LessonWriter) -> LessonWriter): LessonWriter {
        val next = edit(this)
        assertEquals(8.0, next.startOfFret(3), 1e-6)
        assertEquals(lesson, next.undo().lesson)
        return next
    }

    @Test
    fun aNoteThatFilledTheBarCanBeMadeShorter() {
        val whole = empty.chooseLength(4.0).addNote()
        val quarter = whole.leavesTheNextBar { it.chooseLength(1.0) }

        assertEquals(listOf(3.0), quarter.rests()[3])
        assertEquals(listOf(2.0), quarter.leavesTheNextBar(LessonWriter::addNote).rests()[4])
        twoQuarters.addNote().addNote().leavesTheNextBar { it.chooseLength(0.5) }
    }

    @Test
    fun theSilenceGoesBeforeARestThatOpensTheNextBar() {
        val song = writer("A1 A3\nbeats: 4 3\nrests: 0 1 0\nbar: 4").addEmptyBarAfter().chooseLength(4.0).addNote().chooseLength(1.0)

        assertEquals(listOf(3.0, 1.0), song.rests()[2])
        assertEquals(listOf(2.0, 1.0), song.addNote().rests()[3])
    }

    @Test
    fun aRestAddedByMistakeIsTakenBack() {
        val deleted = empty.chooseLength(1.0).addRest().leavesTheNextBar(LessonWriter::delete)

        assertEquals(listOf(4.0), deleted.rests()[2])
        assertTrue(deleted.isEmptyBarSelected)
        assertEquals("for the next note", 1.0, deleted.noteBeats, 0.0)
        val full = empty.chooseLength(4.0).addRest()
        assertFalse("a rest the player wrote", full.isEmptyBarSelected)
        full.leavesTheNextBar(LessonWriter::delete)
    }

    @Test
    fun deletingGoesBackNoteByNoteAndThenTakesTheBarOut() {
        val one = twoQuarters.leavesTheNextBar(LessonWriter::delete)
        val none = one.leavesTheNextBar(LessonWriter::delete)

        assertEquals(listOf(4.0), none.rests()[2])
        assertEquals(parser.parse(twoBars), none.delete().lesson)
        assertEquals(listOf(1.0), twoQuarters.addNote().addNote().leavesTheNextBar(LessonWriter::delete).rests()[5])
    }

    @Test
    fun aLengthIsNoLongerThanTheRoomLeft() {
        assertEquals(3.0, twoQuarters.leavesTheNextBar { it.chooseLength(4.0) }.beats()[3], 1e-6)
        val between = twoQuarters.select(2).chooseLength(1.0).addNote().select(2)
        assertEquals("between two notes too", 1.0, between.leavesTheNextBar(LessonWriter::addNote).beats()[3], 1e-6)
        assertEquals(listOf(2.0), twoQuarters.select(2).copy(noteBeats = 4.0).leavesTheNextBar(LessonWriter::addRest).rests()[3])
    }

    /** Many songs' worth of edits in any order; only writing more than fits, or taking the bar out, may move the next one. */
    @Test
    fun noOrderOfEditsMovesTheNextBar() {
        val random = kotlin.random.Random(56)
        val lengths = listOf(0.25, 0.5, 0.75, 1.0, 1.5, 2.0, 3.0, 4.0, 1.0 / 3)
        repeat(400) {
            var song = empty.chooseLength(lengths.random(random))
            val steps = mutableListOf<String>()
            repeat(14) {
                val isFull = !song.hasEmptyPart
                val length = lengths.random(random)
                val (name, edit) = listOf<Pair<String, (LessonWriter) -> LessonWriter>>(
                    "note" to LessonWriter::addNote, "rest" to LessonWriter::addRest, "length $length" to { it.chooseLength(length) },
                    "delete" to LessonWriter::delete, "select" to { writer -> (2..writer.lesson.noteCount - 3).randomOrNull(random)?.let(writer::select) ?: writer }
                ).random(random)
                val tooMuch = isFull && (name == "note" || name == "rest" || name.startsWith("length") && length > song.noteBeats - 1e-6)
                val takesTheBarOut = name == "delete" && song.lesson.noteCount == 4 && song.isEmptyBarSelected && song.rests()[2].size == 1
                if (tooMuch || takesTheBarOut) return@repeat
                steps += name
                song = edit(song)
                assertEquals("$steps", 8.0, song.startOfFret(3), 5e-3)
                assertTrue("$steps", song.selectedSlot >= 0)
            }
        }
    }
}
