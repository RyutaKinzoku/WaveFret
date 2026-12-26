package com.example.wavefret.practice

import com.example.wavefret.practice.progression.PracticeMode
import kotlin.math.roundToInt

/** How practising a tricky bit ended. */
enum class TrickyEnding {
    /** Played clean three times at the speed it went wrong at. */
    GOT_IT,

    /** Not yet, but more of the same would stop helping. */
    ENOUGH_FOR_NOW
}

/**
 * Practising a tricky bit: once in the player's own time to find the notes,
 * then in time, faster after each clean pass. Nothing done is taken away,
 * and it always ends soon.
 *
 * @property passage The notes, at the speed they went wrong at. Type: Exercise
 * @property hasFoundNotes Whether the untimed first pass is over. Type: Boolean
 * @property cleanPasses Clean passes so far, of [CLEAN_PASSES_NEEDED]. Type: Int
 * @property timedPasses Passes played in time so far. Type: Int
 */
data class TrickyDrill(
    private val passage: Exercise,
    val hasFoundNotes: Boolean = false,
    val cleanPasses: Int = 0,
    private val timedPasses: Int = 0
) {
    /** How the next pass is played. Type: PracticeMode */
    val practiceMode: PracticeMode get() = if (hasFoundNotes) PracticeMode.TEMPO else PracticeMode.WAIT

    /** What the next pass plays, at its speed. Type: Exercise */
    val lesson: Exercise get() = passage.copy(tempoBpm = tempoBpmAfter(cleanPasses.coerceAtMost(SPEED_SHARES.lastIndex)))

    /** Tempo of the fastest clean pass, or null before any. Type: Int? */
    val fastestCleanBpm: Int? get() = if (cleanPasses == 0) null else tempoBpmAfter(cleanPasses - 1)

    /** How it ended, or null while there are passes left. Type: TrickyEnding? */
    val ending: TrickyEnding?
        get() = when {
            cleanPasses >= CLEAN_PASSES_NEEDED -> TrickyEnding.GOT_IT
            timedPasses >= MOST_TIMED_PASSES -> TrickyEnding.ENOUGH_FOR_NOW
            else -> null
        }

    /**
     * @param missCount Notes missed in the pass just played. Type: Int
     * @param isSteady Whether its notes came evenly. Type: Boolean
     * @return Where that leaves the player. Type: TrickyDrill
     */
    fun afterPass(missCount: Int, isSteady: Boolean = true): TrickyDrill {
        if (!hasFoundNotes) return copy(hasFoundNotes = true)
        return copy(cleanPasses = if (hasRightNotes(missCount) && isSteady) cleanPasses + 1 else cleanPasses, timedPasses = timedPasses + 1)
    }

    /**
     * @param missCount Notes missed in a pass. Type: Int
     * @return Whether that few still make it a clean one. Type: Boolean
     */
    fun hasRightNotes(missCount: Int): Boolean = missCount <= if (passage.noteCount >= NOTES_TO_FORGIVE_A_MISS) 1 else 0

    /**
     * @param cleanPassCount Clean passes before the pass. Type: Int
     * @return Its tempo. Type: Int
     */
    private fun tempoBpmAfter(cleanPassCount: Int): Int =
        (passage.tempoBpm * SPEED_SHARES[cleanPassCount]).roundToInt().coerceAtLeast(minOf(SLOWEST_BPM, passage.tempoBpm))

    companion object {
        /** Shares of the run's speed, one per clean pass; three at its own speed, because one or two can be luck. */
        private val SPEED_SHARES = listOf(0.6, 0.8, 1.0, 1.0, 1.0)
        private const val SLOWEST_BPM = 40
        private const val MOST_TIMED_PASSES = 9
        private const val NOTES_TO_FORGIVE_A_MISS = 6

        /** Type: Int */
        val CLEAN_PASSES_NEEDED = SPEED_SHARES.size
    }
}
