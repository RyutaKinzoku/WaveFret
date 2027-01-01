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
        val likeliest = (SAME_NOTE_FACTORS + DOUBTFUL_FACTORS).minBy { abs(centsAt(it)) }
        return if (likeliest in DOUBTFUL_FACTORS) null else centsAt(likeliest)
    }

    /**
     * @param strings Every string of the instrument. Type: List<BassString>
     * @param targetIndex String being tuned. Type: Int
     * @param detectedFrequencyHz Pitch reading. Type: Double
     * @return The other string that this pitch or overtone may come from, or null. Type: Int?
     */
    fun otherStringHeard(strings: List<BassString>, targetIndex: Int, detectedFrequencyHz: Double): Int? {
        if (abs(centsFrom(strings[targetIndex], detectedFrequencyHz) ?: return null) < CLOSE_CENTS) return null
        return strings.indices.firstOrNull { index ->
            index != targetIndex && OVERTONES.any { abs(centsBetween(strings[index].frequencyHz, detectedFrequencyHz / it)) < CLOSE_CENTS }
        }
    }

    private companion object {
        val SAME_NOTE_FACTORS = listOf(1.0, 1.0 / 2.0)
        val DOUBTFUL_FACTORS = listOf(1.0 / 3.0, 2.0)
        val OVERTONES = 1..3
        const val CLOSE_CENTS = 50.0
    }
}
