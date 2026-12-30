package com.example.wavefret.practice.showpiece

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where learning by heart sits among the steps, and what it is worth. */
class ByHeartStepTest {

    private val known = setOf(0, 1, 2, 3)

    @Test
    fun itIsOfferedOnceTheSongHasBeenPlayedInTimeOnce() {
        assertFalse(Showpiece("A").canLearnByHeart)
        assertFalse(Showpiece("A", stepsDone = 1).canLearnByHeart)
        assertTrue(Showpiece("A", stepsDone = 1, goodRuns = 1).canLearnByHeart)
        assertTrue(Showpiece("A", stepsDone = 2).canLearnByHeart)
        assertTrue(Showpiece("A", stepsDone = 4).canLearnByHeart)
        assertFalse("a hard part comes first", Showpiece("A", stepsDone = 2, roughRuns = 3).canLearnByHeart)
    }

    @Test
    fun knowingEveryPhraseReplacesTheSlowRunsLeft() {
        val after = Showpiece("A", stepsDone = 1, goodRuns = 1, bestPercent = 90).learnedByHeart(known, isEveryPhrase = true)
        assertEquals(Showpiece("A", stepsDone = 2, bestPercent = 90, knownByHeart = known), after)
    }

    @Test
    fun knowingSomeOfThemReplacesNothing() {
        val piece = Showpiece("A", stepsDone = 1, goodRuns = 1)
        assertEquals(piece.copy(knownByHeart = setOf(0)), piece.learnedByHeart(setOf(0), isEveryPhrase = false))
    }

    /** Real speed is only learned at real speed. */
    @Test
    fun theRunsAtFullSpeedStayToBePlayed() {
        for (piece in listOf(Showpiece("A", stepsDone = 2, goodRuns = 2), Showpiece("A", stepsDone = 3), Showpiece("A", stepsDone = 4))) {
            assertEquals(piece.copy(knownByHeart = known), piece.learnedByHeart(known, isEveryPhrase = true))
        }
    }
}
