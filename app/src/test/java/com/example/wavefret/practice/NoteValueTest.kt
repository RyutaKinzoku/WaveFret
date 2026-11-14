package com.example.wavefret.practice

import org.junit.Assert.assertEquals
import org.junit.Test

class NoteValueTest {

    @Test
    fun aWholeNumberOfBeatsIsWrittenWithTheFewestValues() {
        assertEquals(listOf(NoteValue.WHOLE), NoteValue.spelling(4.0))
        assertEquals(listOf(NoteValue.HALF, NoteValue.QUARTER), NoteValue.spelling(3.0))
        assertEquals(listOf(NoteValue.QUARTER), NoteValue.spelling(1.0))
    }

    @Test
    fun partsOfABeatAreWrittenAsEighthsAndSixteenths() {
        assertEquals(listOf(NoteValue.QUARTER, NoteValue.EIGHTH), NoteValue.spelling(1.5))
        assertEquals(listOf(NoteValue.EIGHTH, NoteValue.SIXTEENTH), NoteValue.spelling(0.75))
    }

    @Test
    fun aLengthShorterThanASixteenthIsWrittenAsASixteenth() {
        assertEquals(listOf(NoteValue.SIXTEENTH), NoteValue.spelling(0.1))
    }
}
