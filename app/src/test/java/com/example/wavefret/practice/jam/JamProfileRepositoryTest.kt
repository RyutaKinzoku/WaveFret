package com.example.wavefret.practice.jam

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
}
