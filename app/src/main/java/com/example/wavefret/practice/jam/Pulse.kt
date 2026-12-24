package com.example.wavefret.practice.jam

import kotlin.math.floor

/**
 * Turns places in a riff into time. Drums use a finer grid than riffs: a
 * step is half a beat, a slot a quarter of one. In a swung groove the
 * second half of each beat comes late.
 *
 * @property tempoBpm Beats per minute. Type: Int
 * @property swing Where in the beat its second half starts: 0.5 is straight, about 0.66 a shuffle. Type: Double
 */
data class Pulse(val tempoBpm: Int, val swing: Double) {

    /** Length of a beat, in seconds. Type: Double */
    val beatSeconds: Double get() = SECONDS_PER_MINUTE / tempoBpm

    /** Length of a riff, in seconds. Type: Double */
    val riffSeconds: Double get() = beatSeconds * Riff.STEPS / Riff.STEPS_PER_BEAT

    /**
     * @param step Half beats from the riff's start. Type: Int
     * @return When it falls, in seconds from the riff's start. Type: Double
     */
    fun secondsAtStep(step: Int): Double = secondsAtSlot(step * SLOTS_PER_STEP)

    /**
     * @param slot Quarter beats from the riff's start. Type: Int
     * @return When it falls, in seconds from the riff's start. Type: Double
     */
    fun secondsAtSlot(slot: Int): Double {
        val slotInBeat = Math.floorMod(slot, SLOTS_PER_BEAT)
        val halfSlots = SLOTS_PER_BEAT / 2
        val placeInBeat = if (slotInBeat <= halfSlots) swing * slotInBeat / halfSlots else swing + (1 - swing) * (slotInBeat - halfSlots) / halfSlots
        return (Math.floorDiv(slot, SLOTS_PER_BEAT) + placeInBeat) * beatSeconds
    }

    /**
     * @param seconds Time from the riff's start. Type: Double
     * @return Where that is, in steps, moving evenly between one step and the next. Type: Double
     */
    fun stepAt(seconds: Double): Double {
        val beats = seconds / beatSeconds
        val beat = floor(beats)
        val placeInBeat = beats - beat
        val placeInSteps = if (placeInBeat < swing) placeInBeat / swing else 1 + (placeInBeat - swing) / (1 - swing)
        return beat * Riff.STEPS_PER_BEAT + placeInSteps
    }

    companion object {
        /** Drum slots in a riff step. Type: Int */
        const val SLOTS_PER_STEP = 2

        /** Drum slots in a beat. Type: Int */
        const val SLOTS_PER_BEAT = SLOTS_PER_STEP * Riff.STEPS_PER_BEAT

        /** Drum slots in a riff. Type: Int */
        const val SLOTS = SLOTS_PER_STEP * Riff.STEPS

        private const val SECONDS_PER_MINUTE = 60.0
    }
}
