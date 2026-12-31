package com.example.wavefret.common.music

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

    /** Learning the letters takes seeing both, in every sentence that names a note or a string. */
    @Test
    fun aSentenceGetsBothNames() {
        assertEquals("Pluck only the E/Mi string, fret 3", LatinNoteNames.inText("Pluck only the E string, fret 3"))
        assertEquals("E/Mi 3 + F♯/Fa♯ 4", LatinNoteNames.inText("E3 + F♯4"))
        assertEquals("Toca solo A/La y D/Re, traste 2", LatinNoteNames.inText("Toca solo A y D, traste 2"))
    }

    @Test
    fun wordsAndNamesAlreadyPairedStayAsTheyAre() {
        assertEquals("Each Done BPM, a G/Sol", LatinNoteNames.inText("Each Done BPM, a G/Sol"))
    }

    @Test
    fun aChordKeepsItsKindInBothNames() {
        assertEquals("Lam7", LatinNoteNames.ofChord("Am7"))
        assertEquals("Sol/Re", LatinNoteNames.ofChord("G/D"))
        assertEquals("Fa♯dim", LatinNoteNames.ofChord("F♯dim"))
        assertEquals("La + Re", LatinNoteNames.ofChord("A + D"))
    }

    /** Players write chord names their own way in the songs they make. */
    @Test
    fun aChordWrittenInDoReMiIsLeftAlone() {
        for (chord in listOf("Do", "Dom", "Fa", "Fam", "Lam", "Sol/Re", "Si♭", "Mi7")) assertEquals(chord, LatinNoteNames.ofChord(chord))
        assertEquals("Faadd9", LatinNoteNames.ofChord("Fadd9"))
        assertEquals("Faaug", LatinNoteNames.ofChord("Faug"))
        assertEquals("Redim", LatinNoteNames.ofChord("Ddim"))
    }
}
