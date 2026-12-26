package com.example.wavefret.common.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** What a phone beside an open window hears of a street: engines and tyres, without a bass. */
object StreetSounds {

    const val SAMPLE_RATE = 44_100

    /**
     * Vehicles passing one after another. Each swells and fades over a few seconds, its engine
     * a steady or gliding hum with overtones, in the range of a bass, over the noise of its tyres.
     *
     * @param seconds Length. Type: Int
     * @param loudness Peak of the engines; a plucked bass is about 0.1. Type: Double
     * @param seed Which street. Type: Int
     * @return The sound. Type: FloatArray
     */
    fun traffic(seconds: Int, loudness: Double, seed: Int = 1): FloatArray {
        val random = Random(seed)
        val sound = FloatArray(seconds * SAMPLE_RATE) { (random.nextDouble(-1.0, 1.0) * 0.0005).toFloat() }
        var passesAt = random.nextDouble(0.5, 2.0)
        while (passesAt < seconds + 1) {
            addVehicle(sound, passesAt, loudness * random.nextDouble(0.5, 1.0), random)
            passesAt += random.nextDouble(1.5, 4.0)
        }
        return sound
    }

    private fun addVehicle(sound: FloatArray, passesAt: Double, loudness: Double, random: Random) {
        val engineHz = random.nextDouble(35.0, 130.0)
        val glide = random.nextDouble(-0.25, 0.25)
        val noisiness = random.nextDouble(0.05, 1.0)
        val width = random.nextDouble(0.5, 1.5)
        val overtones = List(8) { it + 1 to random.nextDouble(0.2, 1.0) / (it + 1) }
        val phases = DoubleArray(overtones.size) { random.nextDouble(0.0, 2 * PI) }
        var rumble = 0.0
        var tyres = 0.0
        for (index in sound.indices) {
            val seconds = index / SAMPLE_RATE.toDouble() - passesAt
            val nearness = exp(-(seconds / width).pow(2))
            if (nearness < 0.001) continue
            val hz = engineHz * (1 - glide * (seconds / width).coerceIn(-1.5, 1.5) / 1.5) * (1 + 0.01 * sin(2 * PI * 3 * seconds))
            val noise = random.nextDouble(-1.0, 1.0)
            rumble += 0.006 * (noise - rumble)
            tyres += 0.1 * (noise - tyres)
            var engine = 0.0
            overtones.forEachIndexed { at, (multiple, level) ->
                phases[at] += 2 * PI * hz * multiple / SAMPLE_RATE
                engine += level * sin(phases[at])
            }
            sound[index] += (loudness * nearness * (engine * 0.5 + noisiness * (rumble * 8 + tyres))).toFloat()
        }
    }
}
