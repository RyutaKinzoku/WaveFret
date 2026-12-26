package com.example.wavefret.practice.accompany

import com.example.wavefret.common.audio.BiquadFilter
import com.example.wavefret.common.audio.PlayedNoteListener
import com.example.wavefret.practice.jam.BassListener
import kotlin.math.sqrt

/**
 * Names the notes a bass plays while the guitar comes out of the phone's
 * speaker. The guitar there has almost no lows, so what is heard counts as
 * a bass only when its lows are a fair share of the guitar's highs. That
 * holds however loud the phone is.
 *
 * @param sampleRate Samples per second of the microphone. Type: Int
 */
class FollowHearing(sampleRate: Int) {

    private val bassListener = BassListener(sampleRate)
    private val playedNoteListener = PlayedNoteListener(STEADY_READINGS)
    private val lowPass = BiquadFilter.lowPass(LOWS_BELOW_HZ, sampleRate)
    private val highPass = BiquadFilter.highPass(HIGHS_ABOVE_HZ, sampleRate)
    private val recentHighs = ArrayDeque<Double>()

    /**
     * @param samples The next [SAMPLES_PER_READING] samples from the microphone. Type: FloatArray
     * @param endSeconds When the last of them was heard. Type: Double
     * @return The note just recognised, as a MIDI number, or null if none is new. Type: Int?
     */
    fun hear(samples: FloatArray, endSeconds: Double): Int? {
        bassListener.hear(samples, endSeconds)
        recentHighs.addLast(levelOf(highPass.process(samples)))
        if (recentHighs.size > READINGS_IN_A_PITCH) recentHighs.removeFirst()
        val hasBass = levelOf(lowPass.process(samples)) >= recentHighs.max() * LEAST_SHARE_OF_HIGHS
        return playedNoteListener.onPitch(if (hasBass) bassListener.pitchHz() else null)
    }

    /**
     * @param samples Sound. Type: FloatArray
     * @return Its root-mean-square level. Type: Double
     */
    private fun levelOf(samples: FloatArray): Double = sqrt(samples.sumOf { it * it.toDouble() } / samples.size)

    companion object {
        /** Microphone samples taken in at a time. Type: Int */
        const val SAMPLES_PER_READING = BassListener.SAMPLES_PER_READING

        /** How long after its pluck a note is recognised. Type: Double */
        const val DELAY_SECONDS = 0.2
        private const val STEADY_READINGS = 5

        /** Readings the pitch is told from, so the loudest highs among them count. */
        private const val READINGS_IN_A_PITCH = 5
        private const val LOWS_BELOW_HZ = 300.0
        private const val HIGHS_ABOVE_HZ = 650.0

        /** The guitar alone leaves about 0.04 of its highs down there; a bass far softer than it still passes. */
        private const val LEAST_SHARE_OF_HIGHS = 0.1
    }
}
