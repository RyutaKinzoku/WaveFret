package com.example.wavefret.common.audio

import kotlin.math.sqrt

/**
 * Takes a note that is still ringing out of the sound, so the one played
 * over it can be heard: a steady note cancels against itself one period
 * earlier, together with its overtones, while other notes don't.
 *
 * Its result has half the samples per second, plenty for a bass, so that
 * listening to it as well costs a phone little.
 */
class RingingNoteRemover {

    /**
     * @param samples Audio window. Type: FloatArray
     * @param sampleRate Samples per second. Type: Int
     * @param ringingHz Pitch of the note to take out, in Hz. Type: Double
     * @return What remains, at half the sample rate and one period shorter, or null if hardly anything does. Type: FloatArray?
     */
    fun without(samples: FloatArray, sampleRate: Int, ringingHz: Double): FloatArray? = without(samples, sampleRate, listOf(ringingHz))

    /**
     * @param samples Audio window. Type: FloatArray
     * @param sampleRate Samples per second. Type: Int
     * @param ringingHz Pitches of the notes to take out, in Hz. Type: List<Double>
     * @param leastRemaining Share of the sound that must be left. Type: Double
     * @return What remains, at half the sample rate and one period of each shorter, or null if hardly anything does. Type: FloatArray?
     */
    fun without(samples: FloatArray, sampleRate: Int, ringingHz: List<Double>, leastRemaining: Double = LEAST_REMAINING): FloatArray? {
        val halved = FloatArray(samples.size / 2) { (samples[2 * it] + samples[2 * it + 1]) / 2 }
        val remaining = ringingHz.fold(halved) { sound, hz -> withoutOne(sound, sampleRate / 2.0 / hz) ?: return null }
        return remaining.takeIf { levelOf(it) >= levelOf(halved) * leastRemaining }
    }

    /**
     * @param sound Sound. Type: FloatArray
     * @param period Samples one swing of the note lasts. Type: Double
     * @return The sound without that note, or null if it is shorter than one period. Type: FloatArray?
     */
    private fun withoutOne(sound: FloatArray, period: Double): FloatArray? {
        val wholePeriod = period.toInt()
        val fraction = (period - wholePeriod).toFloat()
        val remainingCount = sound.size - wholePeriod - 1
        if (remainingCount <= 0) return null
        return FloatArray(remainingCount) { index ->
            val onePeriodEarlier = sound[index + 1] * (1 - fraction) + sound[index] * fraction
            sound[index + 1 + wholePeriod] - onePeriodEarlier
        }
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
