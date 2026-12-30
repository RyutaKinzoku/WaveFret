package com.example.wavefret.practice.showpiece

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where memorizing sits among the steps, and what it is worth. */
class MemorizedStepTest {

    private val known = setOf(0, 1, 2, 3)

    @Test
    fun itIsOfferedOnceTheSongHasBeenPlayedInTimeOnce() {
        assertFalse(Showpiece("A").canBeMemorized)
        assertFalse(Showpiece("A", stepsDone = 1).canBeMemorized)
        assertTrue(Showpiece("A", stepsDone = 1, goodRuns = 1).canBeMemorized)
        assertTrue(Showpiece("A", stepsDone = 2).canBeMemorized)
        assertTrue(Showpiece("A", stepsDone = 4).canBeMemorized)
        assertFalse("a hard part comes first", Showpiece("A", stepsDone = 2, roughRuns = 3).canBeMemorized)
    }

    @Test
    fun knowingEveryPhraseReplacesTheSlowRunsLeft() {
        val after = Showpiece("A", stepsDone = 1, goodRuns = 1, bestPercent = 90).withMemorized(known, isEveryPhrase = true)
        assertEquals(Showpiece("A", stepsDone = 2, bestPercent = 90, memorizedPhrases = known), after)
    }

    @Test
    fun knowingSomeOfThemReplacesNothing() {
        val piece = Showpiece("A", stepsDone = 1, goodRuns = 1)
        assertEquals(piece.copy(memorizedPhrases = setOf(0)), piece.withMemorized(setOf(0), isEveryPhrase = false))
    }

    /** Real speed is only learned at real speed. */
    @Test
    fun theRunsAtFullSpeedStayToBePlayed() {
        for (piece in listOf(Showpiece("A", stepsDone = 2, goodRuns = 2), Showpiece("A", stepsDone = 3), Showpiece("A", stepsDone = 4))) {
            assertEquals(piece.copy(memorizedPhrases = known), piece.withMemorized(known, isEveryPhrase = true))
        }
    }
}
