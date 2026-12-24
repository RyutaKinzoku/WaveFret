package com.example.wavefret.practice.jam

import com.example.wavefret.common.audio.BiquadFilter
import kotlin.math.tanh

/**
 * Makes a bass line audible on a speaker too small to play bass: driving
 * the sound adds overtones the speaker can play, and the ear hears the note
 * they belong to. The highest ones are taken off again so it stays round.
 *
 * @param sampleRate Samples per second. Type: Int
 */
class SpeakerBass(sampleRate: Int) {

    private val lowCut = BiquadFilter.highPass(LOW_CUT_HZ, sampleRate)
    private val highCut = BiquadFilter.lowPass(HIGH_CUT_HZ, sampleRate)

    /**
     * @param samples The next piece of a bass line. Type: FloatArray
     * @return It as a small speaker should play it. Type: FloatArray
     */
    fun voice(samples: FloatArray): FloatArray =
        highCut.process(lowCut.process(FloatArray(samples.size) { tanh(samples[it] * DRIVE) * LEVEL }))

    private companion object {
        const val DRIVE = 5f
        const val LEVEL = 0.95f
        const val LOW_CUT_HZ = 160.0
        const val HIGH_CUT_HZ = 1_100.0
    }
}
