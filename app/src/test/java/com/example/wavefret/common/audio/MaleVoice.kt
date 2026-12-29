package com.example.wavefret.common.audio

import java.util.Random
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** A man talking or singing near the phone: a voice's overtones shaped by a mouth, in the range of a bass. */
object MaleVoice {

    const val SAMPLE_RATE = 44_100

    /**
     * @param seconds Length. Type: Int
     * @param loudness Of the syllables; a plucked bass is about 0.1. Type: Double
     * @param seed Which words. Type: Long
     * @param tuneHz Notes to sing, or null to talk. Type: List<Double>?
     * @return The sound. Type: FloatArray
     */
    fun sound(seconds: Int, loudness: Double, seed: Long, tuneHz: List<Double>? = null): FloatArray {
        val random = Random(seed)
        val sound = FloatArray(seconds * SAMPLE_RATE) { (random.nextGaussian() * 0.0005).toFloat() }
        var at = 0.5
        var syllable = 0
        while (at < seconds - 1.5) {
            val length = if (tuneHz != null) 0.35 + random.nextDouble() * 0.5 else 0.08 + random.nextDouble() * 0.22
            // Nobody sings as low as a bass's first notes, so those go an octave up
            val hz = tuneHz?.let { tune -> tune[syllable++ % tune.size].let { if (it < 85) it * 2 else it } * 2.0.pow(random.nextGaussian() * 25 / 1200) }
                ?: (95 + random.nextDouble() * 60)
            addSyllable(sound, at, length, hz, loudness * (0.5 + random.nextDouble() / 2), isSung = tuneHz != null, random)
            at += length + if (tuneHz != null) 0.05 + random.nextDouble() * 0.1 else if (random.nextInt(6) == 0) 0.5 else 0.02 + random.nextDouble() * 0.12
        }
        return sound
    }

    private fun addSyllable(sound: FloatArray, at: Double, length: Double, hz: Double, loudness: Double, isSung: Boolean, random: Random) {
        val glide = if (isSung) 0.0 else (random.nextDouble() - 0.6) * 0.3
        val onset = if (isSung) 0.04 + random.nextDouble() * 0.06 else 0.01 + random.nextDouble() * 0.04
        val mouth = listOf(300 + random.nextDouble() * 450, 900 + random.nextDouble() * 1300, 2500.0)
        val levels = (1..30).map { overtone ->
            mouth.sumOf { 1 / (1 + ((overtone * hz - it) / 90).pow(2)) } / overtone + 0.25 / overtone.toDouble().pow(1.5)
        }
        val whole = sqrt(levels.sumOf { it * it } / 2)
        val start = (at * SAMPLE_RATE).toInt()
        var phase = 0.0
        for (index in 0 until min((length * SAMPLE_RATE).toInt(), sound.size - start)) {
            val seconds = index / SAMPLE_RATE.toDouble()
            val vibrato = if (isSung && seconds > 0.2) 2.0.pow(40 * sin(2 * PI * 5.5 * seconds) / 1200) else 1.0
            phase += 2 * PI * hz * (1 + glide * seconds / length) * vibrato * (1 + random.nextGaussian() * 0.002) / SAMPLE_RATE
            val swell = min(1.0, seconds / onset) * min(1.0, (length - seconds) / 0.05)
            sound[start + index] += (loudness * swell * levels.indices.sumOf { levels[it] * sin((it + 1) * phase) } / whole).toFloat()
        }
    }
}
