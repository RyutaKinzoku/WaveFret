package com.example.wavefret.practice

import com.example.wavefret.practice.progression.LessonPass
import com.example.wavefret.practice.progression.PracticeResult
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * How fast a lesson is played in tempo mode. A lesson starts slow and
 * speeds up as it is played well, so its written tempo is where
 * practice leads and not where it begins.
 *
 * @property tempoShare Share of the lesson's own tempo. Type: Double
 * @property resultSuffix Added to the title in the practice history, so a slow run is kept apart from the lesson's own score. Type: String
 */
enum class PracticeSpeed(private val tempoShare: Double, private val resultSuffix: String) {
    /** Half speed: time to find each note. */
    SLOW(0.5, " (slow)"),

    /** Three quarters. */
    MEDIUM(0.75, " (medium)"),

    /** The lesson's own tempo. */
    FULL(1.0, "");

    /**
     * @param lesson A lesson at its own tempo. Type: Exercise
     * @return The lesson at this speed. Type: Exercise
     */
    fun applyTo(lesson: Exercise): Exercise = if (this == FULL) lesson else lesson.atTempo(tempoFor(lesson.tempoBpm)).copy(
        noteOnsetsMillis = lesson.noteOnsetsMillis?.map { (it / tempoShare).roundToLong() }
    )

    /**
     * @param lessonTempoBpm A lesson's own tempo. Type: Int
     * @return The tempo at this speed. Type: Int
     */
    fun tempoFor(lessonTempoBpm: Int): Int = (lessonTempoBpm * tempoShare).roundToInt().coerceAtLeast(1)

    /**
     * @param lessonTitle A lesson's title. Type: String
     * @return The title its runs at this speed are kept under. Type: String
     */
    fun resultTitle(lessonTitle: String): String = lessonTitle + resultSuffix

    companion object {
        /**
         * One run all right leads from slow to medium, where the lesson is
         * passed; its own speed comes after that.
         *
         * @param lessonTitle A lesson's title. Type: String
         * @param results Practice history. Type: List<PracticeResult>
         * @param isExperienced Whether the player has played for years. Type: Boolean
         * @return The speed to begin at. Type: PracticeSpeed
         */
        fun startingFor(lessonTitle: String, results: List<PracticeResult>, isExperienced: Boolean = false): PracticeSpeed {
            if (isExperienced) return FULL
            val speedsPlayedRight = entries.filter { speed ->
                results.any { it.exerciseTitle == speed.resultTitle(lessonTitle) && LessonPass.isAllRight(it) }
            }
            return when {
                FULL in speedsPlayedRight || LessonPass.progressOf(lessonTitle, results, today = 0).isPassed -> FULL
                speedsPlayedRight.isNotEmpty() -> MEDIUM
                else -> SLOW
            }
        }
    }
}
