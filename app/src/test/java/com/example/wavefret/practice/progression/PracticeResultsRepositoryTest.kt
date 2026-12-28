package com.example.wavefret.practice.progression

import com.example.wavefret.common.storage.AppStorageDirectoryProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PracticeResultsRepositoryTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private fun repository() = PracticeResultsRepository(object : AppStorageDirectoryProvider {
        override fun baseDirectoryPath(): String = temporaryFolder.root.absolutePath
    })

    @Test
    fun startsEmpty() {
        assertTrue(repository().listResults().isEmpty())
    }

    @Test
    fun recordedResultsAreListedInOrderAcrossInstances() {
        val first = PracticeResult("Open strings", PracticeMode.WAIT, 100, hitCount = 8, missCount = 0, completedAtMillis = 1_000)
        val second = PracticeResult("Riff", PracticeMode.TEMPO, 75, hitCount = 6, missCount = 2, completedAtMillis = 2_000)
        repository().record(first)
        repository().record(second)

        assertEquals(listOf(first, second), repository().listResults())
    }

    @Test
    fun titlesWithTabsAndNewlinesSurviveStorage() {
        val awkward = PracticeResult("Odd\ttitle\nhere", PracticeMode.TEMPO, 50, hitCount = 1, missCount = 1, completedAtMillis = 5)
        repository().record(awkward)

        assertEquals(listOf(awkward), repository().listResults())
    }

    @Test
    fun corruptLinesAreSkipped() {
        val valid = PracticeResult("Riff", PracticeMode.WAIT, 100, hitCount = 4, missCount = 0, completedAtMillis = 9)
        repository().record(valid)
        temporaryFolder.root.resolve("practice_results.tsv").appendText("garbage line\n")

        assertEquals(listOf(valid), repository().listResults())
    }

    @Test
    fun rememberingUnevenRunsKeepsTheHistoryOfEarlierVersions() {
        temporaryFolder.root.resolve("practice_results.tsv").writeText("Riff\tTEMPO\t90\t9\t1\t5\n")
        val uneven = PracticeResult("Riff", PracticeMode.TEMPO, 100, hitCount = 9, missCount = 0, completedAtMillis = 6, isSteady = false)
        repository().record(uneven)

        assertEquals(listOf(uneven.copy(scorePercent = 90, missCount = 1, completedAtMillis = 5, isSteady = true), uneven), repository().listResults())
    }

    @Test
    fun aRunThatPassedByItselfIsRememberedAndOlderOnesDidNot() {
        temporaryFolder.root.resolve("practice_results.tsv").writeText("Riff\tTEMPO\t100\t9\t0\t5\ttrue\n")
        val alone = PracticeResult("Riff", PracticeMode.TEMPO, 100, hitCount = 9, missCount = 0, completedAtMillis = 6, passesAlone = true)
        repository().record(alone)

        assertEquals(listOf(alone.copy(completedAtMillis = 5, passesAlone = false), alone), repository().listResults())
    }
}
