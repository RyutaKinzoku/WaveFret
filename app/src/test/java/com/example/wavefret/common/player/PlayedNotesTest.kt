package com.example.wavefret.common.player

import com.example.wavefret.common.storage.AppStorageDirectoryProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Whatever is played adds up, and enough of it makes the day count. */
class PlayedNotesTest {

    @get:Rule
    val folder = TemporaryFolder()

    /** A new one each time, as after a restart. */
    private fun playedNotes() = PlayedNotes(object : AppStorageDirectoryProvider {
        override fun baseDirectoryPath(): String = folder.root.absolutePath
    })

    @Test
    fun aDayCountsOnceEnoughWasPlayedAcrossScreensAndRestarts() {
        assertFalse(playedNotes().add(day = 100, notes = 19))
        assertEquals(emptySet<Long>(), playedNotes().countedDays)

        assertTrue("this note made it count", playedNotes().add(day = 100, notes = 1))
        assertEquals(setOf(100L), playedNotes().countedDays)
        assertFalse("and is said only once", playedNotes().add(day = 100, notes = 5))
    }

    @Test
    fun eachDayStartsFromNothing() {
        playedNotes().add(day = 100, notes = 15)
        playedNotes().add(day = 101, notes = 15)

        assertEquals(emptySet<Long>(), playedNotes().countedDays)
    }

    @Test
    fun fullDaysAreKeptApart() {
        playedNotes().markFull(100)
        playedNotes().markFull(100)
        playedNotes().add(day = 101, notes = 40)
        playedNotes().add(day = 100, notes = 3)

        assertEquals(setOf(100L), playedNotes().fullDays)
        assertEquals("a full day counts, however few notes were added here", setOf(100L, 101L), playedNotes().countedDays)
    }

    @Test
    fun aDamagedLineLosesOnlyThatDay() {
        playedNotes().add(day = 100, notes = 20)
        folder.root.resolve("played_notes.tsv").appendText("rubbish\n1\t2\n")
        playedNotes().add(day = 101, notes = 20)

        assertEquals(setOf(100L, 101L), playedNotes().countedDays)
    }
}
