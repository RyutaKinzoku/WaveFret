package com.example.wavefret.practice

import org.junit.Assert.assertEquals
import org.junit.Test

class FingerNumbersTest {

    private fun numbersOf(vararg frets: Int) = FingerNumbers.of(frets.map { TabNote(1, it) })

    /** The low frets are far apart, so the little finger helps instead of the ring finger. */
    @Test
    fun theFirstThreeFretsTakeIndexMiddleAndLittleFinger() {
        assertEquals(listOf(null, 1, 2, 4), numbersOf(0, 1, 2, 3))
        assertEquals("the 2nd fret keeps its finger without the 1st", listOf(null, 4, 2), numbersOf(0, 3, 2))
    }

    @Test
    fun aHandThatStaysOnThreeFretsUpTheNeckTakesTheSameFingers() {
        assertEquals(listOf(1, 4, 2, null), numbersOf(5, 7, 6, 0))
    }

    /** The hand stays where the piece put it; other fingers in a tricky bit would teach a second way. */
    @Test
    fun aBitOfAPieceKeepsTheFingersOfThePiece() {
        val piece = listOf(4, 2, 3, 2).map { TabNote(1, it) }
        val whole = FingerNumbers.of(piece)

        assertEquals(whole.drop(1), FingerNumbers.of(piece.drop(1), FingerNumbers.indexFretOf(piece)))
        assertEquals("no fingers in the piece, none in its bit", listOf(null), FingerNumbers.of(listOf(TabNote(1, 2)), FingerNumbers.indexFretOf(listOf(TabNote(1, 2), TabNote(1, 7)))))
    }

    @Test
    fun nothingIsSuggestedWhereTheHandHasToMoveOrStretch() {
        assertEquals(List(3) { null }, numbersOf(1, 3, 5))
        assertEquals(List(2) { null }, numbersOf(5, 8))
        assertEquals("one fret alone says nothing about the hand", listOf(null), numbersOf(7))
        assertEquals(listOf(null, null), numbersOf(0, 0))
    }

    @Test
    fun nothingIsSuggestedForChordsSlidesHammerOnsHarmonicsAndDeadNotes() {
        val plain = TabNote(0, 3)
        val special = listOf(
            TabNote(0, 1, chordTones = listOf(TabNote(1, 3))),
            TabNote(0, 2, arrival = Arrival.SLIDE),
            TabNote(0, 2, arrival = Arrival.HAMMER),
            TabNote(0, 2, notation = Notation(marks = setOf(NoteMark.DEAD))),
            TabNote(0, 5, notation = Notation(marks = setOf(NoteMark.HARMONIC)))
        )

        special.forEach { assertEquals(it.toString(), listOf(null, null), FingerNumbers.of(listOf(plain, it))) }
    }
}
