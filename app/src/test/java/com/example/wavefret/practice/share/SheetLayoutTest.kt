package com.example.wavefret.practice.share

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.LessonRhythm
import com.example.wavefret.practice.Notation
import com.example.wavefret.practice.TabNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetLayoutTest {

    /** Two bars of open strings, which no key here writes with a sign. */
    private val still = song(List(8) { 1.0 }).let { song -> song.copy(notes = song.notes.map { TabNote(0, 0) }) }

    /** The same, the second bar in another key. */
    private val moved = still.let { song ->
        song.copy(notes = song.notes.mapIndexed { index, note -> if (index == 4) note.copy(notation = Notation(keyFifths = 5)) else note })
    }

    private fun linesOf(song: Exercise, width: Float) =
        SheetLayout(song, width, width, roomForKey = { score, slot -> score.keySignsAt(slot).size * 2f }).lines

    @Test
    fun aNewKeyInTheMiddleOfALineHasRoomForItsSigns() {
        val line = linesOf(moved, width = 200f).single()
        val usual = line[1].let { it.x - it.left }

        assertTrue(line[4].x - line[4].left > usual + 9f)
    }

    @Test
    fun atTheStartOfALineTheClefShowsItInstead() {
        val lines = linesOf(moved, width = 40f)

        assertEquals(listOf(4, 4), lines.map { it.size })
        assertEquals("no empty room", linesOf(still, width = 40f)[1].map { it.x }, lines[1].map { it.x })
    }

    private fun song(beats: List<Double>, beatsPerBar: Int = 4) = Exercise(
        "x", BassTunings.STANDARD, 80, beats.indices.map { TabNote(it % 4, it % 5) },
        rhythm = LessonRhythm.of(beats, beats.map { emptyList() }, emptyList()).copy(beatsPerBar = beatsPerBar)
    )

    @Test
    fun everySymbolIsOnThePageOnceAndInOrder() {
        val lines = SheetLayout(song(List(50) { 1.0 }), firstLineWidth = 90f, lineWidth = 100f).lines

        assertEquals((0 until 50).toList(), lines.flatten().map { it.event.slot })
        for (line in lines) assertTrue(line.zipWithNext().all { (before, after) -> before.left < before.x && before.x < after.left })
    }

    @Test
    fun aLineEndsWhereABarDoesAndFillsThePage() {
        val lines = SheetLayout(song(List(50) { 1.0 }), firstLineWidth = 90f, lineWidth = 100f).lines

        assertTrue(lines.size > 2)
        for (line in lines.drop(1)) assertTrue(line.first().piece.startsBar)
        assertEquals(90f, lines.first().last().right, 0.01f)
        for (line in lines.drop(1).dropLast(1)) assertEquals(100f, line.last().right, 0.01f)
        assertTrue("the last bars are not pulled apart", lines.last().last().right < 60f)
    }

    @Test
    fun aBarTooLongForALineIsCut() {
        val lines = SheetLayout(song(List(64) { 0.25 }, beatsPerBar = 16), firstLineWidth = 60f, lineWidth = 60f).lines

        assertEquals(64, lines.sumOf { it.size })
        assertTrue(lines.all { it.last().right <= 60.01f })
    }

    @Test
    fun aNoteHeldOverABarIsWrittenInBoth() {
        val symbols = SheetLayout(song(listOf(3.0, 3.0, 2.0)), firstLineWidth = 100f, lineWidth = 100f).lines.single()

        assertEquals(listOf(0, 1, 1, 2), symbols.map { it.event.slot })
        assertEquals(listOf(0, 0, 1, 0), symbols.map { it.pieceIndex })
    }

    @Test
    fun wordsGetTheRoomTheyNeed() {
        val line = SheetLayout(song(List(4) { 1.0 }), firstLineWidth = 200f, lineWidth = 200f) { if (it == 1) 30f else 0f }.lines.single()

        assertTrue(line[2].x - line[1].x >= 30f)
        assertTrue(line[1].x - line[0].x < 15f)
    }
}
