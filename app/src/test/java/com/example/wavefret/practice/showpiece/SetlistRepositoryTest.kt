package com.example.wavefret.practice.showpiece

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.common.storage.AppStorageDirectoryProvider
import com.example.wavefret.practice.BuiltInExercises
import com.example.wavefret.practice.TabTextParser
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SetlistRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val repository by lazy {
        SetlistRepository(object : AppStorageDirectoryProvider {
            override fun baseDirectoryPath(): String = folder.root.path
        })
    }

    @Test
    fun remembersHowOftenARiffCameBack() {
        val known = Setlist(listOf(Showpiece("Riff", stepsDone = 4, daysFromMemory = 3, lastDayFromMemory = 90, comebacks = 2)))
        repository.save(known)

        assertEquals(known, repository.load())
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
    fun aListSavedBeforeLearningMemorizeIsKept() {
        folder.newFile("setlist.tsv").writeText("#0.39\nHappy+Birthday\t2\t72\t100\t0\t-\t-\t2\t0\t-\t-\n")

        assertEquals(Setlist(listOf(Showpiece("Happy Birthday", 2, 72, 100, goodRuns = 2))), repository.load())
    }

    @Test
    fun whatIsKnownMemorizeIsKept() {
        val setlist = Setlist(listOf(Showpiece("A", 2, memorizedPhrases = setOf(0, 3, 11)), Showpiece("B", memorizedPhrases = emptySet())))

        repository.save(setlist)

        assertEquals(setlist, repository.load())
    }

    @Test
    fun aDamagedLineLosesOnlyThatPiece() {
        repository.save(Setlist(listOf(Showpiece("A"), Showpiece("B"))))
        val file = folder.root.listFiles()!!.single()
        file.writeText("broken\n" + file.readText())

        assertEquals(listOf("A", "B"), repository.load().learning.map { it.title })
    }

    @Test
    fun aLearnedFirstHalfLeadsOnToTheSecond() {
        folder.newFile("setlist.tsv").writeText(
            line("Las Mañanitas", stepsDone = 4) + line("Las Mañanitas, second half", stepsDone = 1) + line("Habanera", stepsDone = 2)
        )

        val pieces = repository.load().pieces

        assertEquals(listOf("Las Mañanitas", "Habanera"), pieces.map { it.title })
        assertEquals("the first half is known already", 30..59, pieces[0].part)
        assertEquals(1, pieces[0].stepsDone)
    }

    @Test
    fun aFirstHalfStillBeingLearnedGoesOn() {
        folder.newFile("setlist.tsv").writeText(line("Las Mañanitas", stepsDone = 2) + line("Las Mañanitas, second half", stepsDone = 0))

        val piece = repository.load().pieces.single()
        assertEquals(0..29, piece.part)
        assertEquals(2, piece.stepsDone)
    }

    @Test
    fun withBothHalvesLearnedOnlyTheWholeFromMemoryIsLeft() {
        folder.newFile("setlist.tsv").writeText(line("Las Mañanitas", stepsDone = 4) + line("Las Mañanitas, second half", stepsDone = 4))

        val piece = repository.load().pieces.single()
        assertEquals(null, piece.part)
        assertEquals(ShowStep.FROM_MEMORY, piece.nextStep)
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

    @Test
    fun theSongIsOnlyReadyOnceBothHalvesAreKnown() {
        repository.save(Setlist(listOf(Showpiece("Las Mañanitas", stepsDone = 4, part = 0..29))))
        val second = repository.load().pieces.single()
        assertEquals(Showpiece("Las Mañanitas", part = 30..59), second)

        repository.save(Setlist(listOf(second.copy(stepsDone = 4, daysFromMemory = 1))))
        val whole = repository.load().pieces.single()
        assertEquals(null, whole.part)
        assertEquals(ShowStep.FROM_MEMORY, whole.nextStep)
    }

    @Test
    fun aSongOfSixtyNotesIsPractisedWithoutChoosingAPart() {
        val song = BuiltInExercises(TabTextParser(BassTunings.STANDARD)).all().single { it.title == "Las Mañanitas" }

        assertEquals("so the daily practice offers it", song.title, Setlist(listOf(Showpiece(song.title))).riffToOpen(mapOf(song.title to song), today = 2, warmUp = null))
    }
}
