package com.example.wavefret.common.audio

import kotlin.math.sqrt

/**
 * Lets sound through only while a plucked string rings. A pluck gets loud
 * within a moment and then only fades. A car, a voice or an engine swells
 * more slowly, so it never opens the gate, however loud it gets.
 *
 * The gate closes once the sound is back near what it was just before the
 * pluck, or when it slowly gets louder: then it is no longer the string.
 *
 * It expects windows that half overlap, as [SlidingWindowAudioSource] gives,
 * so one pluck grows over two or three of them.
 *
 * @property minimumRms Level below which a window is always silent. Type: Double
 */
class PluckGate(private val minimumRms: Double = DEFAULT_MINIMUM_RMS) : SignalGate {

    private val earlierLevels = ArrayDeque<Double>()
    private var isOpen = false
    private var levelBeforePluck = 0.0
    private var quietestSincePluck = 0.0
    private var windowsHeard = 0

    /**
     * @param samples Audio window in -1..1. Type: FloatArray
     * @return True while a plucked string is heard. Type: Boolean
     */
    override fun hasSignal(samples: FloatArray): Boolean {
        val level = rootMeanSquare(samples)
        val before = earlierLevels.minOrNull() ?: 0.0
        val isSettled = ++windowsHeard > WINDOWS_TO_SETTLE
        if (isSettled && level >= maxOf(minimumRms, before * PLUCK_RISE)) {
            // Over a string that still rings, the room is as quiet as it was before that one
            if (!isOpen) levelBeforePluck = before
            isOpen = true
            quietestSincePluck = level
        } else if (isOpen) {
            // A softer pluck over a string that rings
            quietestSincePluck = if (level >= before * SOFT_PLUCK_RISE) level else minOf(quietestSincePluck, level)
            isOpen = level >= maxOf(minimumRms, levelBeforePluck * STILL_RINGING) && level <= quietestSincePluck * SLOW_SWELL
        }
        earlierLevels.addLast(level)
        if (earlierLevels.size > WINDOWS_COMPARED) earlierLevels.removeFirst()
        return isOpen
    }

    /**
     * @param samples Audio window. Type: FloatArray
     * @return Its root-mean-square level, 0 when empty. Type: Double
     */
    private fun rootMeanSquare(samples: FloatArray): Double =
        if (samples.isEmpty()) 0.0 else sqrt(samples.sumOf { it * it.toDouble() } / samples.size)

    private companion object {
        const val DEFAULT_MINIMUM_RMS = 0.002

        /** One pluck grows over this many windows. */
        const val WINDOWS_COMPARED = 3

        /** A microphone just opened starts from nothing, which makes any street look like a pluck. */
        const val WINDOWS_TO_SETTLE = 4
        const val PLUCK_RISE = 2.0
        const val SOFT_PLUCK_RISE = 1.4
        const val STILL_RINGING = 1.2

        /** Strings that ring together swell and fade a little by themselves. */
        const val SLOW_SWELL = 2.0
    }
}
