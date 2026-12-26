package com.example.wavefret.practice

import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * How fast a lesson is played in tempo mode. A lesson starts slow and
 * speeds up once it has been played well three times, so its written tempo is where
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
     * @param lessonTitle A lesson's title. Type: String
     * @param results Practice history. Type: List<PracticeResult>
     * @return Good runs of it at this speed. Type: Int
     */
    fun goodRuns(lessonTitle: String, results: List<PracticeResult>): Int = results.count {
        it.practiceMode == PracticeMode.TEMPO && isPassed(it.scorePercent) && it.isSteady && it.exerciseTitle == resultTitle(lessonTitle)
    }

    /**
     * @param scorePercent Score of a run at this speed. Type: Int
     * @param goodRuns Good runs at this speed, that one included. Type: Int
     * @param isSteady Whether its notes came evenly. Type: Boolean
     * @return The speed to try next, or null to stay at this one. Type: PracticeSpeed?
     */
    fun suggestedAfter(scorePercent: Int, goodRuns: Int, isSteady: Boolean = true): PracticeSpeed? = when {
        isPassed(scorePercent) -> if (isSteady && goodRuns >= GOOD_RUNS_NEEDED) entries.getOrNull(ordinal + 1) else null
        scorePercent < TOO_FAST_PERCENT -> entries.getOrNull(ordinal - 1)
        else -> null
    }

    companion object {
        /** Good runs at a speed before the next one; one can be luck. Type: Int */
        const val GOOD_RUNS_NEEDED = 3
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
         * @return The speed after the fastest one the player has mastered, or slow if none. Type: PracticeSpeed
         */
        fun startingFor(lessonTitle: String, results: List<PracticeResult>): PracticeSpeed {
            val fastestMastered = entries.lastOrNull { speed ->
                val goodRuns = speed.goodRuns(lessonTitle, results)
                // Before 0.35 one good run was enough, so whoever has already played a faster speed stays there
                val hasMovedOn = entries.any { faster -> faster > speed && results.any { it.practiceMode == PracticeMode.TEMPO && it.exerciseTitle == faster.resultTitle(lessonTitle) } }
                goodRuns >= GOOD_RUNS_NEEDED || goodRuns > 0 && (hasMovedOn || speed == FULL)
            } ?: return SLOW
            return entries.getOrElse(fastestMastered.ordinal + 1) { FULL }
        }
    }
}
