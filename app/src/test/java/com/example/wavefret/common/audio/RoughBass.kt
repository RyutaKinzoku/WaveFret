package com.example.wavefret.common.audio

import com.example.wavefret.common.music.NoteMapper
import java.util.Random
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A bass that is nothing like WaveFret's own: no two strings sound alike,
 * they are a little out of tune, plucked one after another and not equally
 * loud, and heard by a phone that hardly hears low notes.
 */
object RoughBass {

    const val SAMPLE_RATE = 44_100

    /**
     * @param midis Strings that sound. Type: List<Int>
     * @param seconds Length. Type: Double
     * @param seed Which bass, hand and room. Type: Long
     * @return What the phone hears. Type: FloatArray
     */
    fun play(midis: List<Int>, seconds: Double, seed: Long): FloatArray {
        val random = Random(seed)
        val sound = DoubleArray((seconds * SAMPLE_RATE).toInt()) { random.nextGaussian() * 0.0006 }
        val stiffness = random.nextDouble() * 0.0002
        var start = 0
        for (midi in midis) {
            val hz = NoteMapper.frequencyOf(midi) * 2.0.pow((random.nextDouble() * 24 - 12) / 1200)
            val loudness = 0.1 * (0.5 + random.nextDouble() / 2)
            val position = 0.12 + random.nextDouble() * 0.25
            val brightHz = 400 + random.nextDouble() * 900
            var overtone = 1
            while (hz * overtone < 4000) {
                val toneHz = hz * overtone * sqrt(1 + stiffness * overtone * overtone)
                val body = 0.4 + random.nextDouble() * 1.2
                val heard = (toneHz / 90).pow(2).coerceAtMost(1.0)
                val level = loudness * sin(PI * overtone * position) / overtone / (1 + (toneHz / brightHz).pow(2)) * body * heard
                val fade = 0.6 + random.nextDouble() + toneHz / 700
                val phase = random.nextDouble() * 2 * PI
                for (at in start until sound.size) {
                    val time = (at - start) / SAMPLE_RATE.toDouble()
                    sound[at] += level * exp(-fade * time) * sin(2 * PI * toneHz * time + phase)
                }
                overtone++
            }
            start += (random.nextDouble() * 0.03 * SAMPLE_RATE).toInt()
        }
        return FloatArray(sound.size) { sound[it].toFloat() }
    }
}
