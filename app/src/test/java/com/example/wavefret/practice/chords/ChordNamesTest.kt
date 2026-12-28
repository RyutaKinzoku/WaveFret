package com.example.wavefret.practice.chords

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.Notation
import com.example.wavefret.practice.TabNote
import com.example.wavefret.practice.TabTextParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A chord's name comes from the notes written, and only when they really make one. */
class ChordNamesTest {

    private fun lesson(vararg notes: String): Exercise =
        TabTextParser(BassTunings.STANDARD).parse("title: Chords\ntempo: 80\n" + notes.joinToString(" "))

    private fun nameOf(chord: String): String? = ChordNames(lesson(chord)).of(0)

    @Test
    fun aChordWithItsRootOnTopOrInTheMiddleNamesItsBassToo() {
        assertEquals("G/D", nameOf("A5+D5+G4"))
        assertEquals("C/E", nameOf("E0+A3+D5"))
        assertEquals("Am/C", nameOf("E8+A7+D7"))
    }

    @Test
    fun theUsualChords() {
        assertEquals("G", nameOf("E3+A2+D0"))
        assertEquals("Em", nameOf("E0+D2+G0"))
        assertEquals("A7", nameOf("A0+D5+G6"))
        assertEquals("Am7", nameOf("A0+D5+G5"))
        assertEquals("Cmaj7", nameOf("E8+A7+D5+G4"))
        assertEquals("Dsus4", nameOf("E10+A10+D7"))
        assertEquals("Bdim", nameOf("E7+A5+D3"))
    }

    @Test
    fun twoNotesAreNamedOnlyWhenTheySayEnough() {
        assertEquals("G5", nameOf("E3+A5"))
        assertEquals("D5/A", nameOf("E5+A5"))
        assertEquals("G", nameOf("E3+G4"))
        assertEquals("Am", nameOf("E5+G5"))
        assertEquals("C + F♯", nameOf("E8+A9"))
    }

    @Test
    fun theSameNoteTwiceIsNoChord() {
        assertEquals("G + G", nameOf("E3+D5"))
    }

    @Test
    fun aChordIsSpelledAsOnTheStaff() {
        val inFlats = lesson("E6+A5+D3").copy(keyFifths = -2)
        assertEquals("B♭", ChordNames(inFlats).of(0))
    }

    @Test
    fun aNameThePlayerWroteWins() {
        val chord = TabNote(0, 3, notation = Notation(chordName = "G power"), chordTones = listOf(TabNote(1, 5)))
        val written = Exercise("Mine", BassTunings.STANDARD, 80, listOf(chord))
        assertEquals("G power", ChordNames(written).of(0))
        assertEquals("what the notes say is still known", "G5", ChordNames(written).fromNotes(0))
    }

    @Test
    fun aSingleNoteHasNoChordName() {
        assertNull(ChordNames(lesson("E3", "E3+A5")).of(0))
        assertNull(ChordNames(lesson("E3")).fromNotes(0))
    }

    @Test
    fun heardNotesAreNamedToo() {
        assertEquals("G/D", ChordNames.ofSound(listOf(38, 43, 47)))
        assertEquals("B♭m", ChordNames.ofSound(listOf(34, 41, 49)))
        assertEquals("Am7", ChordNames.ofSound(listOf(33, 43, 48)))
        assertEquals("C + D", ChordNames.ofSound(listOf(36, 38)))
        assertEquals("one note, however often", "G", ChordNames.ofSound(listOf(31, 43)))
    }
}
