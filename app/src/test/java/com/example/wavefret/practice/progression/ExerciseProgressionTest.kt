package com.example.wavefret.practice.progression

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.TabNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseProgressionTest {

    private val exerciseProgression = ExerciseProgression(DifficultyScorer(), masteryScorePercent = 90)

    private val easy = Exercise("Easy", BassTunings.STANDARD, 60, listOf(TabNote(0, 0), TabNote(0, 0)))
    private val medium = Exercise("Medium", BassTunings.STANDARD, 100, listOf(TabNote(0, 3), TabNote(2, 5), TabNote(1, 2)))
    private val hard = Exercise("Hard", BassTunings.STANDARD, 160, listOf(TabNote(0, 1), TabNote(3, 12), TabNote(0, 3)))

    private fun result(title: String, mode: PracticeMode, scorePercent: Int) =
        PracticeResult(title, mode, scorePercent, hitCount = scorePercent, missCount = 100 - scorePercent, completedAtMillis = 0)

    @Test
    fun ordersExercisesFromEasiestToHardest() {
        val ordered = exerciseProgression.orderedByDifficulty(listOf(hard, easy, medium))

        assertEquals(listOf("Easy", "Medium", "Hard"), ordered.map { it.exercise.title })
    }

    @Test
    fun exerciseIsMasteredOnlyByAGoodEnoughTempoModeScore() {
        assertTrue(exerciseProgression.isMastered("Easy", listOf(result("Easy", PracticeMode.TEMPO, 95))))
        assertFalse(exerciseProgression.isMastered("Easy", listOf(result("Easy", PracticeMode.TEMPO, 80))))
        assertFalse(exerciseProgression.isMastered("Easy", listOf(result("Easy", PracticeMode.WAIT, 100))))
    }

    /** Runs with the metronome, all right unless told otherwise, on days counted back from today. */
    private fun played(title: String, daysAgo: Int, times: Int = 1, misses: Int = 0) =
        List(times) { PracticeResult(title, PracticeMode.TEMPO, 100, 10, misses, (TODAY - daysAgo) * 86_400_000L + 43_200_000L + it) }

    private fun next(vararg results: List<PracticeResult>) =
        exerciseProgression.recommendNext(listOf(hard, medium, easy), results.asList().flatten(), TODAY)?.title

    @Test
    fun startsWithTheEasiest() {
        assertEquals("Easy", next())
        assertEquals("wait mode passes nothing", "Easy", next(listOf(result("Easy", PracticeMode.WAIT, 100))))
    }

    @Test
    fun staysOnTodaysLessonUntilItIsEnoughForToday() {
        assertEquals("Medium", next(played("Medium", daysAgo = 0)))
        assertEquals("Easy", next(played("Medium", daysAgo = 0, times = 2)))
        assertEquals("Medium", next(played("Medium", daysAgo = 0, times = 3, misses = 5)))
        assertEquals("Easy", next(played("Medium", daysAgo = 0, times = 4, misses = 5)))
    }

    @Test
    fun aNewDayStartsWithTheLessonThatHasWaitedLongest() {
        assertEquals("Hard", next(played("Medium", daysAgo = 1, times = 2), played("Hard", daysAgo = 2, times = 2)))
    }

    @Test
    fun onlyOneLessonADayComesBack() {
        val passedToday = played("Hard", daysAgo = 2, times = 2) + played("Hard", daysAgo = 0)

        assertEquals("Easy", next(passedToday, played("Medium", daysAgo = 1, times = 2)))
    }

    @Test
    fun aLessonLeftLongAgoComesBackOnlyWhenNothingIsNew() {
        val longAgo = played("Medium", daysAgo = 30, misses = 5)

        assertEquals("Easy", next(longAgo))
        assertEquals("Medium", next(longAgo, passed("Easy"), passed("Hard")))
    }

    private fun passed(title: String) = played(title, daysAgo = 9, times = 2) + played(title, daysAgo = 8)

    @Test
    fun recommendsNothingOnceEverythingIsPassed() {
        assertNull(next(passed("Easy"), passed("Medium"), passed("Hard")))
    }

    /** A song is worth the work, once the short lessons have taught what it needs. */
    @Test
    fun longSongsAreSuggestedOnceTheShortLessonsArePassed() {
        val song = Exercise("Song", BassTunings.STANDARD, 60, List(300) { TabNote(0, 0) })
        fun next(vararg results: List<PracticeResult>) =
            exerciseProgression.recommendNext(listOf(song, easy, medium), results.asList().flatten(), TODAY)?.title

        assertEquals("Easy", next())
        assertEquals("Medium", next(passed("Easy")))
        assertEquals("Song", next(passed("Easy"), passed("Medium")))
        assertEquals("one already started is gone on with", "Song", next(played("Song", daysAgo = 0)))
        assertFalse(exerciseProgression.isEverythingPassed(listOf(easy, song), passed("Easy"), TODAY))
        assertTrue(exerciseProgression.isEverythingPassed(listOf(easy, song), passed("Easy") + passed("Song"), TODAY))
    }

    @Test
    fun bestScoreIsTheHighestScoreInEitherMode() {
        val results = listOf(result("Easy", PracticeMode.WAIT, 100), result("Easy", PracticeMode.TEMPO, 70))

        assertEquals(100, exerciseProgression.bestScorePercent("Easy", results))
        assertNull(exerciseProgression.bestScorePercent("Hard", results))
    }

    private companion object {
        const val TODAY = 20_000L
    }
}
