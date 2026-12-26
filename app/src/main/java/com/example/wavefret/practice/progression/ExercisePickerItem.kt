package com.example.wavefret.practice.progression

import com.example.wavefret.practice.Exercise

/**
 * One row of the exercise picker, independent of Android Views.
 *
 * @property exercise The exercise. Type: Exercise
 * @property difficultyLevel Its difficulty band. Type: DifficultyLevel
 * @property bestScorePercent Best score so far, or null if never completed. Type: Int?
 * @property isMastered True once mastered in tempo mode. Type: Boolean
 * @property isRecommended True for the single exercise suggested next. Type: Boolean
 * @property difficultyScore Overall difficulty, 0..100, for sorting. Type: Int
 * @property isImported True for songs the player added, false for built-in exercises. Type: Boolean
 * @property dots Runs all right so far, of the three that pass it. Type: Int
 * @property wasPlayed True once it was played to the end at all. Type: Boolean
 */
data class ExercisePickerItem(
    val exercise: Exercise,
    val difficultyLevel: DifficultyLevel,
    val bestScorePercent: Int?,
    val isMastered: Boolean,
    val isRecommended: Boolean,
    val difficultyScore: Int = 0,
    val isImported: Boolean = false,
    val dots: Int = 0,
    val wasPlayed: Boolean = false
) {
    /** Type: Boolean */
    val isPassed: Boolean get() = dots >= LessonPass.RUNS_NEEDED
}
