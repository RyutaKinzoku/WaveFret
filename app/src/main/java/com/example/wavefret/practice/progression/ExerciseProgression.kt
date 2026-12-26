package com.example.wavefret.practice.progression

import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.practice.Exercise

/**
 * Turns difficulty ratings and practice history into a learning path:
 * exercises ordered easiest first, which ones are mastered, and what to
 * play next, which is never one lesson over and over.
 * Mastery requires playing in time, so only tempo-mode runs count
 * towards it.
 *
 * @property difficultyScorer Rates each exercise. Type: DifficultyScorer
 * @property masteryScorePercent Tempo-mode score needed to master an exercise. Type: Int
 */
class ExerciseProgression(
    private val difficultyScorer: DifficultyScorer,
    private val masteryScorePercent: Int = DEFAULT_MASTERY_SCORE_PERCENT
) {

    /**
     * @param exercises Exercises to order. Type: List<Exercise>
     * @return The exercises with their ratings, easiest first (stable for ties). Type: List<RankedExercise>
     */
    fun orderedByDifficulty(exercises: List<Exercise>): List<RankedExercise> {
        return exercises
            .map { RankedExercise(it, difficultyScorer.score(it)) }
            .sortedBy { it.difficultyScore.overallScore }
    }

    /**
     * @param exerciseTitle Exercise to check. Type: String
     * @param results Practice history. Type: List<PracticeResult>
     * @return True if a tempo-mode run reached the mastery score. Type: Boolean
     */
    fun isMastered(exerciseTitle: String, results: List<PracticeResult>): Boolean {
        return results.any {
            it.exerciseTitle == exerciseTitle && it.practiceMode == PracticeMode.TEMPO &&
                it.scorePercent >= masteryScorePercent
        }
    }

    /**
     * Today's lesson until it is enough for today, then one lesson waiting
     * from an earlier day, then the easiest new one. Once none are new,
     * whichever has been left the longest.
     *
     * @param exercises Exercises available. Type: List<Exercise>
     * @param results Practice history. Type: List<PracticeResult>
     * @param today Local day number. Type: Long
     * @param justPlayed Title of the lesson to move on from, or null. Type: String?
     * @return What to play next, or null if everything is passed or was played enough today. Type: Exercise?
     */
    fun recommendNext(exercises: List<Exercise>, results: List<PracticeResult>, today: Long, justPlayed: String? = null): Exercise? {
        val lessons = orderedByDifficulty(suggestable(exercises)).map { it.exercise }
            .map { it to LessonPass.progressOf(it.title, results, today) }
        val (playedToday, notToday) = lessons.partition { (_, progress) -> progress.wasPlayedToday }
        val unpassed = notToday.filterNot { (lesson, progress) -> progress.isPassed || lesson.title == justPlayed }
        val (new, started) = unpassed.partition { (_, progress) -> progress.lastRunAtMillis == null }
        val longestLeft = started.sortedBy { (_, progress) -> progress.lastRunAtMillis }

        val openToday = playedToday.filterNot { (lesson, progress) ->
            progress.isPassed || progress.isDoneForToday || lesson.title == justPlayed
        }
            .maxByOrNull { (_, progress) -> progress.lastRunAtMillis ?: 0 }
        val hasOneComeBackToday = playedToday.any { (_, progress) -> (progress.firstDay ?: today) < today && !progress.wasPassedBeforeToday }
        val waiting = longestLeft.firstOrNull { (_, progress) ->
            progress.dots > 0 || today - LocalDay.of(progress.lastRunAtMillis ?: 0) <= DAYS_WORTH_COMING_BACK
        }.takeUnless { hasOneComeBackToday }
        return (openToday ?: waiting ?: new.firstOrNull() ?: longestLeft.firstOrNull())?.first
    }

    /**
     * @param exercises Exercises available. Type: List<Exercise>
     * @param results Practice history. Type: List<PracticeResult>
     * @param today Local day number. Type: Long
     * @return Whether every lesson that would be suggested is passed. Type: Boolean
     */
    fun isEverythingPassed(exercises: List<Exercise>, results: List<PracticeResult>, today: Long): Boolean =
        suggestable(exercises).all { LessonPass.progressOf(it.title, results, today).isPassed }

    /**
     * @param exercises Exercises available. Type: List<Exercise>
     * @return Those short enough to suggest. Type: List<Exercise>
     */
    private fun suggestable(exercises: List<Exercise>): List<Exercise> = exercises.filter { it.noteCount <= LONGEST_LESSON_NOTES }

    /**
     * @param exerciseTitle Exercise to check. Type: String
     * @param results Practice history. Type: List<PracticeResult>
     * @return Highest score in any mode, or null if never completed. Type: Int?
     */
    fun bestScorePercent(exerciseTitle: String, results: List<PracticeResult>): Int? {
        return results.filter { it.exerciseTitle == exerciseTitle }.maxOfOrNull { it.scorePercent }
    }

    private companion object {
        const val DEFAULT_MASTERY_SCORE_PERCENT = 90
        const val DAYS_WORTH_COMING_BACK = 7

        /** Three runs of a longer song are a job, not a lesson; it can still be chosen and passed. */
        const val LONGEST_LESSON_NOTES = 60
    }
}
