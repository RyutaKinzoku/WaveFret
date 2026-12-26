package com.example.wavefret.practice.accompany

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Before the chords go by in time, each of their notes waits to be found. */
class FindNotesTest {

    private val chords = (ChordSymbolParser().parse("C G Am C/E G C") as ChordSymbolParser.Parsed.Chords).chords
    private val finding = FindNotes(chords)

    @Test
    fun eachBassNoteIsAskedForOnce() = assertEquals(listOf("C", "G", "Am", "C/E"), finding.chords.map { it.name(latin = false) })

    @Test
    fun itWaitsForTheRightNoteInAnyOctave() {
        assertFalse(finding.onNote(43))
        assertEquals("C", finding.current?.name(latin = false))

        assertTrue(finding.onNote(48))
        assertEquals("G", finding.current?.name(latin = false))
        assertEquals(1, finding.foundCount)
    }

    @Test
    fun itEndsWhenAllAreFound() {
        listOf(36, 31, 33, 28).forEach { assertTrue(finding.onNote(it)) }

        assertNull(finding.current)
        assertFalse(finding.onNote(36))
    }

    @Test
    fun theTabShowsOneNotePerBarLowOnTheNeck() {
        val tab = BassLineWriter().places(chords, beatsPerBar = 3, tempoBpm = 80)

        assertEquals(chords.size, tab.noteCount)
        assertEquals("C is on the A string, fret 3", listOf(1, 3), tab.notes[0].let { listOf(it.stringIndex, it.fret) })
        assertEquals(List(chords.size) { 3.0 }, tab.rhythm?.noteBeats)
    }
}
