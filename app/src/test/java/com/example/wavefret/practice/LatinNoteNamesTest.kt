package com.example.wavefret.practice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Do-Re-Mi names shown beside the English ones. */
class LatinNoteNamesTest {

    @Test
    fun everyLetterHasItsName() =
        assertEquals("Do Re Mi Fa Sol La Si", "CDEFGAB".map { LatinNoteNames.of(it.toString()) }.joinToString(" "))

    @Test
    fun theSignStaysTheOneWritten() {
        assertEquals("Fa♯", LatinNoteNames.of("F♯"))
        assertEquals("Re♯", LatinNoteNames.of("D♯"))
        assertEquals("Mi♭", LatinNoteNames.of("E♭"))
    }

    @Test
    fun theyHelpWhoeverHasALanguageThatUsesThem() {
        assertTrue(LatinNoteNames.helpIn(listOf("en", "es")))
        assertTrue(LatinNoteNames.helpIn(listOf("pt")))
        assertFalse(LatinNoteNames.helpIn(listOf("en", "de")))
    }
}
