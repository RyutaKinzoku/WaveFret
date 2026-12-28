package com.example.wavefret.common.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The tones a moment of sound is made of: its strongest frequencies, up to
 * [HIGHEST_HZ]. The longer the sound, the closer two tones can be.
 */
object SoundSpectrum {

    /**
     * One tone.
     *
     * @property hz Its frequency. Type: Double
     * @property level How strong it is, compared to the strongest. Type: Double
     */
    data class Tone(val hz: Double, val level: Double)

    /** Frequencies above this are not looked at. Type: Double */
    const val HIGHEST_HZ = 2000.0

    /**
     * @param samples Sound, half a second or more. Type: FloatArray
     * @param sampleRate Samples per second. Type: Int
     * @param weakest Tones weaker than this share of the strongest are left out. Type: Double
     * @return Its tones, lowest first; none for silence. Type: List<Tone>
     */
    fun tonesOf(samples: FloatArray, sampleRate: Int, weakest: Double): List<Tone> {
        val step = (sampleRate / (HIGHEST_HZ * SAMPLES_PER_SWING)).toInt().coerceAtLeast(1)
        val low = LowPassFilter(HIGHEST_HZ).filter(samples, sampleRate)
        val count = low.size / step
        var size = 1
        while (size < count * FINER) size *= 2
        val real = DoubleArray(size)
        val imaginary = DoubleArray(size)
        // Blackman: a strong tone must not hide a weak one beside it
        for (at in 0 until count) {
            val angle = 2 * PI * at / (count - 1)
            real[at] = low[at * step] * (0.42 - 0.5 * cos(angle) + 0.08 * cos(2 * angle))
        }
        transform(real, imaginary)
        val levels = DoubleArray(size / 2) { sqrt(real[it] * real[it] + imaginary[it] * imaginary[it]) }
        val hzPerBin = sampleRate.toDouble() / step / size
        val last = minOf(levels.size - 2, (HIGHEST_HZ / hzPerBin).toInt())
        val first = (LOWEST_HZ / hzPerBin).toInt()
        val strongest = (first..last).maxOf { levels[it] }
        if (strongest <= 0.0) return emptyList()
        return (first..last).filter { levels[it] > strongest * weakest && levels[it] > levels[it - 1] && levels[it] >= levels[it + 1] }.map { bin ->
            val before = levels[bin - 1]
            val after = levels[bin + 1]
            val offset = (before - after) / (2 * (before - 2 * levels[bin] + after))
            Tone((bin + offset) * hzPerBin, levels[bin] / strongest)
        }
    }

    /**
     * Fast Fourier transform, in place.
     *
     * @param real Real parts, as many as a power of two. Type: DoubleArray
     * @param imaginary Imaginary parts. Type: DoubleArray
     * @return Unit
     */
    private fun transform(real: DoubleArray, imaginary: DoubleArray) {
        val size = real.size
        var reversed = 0
        for (at in 1 until size) {
            var bit = size shr 1
            while (reversed and bit != 0) {
                reversed = reversed xor bit
                bit = bit shr 1
            }
            reversed = reversed xor bit
            if (at < reversed) {
                real[at] = real[reversed].also { real[reversed] = real[at] }
                imaginary[at] = imaginary[reversed].also { imaginary[reversed] = imaginary[at] }
            }
        }
        var length = 2
        while (length <= size) {
            val half = length / 2
            val turns = DoubleArray(half) { cos(-2 * PI * it / length) } to DoubleArray(half) { sin(-2 * PI * it / length) }
            for (start in 0 until size step length) for (at in 0 until half) {
                val low = start + at
                val high = low + half
                val realPart = real[high] * turns.first[at] - imaginary[high] * turns.second[at]
                val imaginaryPart = real[high] * turns.second[at] + imaginary[high] * turns.first[at]
                real[high] = real[low] - realPart
                imaginary[high] = imaginary[low] - imaginaryPart
                real[low] += realPart
                imaginary[low] += imaginaryPart
            }
            length *= 2
        }
    }

    private const val LOWEST_HZ = 35.0
    private const val SAMPLES_PER_SWING = 2.5
    private const val FINER = 3
}
