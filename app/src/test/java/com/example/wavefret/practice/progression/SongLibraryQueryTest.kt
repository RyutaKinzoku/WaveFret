package com.example.wavefret.practice.progression

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.TabNote
import org.junit.Assert.assertEquals
import org.junit.Test

class SongLibraryQueryTest {

    private fun item(title: String, score: Int, isImported: Boolean) = ExercisePickerItem(
        exercise = Exercise(title, BassTunings.STANDARD, 80, listOf(TabNote(0, 0))),
        difficultyLevel = DifficultyLevel.forScore(score),
        bestScorePercent = null,
        isMastered = false,
        isRecommended = false,
        difficultyScore = score,
        isImported = isImported
    )

    private val library = listOf(
        item("Open strings", 5, isImported = false),
        item("Apples and Rain", 40, isImported = true),
        item("Blue Lantern", 25, isImported = true),
        item("Octave jumps", 60, isImported = false)
    )

    @Test
    fun defaultQueryListsEverythingEasiestFirst() {
        val titles = SongLibraryQuery().apply(library).map { it.exercise.title }

        assertEquals(listOf("Open strings", "Blue Lantern", "Apples and Rain", "Octave jumps"), titles)
    }

    @Test
    fun hardestFirstReversesTheDifficultyOrder() {
        val titles = SongLibraryQuery(sortOrder = SongSortOrder.HARDEST_FIRST).apply(library).map { it.exercise.title }

        assertEquals("Octave jumps", titles.first())
    }

    @Test
    fun titleOrderIsAlphabeticalIgnoringCase() {
        val titles = SongLibraryQuery(sortOrder = SongSortOrder.TITLE).apply(library).map { it.exercise.title }

        assertEquals(listOf("Apples and Rain", "Blue Lantern", "Octave jumps", "Open strings"), titles)
    }

    @Test
    fun mySongsShowsOnlyImportedSongs() {
        val titles = SongLibraryQuery(source = SongSource.MY_SONGS).apply(library).map { it.exercise.title }

        assertEquals(listOf("Blue Lantern", "Apples and Rain"), titles)
    }

    @Test
    fun builtInShowsOnlyShippedExercises() {
        val titles = SongLibraryQuery(source = SongSource.BUILT_IN).apply(library).map { it.exercise.title }

        assertEquals(listOf("Open strings", "Octave jumps"), titles)
    }

    @Test
    fun searchMatchesAnyPartOfTheTitleIgnoringCaseAndSpaces() {
        val titles = SongLibraryQuery(searchText = "  apples ").apply(library).map { it.exercise.title }

        assertEquals(listOf("Apples and Rain"), titles)
    }

    @Test
    fun songsAreFoundAndSortedByTheTitleThePlayerSees() {
        val inSpanish = { title: String -> if (title == "Open strings") "Cuerdas al aire" else title }

        val found = SongLibraryQuery(searchText = "cuerdas").apply(library, inSpanish).map { it.exercise.title }
        val sorted = SongLibraryQuery(sortOrder = SongSortOrder.TITLE).apply(library, inSpanish).map { it.exercise.title }

        assertEquals(listOf("Open strings"), found)
        assertEquals(listOf("Apples and Rain", "Blue Lantern", "Open strings", "Octave jumps"), sorted)
    }
}
