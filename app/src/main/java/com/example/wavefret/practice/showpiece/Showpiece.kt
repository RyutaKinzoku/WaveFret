package com.example.wavefret.practice.showpiece

import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.progression.PracticeMode
import kotlin.math.roundToInt

/**
 * A riff the player is learning to play for other people, and how far they
 * have come. Steps already done are never taken back.
 *
 * @property title Title of its lesson. Type: String
 * @property stepsDone Steps of [ShowStep] completed. Type: Int
 * @property firstPercent Score of the first run played in time, to compare with; null before it. Type: Int?
 * @property bestPercent Best score played in time, or null. Type: Int?
 * @property roughRuns Runs in a row that did not complete the current step. Type: Int
 * @property part First and last note to learn, or null for the whole lesson. Type: IntRange?
 */
data class Showpiece(
    val title: String,
    val stepsDone: Int = 0,
    val firstPercent: Int? = null,
    val bestPercent: Int? = null,
    val roughRuns: Int = 0,
    val part: IntRange? = null
) {
    /** The step to practise now, or null once all are done. Type: ShowStep? */
    val nextStep: ShowStep? get() = ShowStep.entries.getOrNull(stepsDone)

    /** Whether the player can play it from memory. Type: Boolean */
    val isReady: Boolean get() = nextStep == null

    /** Whether the same step has gone badly often enough to change the approach. Type: Boolean */
    val isStuck: Boolean get() = roughRuns >= ROUGH_RUNS_UNTIL_STUCK

    /** @return The next run at it; one from memory if it is ready. Type: ShowpieceAttempt */
    fun attempt(): ShowpieceAttempt = ShowpieceAttempt(this, nextStep ?: ShowStep.FROM_MEMORY)

    /**
     * @param lesson The riff's lesson. Type: Exercise
     * @return Whether it is too long to play for someone, so the player should pick a part first. Type: Boolean
     */
    fun needsPart(lesson: Exercise): Boolean = part == null && lesson.noteCount > LONGEST_RIFF_NOTES

    /**
     * @param lesson The riff's lesson. Type: Exercise
     * @return What to practise of it; all of it if the part no longer fits. Type: Exercise
     */
    fun lessonFrom(lesson: Exercise): Exercise = if (part != null && part.last < lesson.noteCount) lesson.excerpt(part) else lesson

    private companion object {
        const val LONGEST_RIFF_NOTES = 40
        const val ROUGH_RUNS_UNTIL_STUCK = 3
    }
}

/**
 * One run at a showpiece.
 *
 * @property piece The piece before the run. Type: Showpiece
 * @property step What is practised. Type: ShowStep
 */
data class ShowpieceAttempt(val piece: Showpiece, val step: ShowStep) {

    /**
     * @param lessonTempoBpm The riff's real tempo. Type: Int
     * @return The tempo to play this run at; slower than the step's own when the player is stuck. Type: Int
     */
    fun tempoBpm(lessonTempoBpm: Int): Int {
        val easedShare = if (piece.isStuck) EASED_SHARE else 1.0
        return (lessonTempoBpm * step.tempoShare * easedShare).roundToInt().coerceAtLeast(1)
    }

    /**
     * @param scorePercent How the run went. Type: Int
     * @return The piece after it, and what changed. Type: ShowpieceResult
     */
    fun finish(scorePercent: Int): ShowpieceResult {
        val measured = if (step.practiceMode != PracticeMode.TEMPO) piece else piece.copy(
            firstPercent = piece.firstPercent ?: scorePercent,
            bestPercent = maxOf(piece.bestPercent ?: 0, scorePercent)
        )
        val isPassed = scorePercent >= step.passPercent
        return when {
            piece.isReady -> ShowpieceResult(measured, ShowpieceOutcome.STILL_READY)
            isPassed && piece.isStuck -> ShowpieceResult(measured.copy(roughRuns = 0), ShowpieceOutcome.UNSTUCK)
            isPassed -> {
                val advanced = measured.copy(stepsDone = piece.stepsDone + 1, roughRuns = 0)
                ShowpieceResult(advanced, if (advanced.isReady) ShowpieceOutcome.READY else ShowpieceOutcome.STEP_DONE)
            }
            else -> {
                val rough = measured.copy(roughRuns = piece.roughRuns + 1)
                ShowpieceResult(rough, if (rough.isStuck) ShowpieceOutcome.STUCK else ShowpieceOutcome.NOT_YET)
            }
        }
    }

    private companion object {
        /** Share of a step's tempo when it needs another way in. Type: Double */
        const val EASED_SHARE = 0.8
    }
}

/**
 * @property piece The piece after a run. Type: Showpiece
 * @property outcome What the run changed. Type: ShowpieceOutcome
 */
data class ShowpieceResult(val piece: Showpiece, val outcome: ShowpieceOutcome)

/** What a run at a showpiece changed. */
enum class ShowpieceOutcome {
    /** The step is done; the next one is waiting. */
    STEP_DONE,

    /** The step needs another go. */
    NOT_YET,

    /** Several goes did not do it, so the next one is slower. */
    STUCK,

    /** The slower go went well, so the next one is at the step's own speed. */
    UNSTUCK,

    /** Played from memory for the first time. */
    READY,

    /** Played again after it was ready; it stays ready however it went. */
    STILL_READY
}
