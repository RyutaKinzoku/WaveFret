package com.example.wavefret.practice.jam

import org.junit.Assert.assertEquals
import org.junit.Test

class JamTallyTest {

    private fun tallyOf(vararg offsets: Double?) = JamTally().apply { offsets.forEachIndexed { index, offset -> onNote(NoteResult(index, offset)) } }

    @Test
    fun theRunCountsNotesInARowAndRemembersItsBest() {
        val tally = tallyOf(0.0, 0.1, 0.0, null, 0.0)

        assertEquals(1, tally.run)
        assertEquals(3, tally.bestRun)
    }

    @Test
    fun notesCloseToTheBeatAreInThePocket() {
        val tally = tallyOf(0.0, -0.04, 0.09, null)

        assertEquals(3, tally.hits)
        assertEquals(4, tally.notes)
        assertEquals(2, tally.inThePocket)
        assertEquals(75, tally.hitPercent)
    }

    @Test
    fun anEmptyTallyHasNothingToBoastAbout() {
        assertEquals(0, JamTally().hitPercent)
    }
}
