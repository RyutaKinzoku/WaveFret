package com.example.wavefret.practice.jam

import kotlin.math.abs
import kotlin.math.roundToInt

/** Counts how a set is going, note by note. */
class JamTally {

    /** Notes played in a row, up to now. Type: Int */
    var run: Int = 0
        private set

    /** Longest run in the set. Type: Int */
    var bestRun: Int = 0
        private set

    /** Notes played. Type: Int */
    var hits: Int = 0
        private set

    /** Notes asked for. Type: Int */
    var notes: Int = 0
        private set

    /** Notes played right on the beat. Type: Int */
    var inThePocket: Int = 0
        private set

    /** Share of the notes that were played, in percent. Type: Int */
    val hitPercent: Int get() = if (notes == 0) 0 else (hits * 100.0 / notes).roundToInt()

    /**
     * @param result How a note turned out. Type: NoteResult
     * @return Unit
     */
    fun onNote(result: NoteResult) {
        notes++
        val offset = result.offsetSeconds
        if (offset == null) {
            run = 0
            return
        }
        hits++
        run++
        bestRun = maxOf(bestRun, run)
        if (abs(offset) <= POCKET_SECONDS) inThePocket++
    }

    companion object {
        /** How close to the beat a note is "in the pocket", in seconds. Type: Double */
        const val POCKET_SECONDS = 0.05
    }
}
