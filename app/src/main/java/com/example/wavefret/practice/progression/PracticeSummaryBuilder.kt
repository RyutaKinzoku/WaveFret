package com.example.wavefret.practice.progression

import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.practice.Exercise

/**
 * Builds the end-of-run summary (the peak moment of a practice session)
 * from the finished run and the history before it.
 *
 * @property exerciseProgression Supplies mastery, best scores and recommendations. Type: ExerciseProgression
 */
class PracticeSummaryBuilder(private val exerciseProgression: ExerciseProgression) {

    /**
     * @param finishedResult The run that just finished. Type: PracticeResult
     * @param earlierResults History before this run. Type: List<PracticeResult>
     * @param exercises Exercises available. Type: List<Exercise>
     * @param lessonTitle The lesson's own title, which a slow run's result does not carry. Type: String
     * @return The summary to show. Type: PracticeSummary
     */
    fun build(
        finishedResult: PracticeResult,
        earlierResults: List<PracticeResult>,
        exercises: List<Exercise>,
        lessonTitle: String = finishedResult.exerciseTitle
    ): PracticeSummary {
        val title = finishedResult.exerciseTitle
        val previousBest = exerciseProgression.bestScorePercent(title, earlierResults)
        val resultsIncludingThisRun = earlierResults + finishedResult
        return PracticeSummary(
            result = finishedResult,
            rating = PerformanceRating.forScore(finishedResult.scorePercent),
            isNewBest = previousBest == null || finishedResult.scorePercent > previousBest,
            isJustMastered = !exerciseProgression.isMastered(title, earlierResults) &&
                exerciseProgression.isMastered(title, resultsIncludingThisRun),
            nextExercise = exerciseProgression.recommendNext(
                exercises, resultsIncludingThisRun, LocalDay.of(finishedResult.completedAtMillis), justPlayed = lessonTitle
            )
        )
    }
}
