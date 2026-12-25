package com.example.wavefret.practice

import kotlin.math.ceil

/**
 * Snapshot of how far through an exercise the player is.
 *
 * @property currentNoteIndex Index of the note now expected; equals noteCount once complete. Type: Int
 * @property noteCount Total notes in the exercise. Type: Int
 * @property hitCount Notes played correctly so far. Type: Int
 * @property missCount Notes missed so far (only tempo mode can miss). Type: Int
 * @property lastReading How the most recent buffer compared to the expected note. Type: PitchReading
 * @property playheadPosition Where playback is, in fractional note positions; in wait
 *   mode this is simply the current note. Type: Double
 * @property missedNoteIndices Indices of the notes scored as missed. Type: Set<Int>
 * @property hitOffsetsMillis In tempo mode, how far from its beat each hit note was played, by note index, in ms. Type: Map<Int, Long>
 */
data class PracticeProgress(
    val currentNoteIndex: Int,
    val noteCount: Int,
    val hitCount: Int,
    val missCount: Int,
    val lastReading: PitchReading,
    val playheadPosition: Double = currentNoteIndex.toDouble(),
    val missedNoteIndices: Set<Int> = emptySet(),
    val hitOffsetsMillis: Map<Int, Long> = emptyMap()
) {
    /** True once every note has been either hit or missed. Type: Boolean */
    val isComplete: Boolean get() = currentNoteIndex >= noteCount

    /** Beats left of the count before the first note; 0 once it is due. Type: Int */
    val beatsUntilStart: Int get() = ceil(-playheadPosition).toInt().coerceAtLeast(0)
}
