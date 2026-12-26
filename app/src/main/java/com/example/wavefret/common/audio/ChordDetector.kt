package com.example.wavefret.common.audio

import com.example.wavefret.common.music.centsBetween
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.roundToInt

/**
 * Checks whether all the notes of a chord sound together. For each note the
 * others are taken out of the sound, and that note must still be there.
 *
 * A note one or two octaves above another (or an octave and a fifth) only
 * repeats what the lower string already sounds, so it can't be told apart
 * and isn't asked for.
 *
 * @property ringingNoteRemover Takes the other notes out. Type: RingingNoteRemover
 * @property targetedPitchDetector Looks for one note. Type: TargetedPitchDetector
 */
class ChordDetector(
    private val ringingNoteRemover: RingingNoteRemover = RingingNoteRemover(),
    private val targetedPitchDetector: TargetedPitchDetector = TargetedPitchDetector()
) {

    /**
     * @param samples Audio window. Type: FloatArray
     * @param sampleRate Samples per second. Type: Int
     * @param chordHz Pitches of the chord, lowest first. Type: List<Double>
     * @param ringingHz Pitches that may still ring from before. Type: List<Double>
     * @return True if every note that can be told apart is there. Type: Boolean
     */
    fun hears(samples: FloatArray, sampleRate: Int, chordHz: List<Double>, ringingHz: List<Double> = emptyList()): Boolean =
        chordHz.indices.all { hearsTone(samples, sampleRate, chordHz, it, ringingHz) != false }

    /**
     * @param samples Audio window. Type: FloatArray
     * @param sampleRate Samples per second. Type: Int
     * @param chordHz Pitches of the chord, lowest first. Type: List<Double>
     * @return Whether each one is there, or null for those that can't be told apart. Type: List<Boolean?>
     */
    fun heardTones(samples: FloatArray, sampleRate: Int, chordHz: List<Double>): List<Boolean?> =
        chordHz.indices.map { hearsTone(samples, sampleRate, chordHz, it, emptyList()) }

    /**
     * @param samples Audio window. Type: FloatArray
     * @param sampleRate Samples per second. Type: Int
     * @param chordHz Pitches of the chord. Type: List<Double>
     * @param toneIndex Which of them to look for. Type: Int
     * @param ringingHz Pitches that may still ring from before. Type: List<Double>
     * @return Whether it is there, or null if it can't be told apart. Type: Boolean?
     */
    private fun hearsTone(samples: FloatArray, sampleRate: Int, chordHz: List<Double>, toneIndex: Int, ringingHz: List<Double>): Boolean? {
        val toneHz = chordHz[toneIndex]
        val others = chordHz.filterIndexed { index, _ -> index != toneIndex }
        if (others.any { isOvertone(toneHz, it) }) return null
        val stillRinging = ringingHz.filterNot { ringing -> isOvertone(toneHz, ringing) || chordHz.any { isSamePitch(it, ringing) } }
        val remaining = ringingNoteRemover.without(samples, sampleRate, others + stillRinging, LEAST_REMAINING) ?: return false
        val heardHz = targetedPitchDetector.detectNear(remaining, sampleRate / 2, toneHz) ?: return false
        return abs(centsBetween(toneHz, heardHz)) <= FARTHEST_CENTS
    }

    companion object {

        /** A third a semitone off is the other kind of chord. */
        private const val FARTHEST_CENTS = 40.0
        private const val SAME_PITCH_CENTS = 50.0
        private const val OVERTONE_CENTS = 10.0
        private const val CENTS_PER_OCTAVE = 1200.0

        /** Each note of three leaves about this share of the sound once the others are gone. */
        private const val LEAST_REMAINING = 0.12

        /**
         * @param hz A pitch. Type: Double
         * @param lowerHz A lower one. Type: Double
         * @return True if the lower one already sounds the first as one of its strong overtones. Type: Boolean
         */
        fun isOvertone(hz: Double, lowerHz: Double): Boolean {
            val multiple = (hz / lowerHz).roundToInt()
            return multiple in 2..4 && abs(CENTS_PER_OCTAVE * log2(hz / lowerHz / multiple)) < OVERTONE_CENTS
        }

        /**
         * @param firstHz A pitch. Type: Double
         * @param secondHz Another. Type: Double
         * @return True if they are the same note. Type: Boolean
         */
        private fun isSamePitch(firstHz: Double, secondHz: Double): Boolean = abs(centsBetween(firstHz, secondHz)) < SAME_PITCH_CENTS
    }
}
