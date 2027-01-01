package com.example.wavefret.tuner

import com.example.wavefret.common.music.BassString
import com.example.wavefret.common.music.centsBetween
import kotlin.math.abs

/**
 * Measures how far a reading is from the string being tuned, and only that
 * string. A bass rings strongly at twice its pitch and pitch detectors
 * sometimes report that, so each reading is also tried at half of it.
 *
 * Three times the pitch, or half of it, may be an overtone too, but also
 * another note: a B over an E, or the thick string tuned down to D while
 * the D string is asked for. Such a reading says nothing, rather than
 * calling another note in tune.
 */
class TargetedTuningEvaluator {

    /**
     * @param targetString String being tuned. Type: BassString
     * @param detectedFrequencyHz Pitch reading. Type: Double
     * @return Cents from the string's correct pitch; positive is sharp. Null if it can't be told. Type: Double?
     */
    fun centsFrom(targetString: BassString, detectedFrequencyHz: Double): Double? {
        fun centsAt(factor: Double) = centsBetween(targetString.frequencyHz, detectedFrequencyHz * factor)
        if (DOUBTFUL_FACTORS.any { abs(centsAt(it)) < DOUBTFUL_CENTS }) return null
        return SAME_NOTE_FACTORS.map(::centsAt).minBy { abs(it) }
    }

    private companion object {
        val SAME_NOTE_FACTORS = listOf(1.0, 1.0 / 2.0)
        val DOUBTFUL_FACTORS = listOf(1.0 / 3.0, 2.0)
        const val DOUBTFUL_CENTS = 50.0
    }
}
