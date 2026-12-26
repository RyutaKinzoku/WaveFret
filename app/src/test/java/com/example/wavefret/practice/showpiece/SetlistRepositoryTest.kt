package com.example.wavefret.practice.showpiece

import com.example.wavefret.common.storage.AppStorageDirectoryProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SetlistRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val repository by lazy {
        SetlistRepository(object : AppStorageDirectoryProvider {
            override fun baseDirectoryPath(): String = folder.root.path
        })
    }

    @Test
    fun aNewPlayerHasAnEmptyList() = assertEquals(Setlist(), repository.load())

    @Test
    fun orderAndProgressAreKept() {
        val setlist = Setlist(listOf(Showpiece("Ñandú\t1", 2, 45, 70, 1, part = 4..19, goodRuns = 2, daysFromMemory = 1, lastDayFromMemory = 20_000, lastDayPlayedAgain = 20_001), Showpiece("B")))

        repository.save(setlist)

        assertEquals(setlist, repository.load())
    }

    @Test
    fun aListSavedByAnEarlierVersionIsKept() {
        folder.newFile("setlist.tsv").writeText("Jingle+Bells\t2\t45\t70\t1\t-\t-\nOde+to+Joy\t4\t60\t90\t0\t0\t7\n")

        val expected = listOf(Showpiece("Jingle Bells", 2, 45, 70, 1), Showpiece("Ode to Joy", 4, 60, 90, 0, part = 0..7, daysFromMemory = 1))
        assertEquals(Setlist(expected), repository.load())
    }

    @Test
    fun aDamagedLineLosesOnlyThatPiece() {
        repository.save(Setlist(listOf(Showpiece("A"), Showpiece("B"))))
        val file = folder.root.listFiles()!!.single()
        file.writeText("broken\n" + file.readText())

        assertEquals(listOf("A", "B"), repository.load().learning.map { it.title })
    }

    @Test
    fun aSongThatUsedToBeInTwoHalvesIsOneWithWhatWasLearnedOfIt() {
        folder.newFile("setlist.tsv").writeText(
            line("Las Mañanitas", stepsDone = 4) + line("Las Mañanitas, second half", stepsDone = 1) + line("Habanera", stepsDone = 2)
        )

        val pieces = repository.load().pieces

        assertEquals(listOf("Las Mañanitas", "Habanera"), pieces.map { it.title })
        assertEquals("only the first half was learned", 0..29, pieces[0].part)
        assertEquals(4, pieces[0].stepsDone)
    }

    @Test
    fun aSecondHalfOnItsOwnBecomesTheWholeSongToLearn() {
        folder.newFile("setlist.tsv").writeText(line("Las Mañanitas, second half", stepsDone = 3))

        assertEquals(Setlist(listOf(Showpiece("Las Mañanitas"))), repository.load())
    }

    @Test
    fun theWholeSongSavedNowStaysWhole() {
        val setlist = Setlist(listOf(Showpiece("Las Mañanitas", stepsDone = 2)))
        repository.save(setlist)

        assertEquals(setlist, repository.load())
    }

    /** A riff as version 0.38 saved it. */
    private fun line(title: String, stepsDone: Int): String =
        java.net.URLEncoder.encode(title, "UTF-8") + "\t$stepsDone\t45\t70\t0\t-\t-\t0\t0\t-\t-\n"
}
