package com.example.wavefret.common.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Makes drum sounds from scratch, so the app ships no recordings: tuned
 * drums are falling or steady tones, cymbals are bright noise, and each
 * dies away at its own speed. Every sound is made once and reused, and the
 * noise is seeded, so a drum always sounds the same.
 *
 * @property sampleRate Samples per second. Type: Int
 */
class DrumSynthesizer(private val sampleRate: Int) {

    private val hits = DrumSound.entries.associateWith { sound -> finished(synthesize(sound)) }

    /**
     * @param sound Drum to play. Type: DrumSound
     * @return One full-strength hit as PCM samples in -1..1; shared, so don't change it. Type: FloatArray
     */
    fun hit(sound: DrumSound): FloatArray = hits.getValue(sound)

    /**
     * @param sound Drum to make. Type: DrumSound
     * @return Its raw sound, at any level. Type: FloatArray
     */
    private fun synthesize(sound: DrumSound): FloatArray = when (sound) {
        DrumSound.KICK -> mix(sweep(fromHz = 150.0, toHz = 48.0, sweepSeconds = 0.028, fadeSeconds = 0.13, seconds = 0.4), noise(900.0, 0.004, 0.03, level = 0.7))
        DrumSound.SNARE -> mix(sweep(230.0, 180.0, 0.02, 0.06, 0.25), noise(1_300.0, 0.075, 0.35, level = 0.8))
        DrumSound.RIM -> mix(sweep(1_750.0, 1_650.0, 0.005, 0.014, 0.08), sweep(820.0, 800.0, 0.005, 0.01, 0.08))
        DrumSound.CLAP -> clap()
        DrumSound.CLOSED_HAT -> noise(7_000.0, 0.018, 0.09, level = 1.0)
        DrumSound.OPEN_HAT -> noise(6_500.0, 0.11, 0.5, level = 1.0)
        DrumSound.SHAKER -> noise(5_000.0, 0.03, 0.14, level = 1.0, attackSeconds = 0.018)
        DrumSound.CRASH -> noise(3_200.0, 0.38, 1.7, level = 1.0)
    }

    /** @return Three quick bursts and a tail, like several hands. Type: FloatArray */
    private fun clap(): FloatArray {
        val clap = FloatArray(samplesIn(0.3))
        listOf(0.0, 0.011, 0.023).forEachIndexed { burst, startSeconds ->
            val hand = noise(1_100.0, if (burst == 2) 0.06 else 0.005, 0.25, level = 1.0, seed = burst)
            val start = samplesIn(startSeconds)
            for (index in hand.indices) if (start + index < clap.size) clap[start + index] += hand[index]
        }
        return clap
    }

    /**
     * @param fromHz Pitch at the hit. Type: Double
     * @param toHz Pitch it settles on. Type: Double
     * @param sweepSeconds How fast it falls. Type: Double
     * @param fadeSeconds How fast it dies away. Type: Double
     * @param seconds Length. Type: Double
     * @return A tone that starts high and settles, like a struck skin. Type: FloatArray
     */
    private fun sweep(fromHz: Double, toHz: Double, sweepSeconds: Double, fadeSeconds: Double, seconds: Double): FloatArray {
        var phase = 0.0
        return FloatArray(samplesIn(seconds)) { index ->
            val time = index.toDouble() / sampleRate
            phase += 2 * PI * (toHz + (fromHz - toHz) * exp(-time / sweepSeconds)) / sampleRate
            (sin(phase) * exp(-time / fadeSeconds)).toFloat()
        }
    }

    /**
     * @param aboveHz Only noise above this is kept. Type: Double
     * @param fadeSeconds How fast it dies away. Type: Double
     * @param seconds Length. Type: Double
     * @param level Loudness. Type: Double
     * @param attackSeconds How long it takes to swell in. Type: Double
     * @param seed Seed of the noise. Type: Int
     * @return A burst of bright noise. Type: FloatArray
     */
    private fun noise(
        aboveHz: Double, fadeSeconds: Double, seconds: Double, level: Double, attackSeconds: Double = 0.0005, seed: Int = 0
    ): FloatArray {
        val random = Random(seed)
        val white = FloatArray(samplesIn(seconds)) { random.nextDouble(-1.0, 1.0).toFloat() }
        val bright = BiquadFilter.highPass(aboveHz, sampleRate).process(white)
        return FloatArray(bright.size) { index ->
            val time = index.toDouble() / sampleRate
            (bright[index] * level * minOf(1.0, time / attackSeconds) * exp(-time / fadeSeconds)).toFloat()
        }
    }

    /**
     * @param first A sound. Type: FloatArray
     * @param second Another. Type: FloatArray
     * @return Both together. Type: FloatArray
     */
    private fun mix(first: FloatArray, second: FloatArray): FloatArray =
        FloatArray(maxOf(first.size, second.size)) { index -> (first.getOrElse(index) { 0f }) + (second.getOrElse(index) { 0f }) }

    /**
     * @param samples A raw sound, changed in place. Type: FloatArray
     * @return It at full strength, faded at the end so it never clicks. Type: FloatArray
     */
    private fun finished(samples: FloatArray): FloatArray {
        val gain = PEAK_LEVEL / samples.maxOf { abs(it) }
        val fadeStart = samples.size - samplesIn(END_FADE_SECONDS)
        for (index in samples.indices) {
            val fade = if (index < fadeStart) 1f else (samples.size - 1 - index).toFloat() / (samples.size - fadeStart)
            samples[index] *= gain * fade
        }
        return samples
    }

    /**
     * @param seconds A length of time. Type: Double
     * @return It in samples. Type: Int
     */
    private fun samplesIn(seconds: Double): Int = (seconds * sampleRate).toInt()

    private companion object {
        const val PEAK_LEVEL = 0.95f
        const val END_FADE_SECONDS = 0.01
    }
}
