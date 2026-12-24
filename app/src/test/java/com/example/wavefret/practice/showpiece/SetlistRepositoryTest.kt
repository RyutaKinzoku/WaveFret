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
        val setlist = Setlist(listOf(Showpiece("Ñandú\t1", 2, 45, 70, 1, part = 4..19), Showpiece("B")))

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
}
