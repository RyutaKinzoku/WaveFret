package com.example.wavefret.practice.showpiece

import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult

/**
 * What helps after a run without the tab that fell apart. The click goes on
 * without the player, so with every note right one pause is enough to miss
 * nearly all of them; playing the whole song again only repeats being lost.
 */
enum class LostRun {
    /** Learn the missing phrases first. */
    MEMORIZE,

    /** The song is known; once more, slower. */
    SLOWER,

    /** More of it today would not help. */
    ENOUGH;

    companion object {
        private const val LOST_BELOW_PERCENT = 50
        private const val LOST_RUNS_ENOUGH = 2

        /**
         * @param piece The riff before the run. Type: Showpiece
         * @param knowsEverything Whether every phrase and pair of it is memorized. Type: Boolean
         * @param runsToday Today's runs of anything, the one just played last. Type: List<PracticeResult>
         * @return What to do, or null if that run wasn't lost. Type: LostRun?
         */
        fun of(piece: Showpiece, knowsEverything: Boolean, runsToday: List<PracticeResult>): LostRun? = when {
            piece.nextStep != ShowStep.FROM_MEMORY || runsToday.lastOrNull()?.let(::isLost) != true -> null
            knowsEverything -> if (isEnough(piece.title, runsToday)) ENOUGH else SLOWER
            runsToday.any { it.exerciseTitle == piece.title + PracticeResult.MEMORIZED_SUFFIX } -> ENOUGH
            else -> MEMORIZE
        }

        /**
         * @param title The riff's title. Type: String
         * @param runsToday Today's runs. Type: List<PracticeResult>
         * @return Whether it fell apart often enough for one day. Type: Boolean
         */
        fun isEnough(title: String, runsToday: List<PracticeResult>): Boolean =
            runsToday.count { it.exerciseTitle.removeSuffix(PracticeResult.PART_SUFFIX) == title && isLost(it) } >= LOST_RUNS_ENOUGH

        /**
         * @param run A finished run. Type: PracticeResult
         * @return Whether the player lost their place; with nothing heard, the microphone is the likelier cause. Type: Boolean
         */
        private fun isLost(run: PracticeResult): Boolean =
            run.practiceMode == PracticeMode.TEMPO && run.hitCount > 0 && run.scorePercent < LOST_BELOW_PERCENT
    }
}
