package com.example.wavefret.practice.daily

import com.example.wavefret.common.storage.AppStorageDirectoryProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GigTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun repository() = GigRepository(object : AppStorageDirectoryProvider {
        override fun baseDirectoryPath(): String = folder.root.path
    })

    private val gig = Gig("Party", day = 140, startDay = 100, titles = listOf("One", "Two", "Three"))

    private fun songOn(day: Long, vararg ready: String) = gig.songToLearn(day) { it in ready }

    @Test
    fun theDaysBeforeRehearsalAreSharedBetweenTheSongs() {
        assertEquals("One", songOn(100))
        assertEquals("One", songOn(109))
        assertEquals("Two", songOn(110))
        assertEquals("Three", songOn(120))
        assertEquals("Three", songOn(129))
    }

    @Test
    fun aSongReadyEarlyLeavesItsDaysToTheOthers() {
        assertEquals("Two", songOn(103, "One"))
        assertEquals("Two", songOn(112, "One"))
    }

    @Test
    fun spareDaysGoBackToAnUnfinishedSong() {
        assertEquals("One", songOn(125, "Two", "Three"))
        assertNull(songOn(125, "One", "Two", "Three"))
    }

    @Test
    fun theLastTenDaysAreForRehearsing() {
        assertFalse(gig.isRehearsal(129))
        assertTrue(gig.isRehearsal(130))
        assertTrue("the day itself", gig.isRehearsal(140))
    }

    @Test
    fun aCloseDateKeepsAThirdForRehearsing() {
        val soon = gig.copy(day = 112)

        assertFalse(soon.isRehearsal(107))
        assertTrue(soon.isRehearsal(108))
    }

    @Test
    fun aDateSetForTomorrowStillWorks() {
        val tomorrow = gig.copy(day = 101)

        assertEquals("One", tomorrow.songToLearn(100) { false })
        assertEquals(1, tomorrow.daysLeft(100))
    }

    @Test
    fun itIsOverTheDayAfter() {
        assertFalse(gig.isOver(140))
        assertTrue(gig.isOver(141))
    }

    @Test
    fun itIsRememberedAndCanBeRemoved() {
        val repository = repository()
        assertNull(repository.load())

        val odd = gig.copy(name = "Tía's\tparty\n", titles = listOf("Tab\there", "Ñandú | 2"))
        repository.save(odd)
        assertEquals(odd, repository.load())

        repository.save(null)
        assertNull(repository.load())
    }

    @Test
    fun aDamagedFileIsNoGig() {
        folder.root.resolve("gig.tsv").writeText("nonsense")

        assertNull(repository().load())
    }

    @Test
    fun aSongThatUsedToBeInTwoHalvesIsPlayedOnce() {
        repository().save(gig.copy(titles = listOf("Las Mañanitas", "Las Mañanitas, second half", "Two")))

        assertEquals(listOf("Las Mañanitas", "Two"), repository().load()?.titles)
    }

    /** A song that waits for its turn says when that is, on the day the plan really changes. */
    @Test
    fun eachSongHasADayToStart() {
        val gig = Gig("Party", day = 147, startDay = 100, titles = listOf("A", "B"))

        assertEquals(100, gig.firstDayOf("A"))
        assertEquals(119, gig.firstDayOf("B"))
        assertEquals("A", gig.songToLearn(118) { false })
        assertEquals("B", gig.songToLearn(119) { false })
    }
}
