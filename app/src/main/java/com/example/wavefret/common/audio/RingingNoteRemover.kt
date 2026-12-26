package com.example.wavefret.common.audio

import kotlin.math.sqrt

/**
 * Takes a note that is still ringing out of the sound, so the one played
 * over it can be heard: a steady note cancels against itself one period
 * earlier, together with its overtones, while other notes don't.
 */
class RingingNoteRemover {

    /**
     * @param samples Audio window. Type: FloatArray
     * @param sampleRate Samples per second. Type: Int
     * @param ringingHz Pitch of the note to take out, in Hz. Type: Double
     * @return What remains, one period shorter, or null if hardly anything does. Type: FloatArray?
     */
    fun without(samples: FloatArray, sampleRate: Int, ringingHz: Double): FloatArray? {
        val period = sampleRate / ringingHz
        val wholePeriod = period.toInt()
        val fraction = (period - wholePeriod).toFloat()
        val remainingCount = samples.size - wholePeriod - 1
        if (remainingCount <= 0) return null
        val remaining = FloatArray(remainingCount) { index ->
            val onePeriodEarlier = samples[index + 1] * (1 - fraction) + samples[index] * fraction
            samples[index + 1 + wholePeriod] - onePeriodEarlier
        }
        return remaining.takeIf { levelOf(it) >= levelOf(samples) * LEAST_REMAINING }
    }

    /**
     * @param samples Sound. Type: FloatArray
     * @return Its root-mean-square level. Type: Double
     */
    private fun levelOf(samples: FloatArray): Double = sqrt(samples.sumOf { it * it.toDouble() } / samples.size)

    private companion object {
        /** Less than this share of the sound is what a fading note leaves of itself, not another note. */
        const val LEAST_REMAINING = 0.25
    }
}
