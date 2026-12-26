package com.example.wavefret.practice.progression

import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.PracticeSpeed

/**
 * Builds the exercise picker's rows: easiest first, each with its level,
 * best score and mastery, and the next exercise to learn flagged.
 *
 * @property exerciseProgression Supplies ordering, mastery and recommendation. Type: ExerciseProgression
 */
class ExercisePickerItemsBuilder(private val exerciseProgression: ExerciseProgression) {

    /**
     * @param exercises Exercises available. Type: List<Exercise>
     * @param results Practice history. Type: List<PracticeResult>
     * @param today Local day number. Type: Long
     * @param importedTitles Titles of songs the player added. Type: Set<String>
     * @return Picker rows, easiest first. Type: List<ExercisePickerItem>
     */
    fun build(
        exercises: List<Exercise>,
        results: List<PracticeResult>,
        today: Long,
        importedTitles: Set<String> = emptySet()
    ): List<ExercisePickerItem> {
        val recommendedExercise = exerciseProgression.recommendNext(exercises, results, today)
        return exerciseProgression.orderedByDifficulty(exercises).map { rankedExercise ->
            val title = rankedExercise.exercise.title
            ExercisePickerItem(
                exercise = rankedExercise.exercise,
                difficultyLevel = rankedExercise.difficultyScore.level,
                bestScorePercent = exerciseProgression.bestScorePercent(title, results),
                isMastered = exerciseProgression.isMastered(title, results),
                isRecommended = rankedExercise.exercise == recommendedExercise,
                difficultyScore = rankedExercise.difficultyScore.overallScore,
                isImported = title in importedTitles,
                dots = LessonPass.progressOf(title, results, today).dots,
                wasPlayed = PracticeSpeed.entries.any { speed -> results.any { it.exerciseTitle == speed.resultTitle(title) } }
            )
        }
    }
}
