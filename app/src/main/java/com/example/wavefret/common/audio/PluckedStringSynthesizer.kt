package com.example.wavefret.common.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Synthesizes a finger-plucked bass string (the Karplus–Strong method): one
 * period of the string's shape repeats, and each repetition is a little
 * quieter and duller than the last, which sounds like a string that is
 * plucked and then rings out.
 *
 * The pluck starts as the rounded bend of a string pulled by a finger, with
 * a touch of noise so it doesn't sound electronic, and a tone filter then
 * takes off the brightness above the range of a bass amp, so notes sound
 * smooth instead of strident while keeping the overtones a phone speaker can
 * play. The string's dulling filter is symmetric, so the period stays a
 * whole number of samples and the pitch is exact. The noise has a fixed
 * seed, so the same note always sounds the same.
 *
 * @property seed Seed of the pluck's noise. Type: Long
 */
class PluckedStringSynthesizer(private val seed: Long = DEFAULT_SEED) {

    /**
     * @param frequencyHz Pitch of the note, in Hz. Type: Double
     * @param sampleCount Length of the note in samples; its last few milliseconds fade to silence. Type: Int
     * @param sampleRate Samples per second. Type: Int
     * @return The note as PCM float samples between -1 and 1. Type: FloatArray
     */
    fun pluck(frequencyHz: Double, sampleCount: Int, sampleRate: Int): FloatArray {
        val period = (sampleRate / frequencyHz).roundToInt().coerceAtLeast(MINIMUM_PERIOD)
        val pluck = fingerPluck(period)

        val string = DoubleArray(sampleCount)
        for (index in 0 until sampleCount) {
            string[index] = if (index < period) {
                pluck[index]
            } else {
                val earlier = if (index - period - 1 >= 0) string[index - period - 1] else string[index - 1]
                DECAY_PER_PASS * (earlier / 4 + string[index - period] / 2 + string[index - period + 1] / 4)
            }
        }
        repeat(TONE_FILTER_POLES) { lowPass(string, TONE_CUTOFF_HZ, sampleRate) }

        val peak = string.maxOfOrNull { abs(it) }?.takeIf { it > 0.0 } ?: 1.0
        val output = FloatArray(sampleCount) { index -> (string[index] / peak * OUTPUT_GAIN).toFloat() }
        fadeOut(output, (sampleRate * RELEASE_SECONDS).toInt())
        return output
    }

    /**
     * The shape of a string pulled aside by a finger near one end: a
     * straight rise to the finger and a straight fall back, with a little
     * noise, centred on zero and scaled to a peak of 1.
     *
     * @param period Samples in one period of the note. Type: Int
     * @return One period of the pluck. Type: DoubleArray
     */
    private fun fingerPluck(period: Int): DoubleArray {
        val random = Random(seed)
        val fingerPosition = (period * PLUCK_POSITION).coerceAtLeast(1.0)
        val pluck = DoubleArray(period) { index ->
            val bend = if (index < fingerPosition) index / fingerPosition else (period - index) / (period - fingerPosition)
            bend + PLUCK_NOISE * random.nextDouble(-1.0, 1.0)
        }
        val mean = pluck.average()
        for (index in pluck.indices) pluck[index] -= mean
        val peak = pluck.maxOf { abs(it) }.takeIf { it > 0.0 } ?: 1.0
        for (index in pluck.indices) pluck[index] /= peak
        return pluck
    }

    /**
     * One-pole low-pass filter, like turning down the tone knob.
     *
     * @param samples Signal filtered in place. Type: DoubleArray
     * @param cutoffHz Frequency above which the signal is softened. Type: Double
     * @param sampleRate Samples per second. Type: Int
     * @return Unit
     */
    private fun lowPass(samples: DoubleArray, cutoffHz: Double, sampleRate: Int) {
        val smoothing = 1 - exp(-2 * PI * cutoffHz / sampleRate)
        var filtered = 0.0
        for (index in samples.indices) {
            filtered += smoothing * (samples[index] - filtered)
            samples[index] = filtered
        }
    }

    /**
     * @param samples Note to fade in place. Type: FloatArray
     * @param releaseSampleCount Samples over which the end fades to silence. Type: Int
     * @return Unit
     */
    private fun fadeOut(samples: FloatArray, releaseSampleCount: Int) {
        val fadeLength = minOf(releaseSampleCount, samples.size)
        if (fadeLength <= 1) {
            samples.fill(0f, samples.size - fadeLength)
            return
        }
        val fadeStart = samples.size - fadeLength
        for (index in fadeStart until samples.size) {
            samples[index] *= (samples.size - 1 - index).toFloat() / (fadeLength - 1)
        }
    }

    private companion object {
        const val DEFAULT_SEED = 7L
        const val MINIMUM_PERIOD = 2
        const val PLUCK_POSITION = 0.1
        const val PLUCK_NOISE = 0.3
        const val TONE_CUTOFF_HZ = 1_500.0
        const val TONE_FILTER_POLES = 2
        const val OUTPUT_GAIN = 0.8
        const val DECAY_PER_PASS = 0.998
        const val RELEASE_SECONDS = 0.012
    }
}
