package com.example.wavefret.tuner

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * The tuner's two signals, told apart by ear: a rising pair of notes for a
 * string, a longer climb when all of them are done. Both are far above the
 * bass, so the tuner never mistakes them for a string.
 *
 * @property frequenciesHz Its notes, in order. Type: List<Double>
 */
enum class TuneChime(private val frequenciesHz: List<Double>) {
    STRING_TUNED(listOf(880.0, 1_318.51)),
    ALL_TUNED(listOf(880.0, 1_108.73, 1_318.51, 1_760.0));

    /** @return The notes back to back, each a decaying sine, as 16-bit PCM. Type: ShortArray */
    fun samples(): ShortArray {
        val samplesPerNote = (SAMPLE_RATE_HZ * NOTE_SECONDS).toInt()
        return ShortArray(samplesPerNote * frequenciesHz.size) { index ->
            val seconds = (index % samplesPerNote).toDouble() / SAMPLE_RATE_HZ
            val fadeOut = min(1.0, (NOTE_SECONDS - seconds) / FADE_SECONDS)
            val wave = sin(2 * PI * frequenciesHz[index / samplesPerNote] * seconds)
            (PEAK_LEVEL * exp(-DECAY_PER_SECOND * seconds) * fadeOut * wave * Short.MAX_VALUE).toInt().toShort()
        }
    }

    companion object {
        /** Samples per second. Type: Int */
        const val SAMPLE_RATE_HZ = 44_100

        private const val NOTE_SECONDS = 0.26
        private const val FADE_SECONDS = 0.02
        private const val DECAY_PER_SECOND = 6.0
        private const val PEAK_LEVEL = 0.85
    }
}
