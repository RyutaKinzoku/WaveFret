package com.example.wavefret.common.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Fourth-order Butterworth filter that remembers where it was, so a sound
 * can be filtered a piece at a time as it streams without clicks at the
 * joins. ([LowPassFilter] starts from silence on every call, which suits
 * separate analysis windows but not a stream.)
 *
 * @param sections The two second-order halves, in order. Type: List<Section>
 */
class BiquadFilter private constructor(private val sections: List<Section>) {

    /**
     * One second-order section with its memory of the last two samples.
     *
     * @property feedforward0 Weight of the current input. Type: Double
     * @property feedforward1 Weight of the previous input. Type: Double
     * @property feedforward2 Weight of the input before that. Type: Double
     * @property feedback1 Weight of the previous output. Type: Double
     * @property feedback2 Weight of the output before that. Type: Double
     */
    private class Section(
        private val feedforward0: Double,
        private val feedforward1: Double,
        private val feedforward2: Double,
        private val feedback1: Double,
        private val feedback2: Double
    ) {
        private var memory1 = 0.0
        private var memory2 = 0.0

        /**
         * @param input Next input sample. Type: Double
         * @return Next output sample. Type: Double
         */
        fun next(input: Double): Double {
            val output = feedforward0 * input + memory1
            memory1 = feedforward1 * input - feedback1 * output + memory2
            memory2 = feedforward2 * input - feedback2 * output
            return output
        }
    }

    /**
     * @param samples Next piece of the sound. Type: FloatArray
     * @return That piece filtered, continuing from the previous one. Type: FloatArray
     */
    fun process(samples: FloatArray): FloatArray = FloatArray(samples.size) { index ->
        sections.fold(samples[index].toDouble()) { value, section -> section.next(value) }.toFloat()
    }

    companion object {
        /** Quality factors that make two sections a fourth-order Butterworth. */
        private val SECTION_QUALITY = listOf(0.541196, 1.306563)

        /**
         * @param cutoffHz Frequency above which the sound is taken out, in Hz. Type: Double
         * @param sampleRate Samples per second. Type: Int
         * @return A new low-pass filter. Type: BiquadFilter
         */
        fun lowPass(cutoffHz: Double, sampleRate: Int): BiquadFilter = build(cutoffHz, sampleRate, isHighPass = false)

        /**
         * @param cutoffHz Frequency below which the sound is taken out, in Hz. Type: Double
         * @param sampleRate Samples per second. Type: Int
         * @return A new high-pass filter. Type: BiquadFilter
         */
        fun highPass(cutoffHz: Double, sampleRate: Int): BiquadFilter = build(cutoffHz, sampleRate, isHighPass = true)

        /**
         * Computes both sections from the RBJ Audio EQ Cookbook formulas.
         *
         * @param cutoffHz Corner frequency, in Hz. Type: Double
         * @param sampleRate Samples per second. Type: Int
         * @param isHighPass True to keep what is above the corner, false to keep what is below. Type: Boolean
         * @return The filter. Type: BiquadFilter
         */
        private fun build(cutoffHz: Double, sampleRate: Int, isHighPass: Boolean): BiquadFilter {
            require(cutoffHz > 0.0 && cutoffHz < sampleRate / 2.0) { "The cutoff must be between 0 and half the sample rate" }
            val angle = 2.0 * PI * cutoffHz / sampleRate
            return BiquadFilter(SECTION_QUALITY.map { quality ->
                val alpha = sin(angle) / (2.0 * quality)
                val scale = 1.0 + alpha
                val edge = (if (isHighPass) 1.0 + cos(angle) else 1.0 - cos(angle)) / 2.0 / scale
                Section(edge, if (isHighPass) -2.0 * edge else 2.0 * edge, edge, -2.0 * cos(angle) / scale, (1.0 - alpha) / scale)
            })
        }
    }
}
