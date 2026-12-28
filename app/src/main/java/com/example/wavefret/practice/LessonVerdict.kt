package com.example.wavefret.practice

import com.example.wavefret.practice.progression.LessonPass
import com.example.wavefret.practice.progression.LessonProgress
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult

/** How a run at a lesson went, as the end card puts it. */
enum class LessonOutcome {
    /** Played in the player's own time, which finds the notes but passes nothing. */
    NOTES_FOUND,

    /** The run that passed the lesson. */
    PASSED,

    /** The right notes, evenly. */
    ALL_RIGHT,

    /** All right at the slow speed, which leads to the next one but does not count. */
    READY_FOR_SPEED,

    /** The right notes, unevenly. */
    UNEVEN,

    /** Too many notes missed. */
    MISSED
}

/**
 * What a run at a lesson was worth and the one thing to do next.
 *
 * @property outcome How it went. Type: LessonOutcome
 * @property progress How far the lesson is from passed. Type: LessonProgress
 * @property nextSpeed Another speed to try it at, or null for the same. Type: PracticeSpeed?
 * @property movesOn Whether another lesson is the better next step. Type: Boolean
 */
data class LessonVerdict(
    val outcome: LessonOutcome,
    val progress: LessonProgress,
    val nextSpeed: PracticeSpeed?,
    val movesOn: Boolean
) {
    companion object {
        private const val TOO_FAST_PERCENT = 60

        /**
         * @param run The run that just ended. Type: PracticeResult
         * @param speed Speed it was played at. Type: PracticeSpeed
         * @param before The lesson before it. Type: LessonProgress
         * @param after The lesson with it counted. Type: LessonProgress
         * @param isExperienced Whether one clean run at full speed passes lessons for this player. Type: Boolean
         * @return What it was worth. Type: LessonVerdict
         */
        fun of(
            run: PracticeResult, speed: PracticeSpeed, before: LessonProgress, after: LessonProgress, isExperienced: Boolean = false
        ): LessonVerdict {
            val outcome = when {
                run.practiceMode != PracticeMode.TEMPO -> LessonOutcome.NOTES_FOUND
                after.isPassed && !before.isPassed -> LessonOutcome.PASSED
                LessonPass.isAllRight(run) -> if (speed == PracticeSpeed.SLOW) LessonOutcome.READY_FOR_SPEED else LessonOutcome.ALL_RIGHT
                LessonPass.hasRightNotes(run) -> LessonOutcome.UNEVEN
                else -> LessonOutcome.MISSED
            }
            val slower = PracticeSpeed.entries.getOrNull(speed.ordinal - 1)
            val nextSpeed = when (outcome) {
                LessonOutcome.NOTES_FOUND, LessonOutcome.PASSED -> null
                LessonOutcome.READY_FOR_SPEED -> PracticeSpeed.MEDIUM
                LessonOutcome.ALL_RIGHT -> PracticeSpeed.FULL.takeIf { speed == PracticeSpeed.MEDIUM && (after.isPassed || isExperienced) }
                LessonOutcome.UNEVEN -> slower
                LessonOutcome.MISSED -> slower.takeIf { run.scorePercent < TOO_FAST_PERCENT }
            }
            val hasNothingLeft = after.isPassed && nextSpeed == null && outcome != LessonOutcome.UNEVEN && outcome != LessonOutcome.MISSED
            return LessonVerdict(outcome, after, nextSpeed, movesOn = hasNothingLeft || after.isDoneForToday)
        }
    }
}
