package com.example.wavefret.practice

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Snaps a measured time in beats to the musical position it most likely
 * means. Beats are likelier than half beats and half beats than quarter
 * beats, so a small wobble does not turn into a busy rhythm.
 */
class BeatGrid {

    /**
     * @param beats Measured time or length, in beats. Type: Double
     * @return The likeliest position and how badly it fits. Type: Snap
     */
    fun snap(beats: Double): Snap = DIVISIONS.map { (stepsPerBeat, penalty) ->
        val snappedBeats = (beats * stepsPerBeat).roundToLong() / stepsPerBeat
        Snap(snappedBeats, abs(beats - snappedBeats) + penalty)
    }.minBy { it.cost }

    /**
     * @property beats Position on the grid, in beats. Type: Double
     * @property cost Distance moved plus a penalty for finer positions; 0 is a perfect beat. Type: Double
     */
    data class Snap(val beats: Double, val cost: Double)

    private companion object {
        /** Steps in a beat, with how unlikely a note is to need them. */
        val DIVISIONS = listOf(1.0 to 0.0, 2.0 to 0.03, 4.0 to 0.1)
    }
}
