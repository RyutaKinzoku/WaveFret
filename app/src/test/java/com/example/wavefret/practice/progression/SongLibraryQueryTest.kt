package com.example.wavefret.practice.progression

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.TabNote
import com.example.wavefret.practice.songsearch.LearningStage
import com.example.wavefret.practice.songsearch.SongToLearn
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
        item("Another One Bites the Dust", 40, isImported = true),
        item("Billie Jean", 25, isImported = true),
        item("Octave jumps", 60, isImported = false)
    )

    @Test
    fun defaultQueryListsEverythingEasiestFirst() {
        val titles = SongLibraryQuery().apply(library).map { it.exercise.title }

        assertEquals(listOf("Open strings", "Billie Jean", "Another One Bites the Dust", "Octave jumps"), titles)
    }

    @Test
    fun hardestFirstReversesTheDifficultyOrder() {
        val titles = SongLibraryQuery(sortOrder = SongSortOrder.HARDEST_FIRST).apply(library).map { it.exercise.title }

        assertEquals("Octave jumps", titles.first())
    }

    @Test
    fun titleOrderIsAlphabeticalIgnoringCase() {
        val titles = SongLibraryQuery(sortOrder = SongSortOrder.TITLE).apply(library).map { it.exercise.title }

        assertEquals(listOf("Another One Bites the Dust", "Billie Jean", "Octave jumps", "Open strings"), titles)
    }

    @Test
    fun mySongsShowsOnlyImportedSongs() {
        val titles = SongLibraryQuery(source = SongSource.MY_SONGS).apply(library).map { it.exercise.title }

        assertEquals(listOf("Billie Jean", "Another One Bites the Dust"), titles)
    }

    @Test
    fun builtInShowsOnlyShippedExercises() {
        val titles = SongLibraryQuery(source = SongSource.BUILT_IN).apply(library).map { it.exercise.title }

        assertEquals(listOf("Open strings", "Octave jumps"), titles)
    }

    @Test
    fun searchMatchesAnyPartOfTheTitleIgnoringCaseAndSpaces() {
        val titles = SongLibraryQuery(searchText = "  bites ").apply(library).map { it.exercise.title }

        assertEquals(listOf("Another One Bites the Dust"), titles)
    }

    private val songsToLearn = listOf(
        SongToLearn("Stand By Me", "Ben E. King", focus = 0, stage = LearningStage.FOUNDATIONS),
        SongToLearn("Another One Bites the Dust", "Queen", focus = 0, stage = LearningStage.FOUNDATIONS),
        SongToLearn("Autumn Leaves", "Jazz standard", focus = 0, stage = LearningStage.SWING_AND_WALKING_BASS)
    )

    @Test
    fun allShowsTheSongsToLearnNotYetSavedInTeachingOrder() {
        val titles = SongLibraryQuery().songsToLearnShown(songsToLearn, library).map { it.title }

        assertEquals(listOf("Stand By Me", "Autumn Leaves"), titles)
    }

    @Test
    fun aSavedSongIsRecognisedWhateverItsCaseAndSpacing() {
        val savedAgain = library + item("  stand by me ", 20, isImported = true)

        val titles = SongLibraryQuery().songsToLearnShown(songsToLearn, savedAgain).map { it.title }

        assertEquals(listOf("Autumn Leaves"), titles)
    }

    @Test
    fun theToLearnFilterShowsOnlySongsToLearn() {
        val toLearn = SongLibraryQuery(source = SongSource.TO_LEARN)

        assertEquals(emptyList<ExercisePickerItem>(), toLearn.apply(library))
        assertEquals(2, toLearn.songsToLearnShown(songsToLearn, library).size)
    }

    @Test
    fun mySongsAndExercisesLeaveOutSongsToLearn() {
        assertEquals(emptyList<SongToLearn>(), SongLibraryQuery(source = SongSource.MY_SONGS).songsToLearnShown(songsToLearn, library))
        assertEquals(emptyList<SongToLearn>(), SongLibraryQuery(source = SongSource.BUILT_IN).songsToLearnShown(songsToLearn, library))
    }

    @Test
    fun searchFindsSongsToLearnByTitleOrArtist() {
        assertEquals(listOf("Autumn Leaves"), SongLibraryQuery(searchText = "jazz").songsToLearnShown(songsToLearn, library).map { it.title })
        assertEquals(listOf("Stand By Me"), SongLibraryQuery(searchText = "stand by").songsToLearnShown(songsToLearn, library).map { it.title })
    }

    @Test
    fun songsAreFoundAndSortedByTheTitleThePlayerSees() {
        val inSpanish = { title: String -> if (title == "Open strings") "Cuerdas al aire" else title }

        val found = SongLibraryQuery(searchText = "cuerdas").apply(library, inSpanish).map { it.exercise.title }
        val sorted = SongLibraryQuery(sortOrder = SongSortOrder.TITLE).apply(library, inSpanish).map { it.exercise.title }

        assertEquals(listOf("Open strings"), found)
        assertEquals(listOf("Another One Bites the Dust", "Billie Jean", "Open strings", "Octave jumps"), sorted)
    }
}
