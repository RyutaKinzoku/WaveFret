package com.example.wavefret.practice

import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * How fast a lesson is played in tempo mode. A lesson starts slow and
 * speeds up once it has been played well, so its written tempo is where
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
    fun applyTo(lesson: Exercise): Exercise = if (this == FULL) lesson else lesson.copy(
        tempoBpm = tempoFor(lesson.tempoBpm),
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

    /**
     * @param scorePercent Score of a run at this speed. Type: Int
     * @return The speed to try next, or null to stay at this one. Type: PracticeSpeed?
     */
    fun suggestedAfter(scorePercent: Int): PracticeSpeed? = when {
        isPassed(scorePercent) -> entries.getOrNull(ordinal + 1)
        scorePercent < TOO_FAST_PERCENT -> entries.getOrNull(ordinal - 1)
        else -> null
    }

    companion object {
        private const val PASS_PERCENT = 80
        private const val TOO_FAST_PERCENT = 60

        /**
         * @param scorePercent Score of a run in tempo mode. Type: Int
         * @return True if it went well enough to move on. Type: Boolean
         */
        fun isPassed(scorePercent: Int): Boolean = scorePercent >= PASS_PERCENT

        /**
         * @param lessonTitle A lesson's title. Type: String
         * @param results Practice history. Type: List<PracticeResult>
         * @return The speed after the fastest one the player has passed, or slow if none. Type: PracticeSpeed
         */
        fun startingFor(lessonTitle: String, results: List<PracticeResult>): PracticeSpeed {
            val fastestPassed = entries.lastOrNull { speed ->
                results.any {
                    it.practiceMode == PracticeMode.TEMPO && isPassed(it.scorePercent) && it.exerciseTitle == speed.resultTitle(lessonTitle)
                }
            } ?: return SLOW
            return entries.getOrElse(fastestPassed.ordinal + 1) { FULL }
        }
    }
}
