package com.example.wavefret.common.audio

import com.example.wavefret.common.music.NoteMapper
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Synthesizes a strummed steel-string acoustic guitar: six strings crossed
 * one after another by a pick near the sound hole, each built from
 * overtones that fade faster the higher they are, over the warmth of a
 * wooden body.
 *
 * @property sampleRate Samples per second. Type: Int
 */
class AcousticGuitarSynthesizer(private val sampleRate: Int) {

    /**
     * @param midiNumbers Strings to strum, lowest first. Type: List<Int>
     * @param seconds How long they ring before a hand stops them. Type: Double
     * @return The strum as PCM float samples between -1 and 1. Type: FloatArray
     */
    fun strum(midiNumbers: List<Int>, seconds: Double): FloatArray {
        val mix = DoubleArray((seconds * sampleRate).toInt())
        midiNumbers.forEachIndexed { string, midiNumber ->
            addString(mix, (string * STRUM_GAP_SECONDS * sampleRate).toInt(), NoteMapper.frequencyOf(midiNumber))
        }
        val peak = mix.maxOfOrNull { abs(it) }?.takeIf { it > 0.0 } ?: 1.0
        val dampSamples = minOf((DAMP_SECONDS * sampleRate).toInt(), mix.size)
        return FloatArray(mix.size) { index ->
            val damping = minOf(1.0, (mix.size - 1 - index).toDouble() / dampSamples)
            (mix[index] / peak * damping).toFloat()
        }
    }

    /**
     * @param mix Sound to add to, in place. Type: DoubleArray
     * @param start Sample the pick reaches the string at. Type: Int
     * @param frequencyHz Pitch of the string, in Hz. Type: Double
     * @return Unit
     */
    private fun addString(mix: DoubleArray, start: Int, frequencyHz: Double) {
        var overtone = 1
        while (frequencyHz * overtone < HIGHEST_OVERTONE_HZ) {
            val hz = frequencyHz * overtone * (1 + STIFFNESS * overtone * overtone)
            val body = 1 + BODY_LEVEL * exp(-((hz - BODY_HZ) / BODY_WIDTH_HZ).let { it * it })
            val level = sin(overtone * PI * PICK_POSITION) / overtone * body
            val shrink = exp(-(FADE_BASE + FADE_PER_KILOHERTZ * hz / HZ_PER_KILOHERTZ) / sampleRate)
            val turnCos = cos(2 * PI * hz / sampleRate) * shrink
            val turnSin = sin(2 * PI * hz / sampleRate) * shrink
            // A point going round a shrinking circle: a fading wave without a sine per sample
            var across = level
            var up = 0.0
            for (index in start until mix.size) {
                mix[index] += up
                val nextAcross = across * turnCos - up * turnSin
                up = across * turnSin + up * turnCos
                across = nextAcross
            }
            overtone++
        }
    }

    companion object {
        private const val HZ_PER_KILOHERTZ = 1_000.0
        private const val HIGHEST_OVERTONE_HZ = 5_500.0
        private const val STRUM_GAP_SECONDS = 0.011
        private const val DAMP_SECONDS = 0.06
        private const val PICK_POSITION = 0.16
        private const val STIFFNESS = 0.00004
        private const val FADE_BASE = 1.1
        private const val FADE_PER_KILOHERTZ = 2.6
        private const val BODY_HZ = 200.0
        private const val BODY_WIDTH_HZ = 90.0
        private const val BODY_LEVEL = 0.6
        private const val HIGHEST_FRET = 4
        private const val PITCH_CLASSES = 12
        private val OPEN_STRINGS = listOf(40, 45, 50, 55, 59, 64)

        /**
         * Shapes a chord as a guitarist does low on the neck: every string on
         * its first note of the chord, from the lowest string with the root up.
         *
         * @param rootPitchClass Root, 0 being C. Type: Int
         * @param semitones The chord's notes above it. Type: List<Int>
         * @return The strings to strum, lowest first, as MIDI numbers. Type: List<Int>
         */
        fun shapeOf(rootPitchClass: Int, semitones: List<Int>): List<Int> {
            val pitchClasses = semitones.map { (rootPitchClass + it).mod(PITCH_CLASSES) }.toSet()
            fun fretOf(open: Int, wanted: Set<Int>): Int? = (0..HIGHEST_FRET).firstOrNull { (open + it).mod(PITCH_CLASSES) in wanted }
            val bassString = OPEN_STRINGS.indexOfFirst { fretOf(it, setOf(rootPitchClass)) != null }
            val bass = OPEN_STRINGS[bassString].let { it + requireNotNull(fretOf(it, setOf(rootPitchClass))) }
            return listOf(bass) + OPEN_STRINGS.drop(bassString + 1).mapNotNull { open -> fretOf(open, pitchClasses)?.let { open + it } }
        }
    }
}
