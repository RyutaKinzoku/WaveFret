package com.example.wavefret.practice.jam

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import com.example.wavefret.common.storage.AppStorageDirectoryProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class JamProfileRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun repository() = JamProfileRepository(object : AppStorageDirectoryProvider {
        override fun baseDirectoryPath() = folder.root.path
    })

    @Test
    fun aNewPlayerStartsAtLevelOneWithNothingLearnedAboutThePhone() {
        val profile = repository().load()

        assertEquals(1.0, profile.level, 0.0)
        assertNull(profile.delaySeconds["speaker"])
    }

    @Test
    fun whatIsSavedComesBack() {
        val profile = JamProfile(level = 3.4, bestLevel = 5.2, bestRun = 41, setsPlayed = 7, delaySeconds = mapOf("speaker" to 0.12, "headphones" to 0.03))
        repository().save(profile)

        assertEquals(profile, repository().load())
    }

    @Test
    fun playersFromBeforeMineralsStartWithTheOnesTheirLevelEarned() {
        repository().save(JamProfile())
        folder.root.listFiles()!!.single().writeText("level=4.6\nsetsPlayed=5\n")

        assertEquals(4.6, repository().load().bestLevel, 0.0)
    }

    @Test
    fun aDamagedFileIsAFreshStartNotACrash() {
        repository().save(JamProfile())
        folder.root.listFiles()!!.single().writeText("level=banana\nsetsPlayed=\n")

        assertEquals(JamProfile(), repository().load())
    }

    @Test
    fun whereTheBandStartedAndWhatWasEarnedComeBackApart() {
        val profile = JamProfile(level = 14.2, earned = setOf(Mineral.SALT, Mineral.EMERALD), leftAt = mapOf(Mineral.COPPER to 0.4), isPlacing = true)
        repository().save(profile)

        assertEquals(profile, repository().load())
    }

    /** The question of where to start is only for someone the jam has never met. */
    @Test
    fun anyoneWithASavedJamIsKnown() {
        assertFalse(repository().hasMetThePlayer())
        repository().save(JamProfile())
        assertTrue(repository().hasMetThePlayer())
    }

    /** A real file from version 0.42. */
    @Test
    fun aPlayerFromAnEarlierVersionKeepsEverything() {
        repository().save(JamProfile())
        folder.root.listFiles()!!.single().writeText("#Sat Dec 26 10:15:30 CST 2026\nbestLevel=6.35\nbestRun=52\ndelay.speaker=0.118\nlevel=5.9\nsetsPlayed=21\n")

        val profile = repository().load()

        assertEquals(Mineral.entries.take(5), profile.minerals.collected)
        assertEquals(Mineral.SILVER, profile.minerals.current)
        assertEquals(35, profile.minerals.percent)
        assertFalse(profile.isPlacing)
        assertEquals(listOf(52, 21), listOf(profile.bestRun, profile.setsPlayed))
    }
}
