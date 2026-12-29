package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.StaffPitch.Accidental
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A song can move to another key at any bar, and everything written after it follows. */
class KeyChangesTest {

    private val parser = TabTextParser(BassTunings.STANDARD)

    /** Three bars of D sharps, or E flats: outside two sharps, inside five sharps and inside three flats. */
    private fun song(marks: String, key: Int = 2, rests: String = List(13) { "0" }.joinToString(" ")) =
        parser.parse("tempo: 80\nkey: $key\n${List(12) { "A6" }.joinToString(" ")}\nbeats: ${List(12) { "1" }.joinToString(" ")}\nrests: $rests\nbar: 4\n$marks")

    private fun signs(song: Exercise) = StaffScore(song).shownHeads.map { it.single().accidental }

    @Test
    fun notesAreWrittenInTheKeyOfTheirBar() {
        val score = StaffScore(song("mark: 5 key=5\nmark: 9 key=-3"))

        assertEquals(List(8) { "D♯" } + List(4) { "E♭" }, score.heads.map { it.single().name })
        assertEquals("the signature says it already from bar 2 on", List(4) { Accidental.SHARP } + List(8) { null }, score.shownHeads.map { it.single().accidental })
        assertEquals(listOf(2, 5, 5, -3), listOf(3, 4, 7, 8).map { score.keyAtSlot(it).fifths })
    }

    @Test
    fun theNewSignatureIsWrittenOnceWhereItsBarBegins() {
        val score = StaffScore(song("mark: 5 key=5\nmark: 9 key=5"))

        assertEquals(List(5) { Accidental.SHARP }, score.keySignsAt(4).map { it.accidental })
        assertEquals("nothing changes at bar 3", listOf(4), (0..11).filter { score.keySignsAt(it).isNotEmpty() })
        assertEquals("room beside the clef for the widest", 5, score.widestKey.fifths)
    }

    @Test
    fun goingBackToNoSignsTakesTheOldOnesAway() {
        val signs = StaffScore(song("mark: 5 key=0")).keySignsAt(4)

        assertEquals(List(2) { Accidental.NATURAL }, signs.map { it.accidental })
        assertEquals(KeySignature(2).steps, signs.map { it.step })
    }

    @Test
    fun aBarThatOpensWithARestChangesBeforeTheRest() {
        // Bar 2 is a beat of rest and three notes
        val opened = parser.parse("tempo: 80\nkey: 2\nA6 A6 A6 A6 A6 A6 A6\nbeats: 1 1 1 1 1 1 1\nrests: 0 0 0 0 1 0 0 0\nbar: 4\nmark: 5 key=5")

        assertTrue(StaffScore(opened).keySignsAt(4).isNotEmpty())
    }

    @Test
    fun aNoteHeldIntoTheBarKeepsItsOwnKey() {
        val held = parser.parse("tempo: 80\nkey: 2\nA6 A6 A6\nbeats: 6 1 1\nrests: 0 0 0 0\nbar: 4\nmark: 2 key=5")

        assertEquals(listOf(Accidental.SHARP, null, null), signs(held))
        assertTrue(StaffScore(held).keySignsAt(1).isNotEmpty())
    }

    @Test
    fun aKeyOnTheFirstBarIsTheKeyOfTheSong() {
        val score = StaffScore(song("mark: 1 key=5"))

        assertEquals(5, score.key.fifths)
        assertEquals(emptyList<StaffPitch>(), score.keySignsAt(0))
    }

    @Test
    fun theKeyOfTheSongCanAlwaysBeChosen() {
        val chosen = LessonWriter(song("mark: 1 key=5\nmark: 5 key=-3")).chooseKey(1).lesson

        assertEquals(listOf(1, -3), listOf(0, 4).map { StaffScore(chosen).keyAtSlot(it).fifths })
    }

    @Test
    fun aSignIsNotTakenBackInAnotherKey() {
        // F naturals in the key of one sharp, then the same F after moving to one flat, where it is plain
        val moved = parser.parse("tempo: 80\nkey: 1\nD3 D3 D3 D3 D3\nbeats: 1 1 1 1 1\nrests: 0 0 0 0 0 0\nbar: 4\nmark: 5 key=-1")

        assertEquals(listOf(Accidental.NATURAL, Accidental.NATURAL, Accidental.NATURAL, Accidental.NATURAL, null), signs(moved))
    }

    @Test
    fun everyKeyIsKeptInTheFile() {
        for (fifths in KeySignature.RANGE) {
            val written = song("mark: 5 key=$fifths")
            assertEquals(fifths, written.notes[4].notation.keyFifths)
            assertEquals(written, parser.parse(TabTextWriter().write(written)))
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun thereAreNoEightSharps() {
        Notation(keyFifths = 8)
    }

    @Test
    fun theKeyBelongsToTheBarWhicheverNoteWasTapped() {
        val editor = LessonEditor(song(""))
        val changed = editor.setNotation(6, editor.notationAt(6).copy(keyFifths = 5))

        assertEquals(5, changed.lesson.notes[4].notation.keyFifths)
        assertNull(changed.lesson.notes[6].notation.keyFifths)
        assertEquals(5, changed.notationAt(7).keyFifths)
        assertEquals("it stays when that note goes", 5, changed.deleteNote(4).notationAt(4).keyFifths)
    }

    @Test
    fun aTapOnTheStaffGivesTheNoteOfThatKey() {
        val writer = LessonWriter(song("mark: 5 key=5\nmark: 9 key=0"))
        val lineOfD = StaffPitch.of(38, prefersFlat = false).step

        fun fretAfterTapping(noteIndex: Int): Int = writer.select(noteIndex).tap(StaffPlace(noteIndex, step = lineOfD)).selectedTone.fret
        assertEquals("a plain D, the open string", 0, fretAfterTapping(0))
        assertEquals("a D sharp", 1, fretAfterTapping(4))
        assertEquals("the next note is in the last key", 0, writer.tap(StaffPlace(null, step = lineOfD)).selectedTone.fret)
    }

    @Test
    fun aPartStartsInTheKeyItIsIn() {
        val part = song("mark: 5 key=5\nmark: 9 key=-3").excerpt(6..11)

        assertEquals(5, part.keyFifths)
        assertEquals(listOf(5, 5, -3), listOf(0, 1, 2).map { StaffScore(part).keyAtSlot(it).fifths })
    }

    @Test
    fun goingBackToRepeatGoesBackToTheKeyThere() {
        val played = PlayedOrder(song("mark: 1 repeat-start\nmark: 5 key=5 repeat-end=2")).lesson
        val score = StaffScore(played)

        assertEquals(20, played.noteCount)
        assertEquals(listOf(2, 5, 2, 5, 5), listOf(0, 4, 8, 12, 16).map { score.keyAtSlot(it).fifths })
    }

    @Test
    fun aLoopHasTheKeyOfItsBarsInEveryRound() {
        val inside = requireNotNull(BarLoop.of(song("mark: 5 key=5"), 2, 2, 80)).lesson
        val across = StaffScore(requireNotNull(BarLoop.of(song("mark: 5 key=5"), 1, 2, 80)).lesson)

        assertEquals(5, inside.keyFifths)
        assertEquals(listOf(5), inside.notes.indices.map { StaffScore(inside).keyAtSlot(it).fifths }.distinct())
        assertEquals(listOf(2, 5, 2, 5), listOf(0, 4, 8, 12).map { across.keyAtSlot(it).fifths })
    }

    @Test
    fun aBarCopiedToTheEndIsInTheKeyThere() {
        val copied = BarRepeater(song("mark: 9 key=5")).repeat(0).lesson

        assertEquals(5, StaffScore(copied).keyAtSlot(12).fifths)
        assertNull(copied.notes[12].notation.keyFifths)
    }
}
