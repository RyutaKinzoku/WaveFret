package com.example.wavefret.common.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Synthesizes a finger-plucked electric bass with its tone knob turned
 * down. The string is built from its overtones, because what makes a real
 * bass sound alive is that each one fades at its own speed: the bright ones
 * within moments, the deep ones over seconds.
 *
 * Which overtones are loud follows from where the finger plucks and where
 * the pickup listens, as on a real instrument. A soft fingertip noise, a
 * little amplifier warmth and a string damped by the hand instead of cut
 * off do the rest. No two strokes of a player are the same, so each stroke
 * differs slightly; the same stroke always sounds the same.
 *
 * @property seed Seed of the differences between strokes. Type: Long
 */
class PluckedStringSynthesizer(private val seed: Long = DEFAULT_SEED) {

    /**
     * How one stroke of the finger lands.
     *
     * @property position Where it plucks, as a share of the string from the bridge. Type: Double
     * @property toneCutoffHz Where the brightness starts to roll off, in Hz. Type: Double
     * @property level Loudness between 0 and 1. Type: Double
     * @property extraFade How much faster it fades than an open string, per second. Type: Double
     */
    private class Stroke(val position: Double, val toneCutoffHz: Double, val level: Double, val extraFade: Double)

    /**
     * The string changing pitch while it rings, as when a finger slides.
     *
     * @property atSample When it gets there. Type: Int
     * @property glideSamples How long it takes to. Type: Int
     * @property toRatio Its pitch from then on, as a multiple of the plucked one. Type: Double
     */
    data class Bend(val atSample: Int, val glideSamples: Int, val toRatio: Double)

    /**
     * @param frequenciesHz Pitches of the strings plucked at once, in Hz. Type: List<Double>
     * @param sampleCount Length in samples; the strings are damped at the end of it. Type: Int
     * @param sampleRate Samples per second. Type: Int
     * @param strokeIndex Which stroke of a line this is. Type: Int
     * @param bends How each string changes pitch while it rings; empty for none. Type: List<List<Bend>>
     * @param touch How they are played. Type: NoteTouch
     * @return The strings mixed, as PCM float samples between -1 and 1. Type: FloatArray
     */
    fun pluckTogether(
        frequenciesHz: List<Double>, sampleCount: Int, sampleRate: Int, strokeIndex: Int = 0, bends: List<List<Bend>> = emptyList(),
        touch: NoteTouch = NoteTouch()
    ): FloatArray {
        val strings = frequenciesHz.mapIndexed { string, hz -> pluck(hz, sampleCount, sampleRate, strokeIndex, bends.getOrNull(string).orEmpty(), touch) }
        if (strings.size == 1) return strings.single()
        return FloatArray(sampleCount) { index -> strings.sumOf { it[index].toDouble() }.toFloat() / strings.size }
    }

    /**
     * @param frequencyHz Pitch of the note, in Hz. Type: Double
     * @param sampleCount Length of the note in samples; the string is damped at the end of it. Type: Int
     * @param sampleRate Samples per second. Type: Int
     * @param strokeIndex Which stroke of a line this is, so repeated notes don't sound copied. Type: Int
     * @param bends How it changes pitch while it rings, in order; empty for none. Type: List<Bend>
     * @param touch How it is played. Type: NoteTouch
     * @return The note as PCM float samples between -1 and 1. Type: FloatArray
     */
    fun pluck(frequencyHz: Double, sampleCount: Int, sampleRate: Int, strokeIndex: Int = 0, bends: List<Bend> = emptyList(), touch: NoteTouch = NoteTouch()): FloatArray {
        val random = Random(seed + strokeIndex)
        val stroke = Stroke(
            position = PLUCK_POSITION + random.nextDouble(-POSITION_SPREAD, POSITION_SPREAD),
            toneCutoffHz = TONE_CUTOFF_HZ * touch.brightness * (1 + random.nextDouble(-TONE_SPREAD, TONE_SPREAD)),
            level = ((1 - random.nextDouble(0.0, LEVEL_SPREAD)) * touch.loudness).coerceAtMost(LOUDEST),
            extraFade = touch.extraFade
        )
        val string = DoubleArray(sampleCount)
        val highestRatio = maxOf(1.0, bends.maxOfOrNull { it.toRatio } ?: 1.0)
        var overtone = 1
        while (overtoneFrequency(frequencyHz, overtone) < minOf(HIGHEST_OVERTONE_HZ, sampleRate / 2.0 / highestRatio)) {
            addOvertone(string, frequencyHz, overtone, stroke, sampleRate, bends)
            overtone++
        }
        shapeAttack(string, sampleRate)
        val peak = peakOf(string)
        addFingertip(string, peak * FINGERTIP_LEVEL, random, sampleRate)
        val output = FloatArray(sampleCount) { index ->
            (tanh(string[index] / peak * WARMTH) / tanh(WARMTH) * OUTPUT_GAIN * stroke.level).toFloat()
        }
        damp(output, minOf((sampleRate * DAMPING_SECONDS).toInt(), sampleCount / 3))
        return output
    }

    /**
     * A string is a little stiff, which stretches its overtones slightly.
     *
     * @param frequencyHz Pitch of the note, in Hz. Type: Double
     * @param overtone Which overtone, 1 being the note itself. Type: Int
     * @return Its frequency, in Hz. Type: Double
     */
    private fun overtoneFrequency(frequencyHz: Double, overtone: Int): Double =
        frequencyHz * overtone * sqrt((1 + STIFFNESS * overtone * overtone) / (1 + STIFFNESS))

    /**
     * Adds one overtone, fading at its own speed. The wave is a point going
     * round a circle that shrinks, which needs no sine per sample.
     *
     * @param string Sound to add to, in place. Type: DoubleArray
     * @param frequencyHz Pitch of the note, in Hz. Type: Double
     * @param overtone Which overtone, 1 being the note itself. Type: Int
     * @param stroke How the finger lands. Type: Stroke
     * @param sampleRate Samples per second. Type: Int
     * @param bends How the string changes pitch. Type: List<Bend>
     * @return Unit
     */
    private fun addOvertone(string: DoubleArray, frequencyHz: Double, overtone: Int, stroke: Stroke, sampleRate: Int, bends: List<Bend>) {
        val overtoneHz = overtoneFrequency(frequencyHz, overtone)
        val brightness = overtoneHz / stroke.toneCutoffHz
        val level = sin(overtone * PI * stroke.position) * sin(overtone * PI * PICKUP_POSITION) / overtone / (1 + brightness * brightness)
        val kilohertz = overtoneHz / HZ_PER_KILOHERTZ
        val fadePerSecond = FADE_BASE + FADE_PER_KILOHERTZ * kilohertz + FADE_PER_SQUARE_KILOHERTZ * kilohertz * kilohertz + stroke.extraFade
        val shrink = exp(-fadePerSecond / sampleRate)
        var turnCos = cos(2 * PI * overtoneHz / sampleRate) * shrink
        var turnSin = sin(2 * PI * overtoneHz / sampleRate) * shrink
        var across = level
        var up = 0.0
        val audibleSamples = (ln(abs(level).coerceAtLeast(INAUDIBLE) / INAUDIBLE) / fadePerSecond * sampleRate).toInt()
        for (index in 0 until minOf(string.size, audibleSamples)) {
            if (bends.isNotEmpty() && index % BEND_STEP_SAMPLES == 0) {
                val turn = 2 * PI * overtoneHz * ratioAt(index, bends) / sampleRate
                turnCos = cos(turn) * shrink
                turnSin = sin(turn) * shrink
            }
            string[index] += up
            val nextAcross = across * turnCos - up * turnSin
            up = across * turnSin + up * turnCos
            across = nextAcross
        }
    }

    /**
     * @param index A moment, in samples. Type: Int
     * @param bends How the string changes pitch, in order. Type: List<Bend>
     * @return Its pitch then, as a multiple of the plucked one. Type: Double
     */
    private fun ratioAt(index: Int, bends: List<Bend>): Double = bends.fold(1.0) { ratio, bend ->
        val share = if (index >= bend.atSample) 1.0 else ((index - bend.atSample + bend.glideSamples).toDouble() / bend.glideSamples.coerceAtLeast(1)).coerceAtLeast(0.0)
        ratio + (bend.toRatio - ratio) * share
    }

    /**
     * Lets the note swell in over the moment the string slips off the
     * finger, then settle from its first bloom into the ringing note.
     *
     * @param string Sound to shape in place. Type: DoubleArray
     * @param sampleRate Samples per second. Type: Int
     * @return Unit
     */
    private fun shapeAttack(string: DoubleArray, sampleRate: Int) {
        val attackSamples = sampleRate * ATTACK_SECONDS
        val settle = exp(-1 / (BLOOM_SECONDS * sampleRate))
        var bloom = BLOOM_SHARE
        for (index in string.indices) {
            val swell = if (index < attackSamples) (1 - cos(PI * index / attackSamples)) / 2 else 1.0
            string[index] *= swell * (1 - BLOOM_SHARE + bloom)
            bloom *= settle
        }
    }

    /**
     * Adds the soft brush of skin on the string.
     *
     * @param string Sound to add to, in place. Type: DoubleArray
     * @param level Its loudness. Type: Double
     * @param random Source of the noise. Type: Random
     * @param sampleRate Samples per second. Type: Int
     * @return Unit
     */
    private fun addFingertip(string: DoubleArray, level: Double, random: Random, sampleRate: Int) {
        val softness = 1 - exp(-2 * PI * FINGERTIP_CUTOFF_HZ / sampleRate)
        val fade = exp(-1 / (FINGERTIP_SECONDS * sampleRate))
        var loudness = level
        var brush = 0.0
        for (index in 0 until minOf(string.size, (sampleRate * FINGERTIP_SECONDS * FINGERTIP_FADES).toInt())) {
            brush += softness * (random.nextDouble(-1.0, 1.0) - brush)
            string[index] += brush * loudness
            loudness *= fade
        }
    }

    /**
     * @param samples Sound. Type: DoubleArray
     * @return Its largest swing, or 1 for silence. Type: Double
     */
    private fun peakOf(samples: DoubleArray): Double = samples.maxOfOrNull { abs(it) }?.takeIf { it > 0.0 } ?: 1.0

    /**
     * Stops the string with the hand: quickly, but not like a switch.
     *
     * @param samples Note to damp in place. Type: FloatArray
     * @param dampingSamples Samples over which it falls silent. Type: Int
     * @return Unit
     */
    private fun damp(samples: FloatArray, dampingSamples: Int) {
        for (index in 0 until dampingSamples) {
            samples[samples.size - 1 - index] *= ((1 - cos(PI * index / dampingSamples)) / 2).toFloat()
        }
    }

    private companion object {
        /** The pitch of a slide is followed this often. */
        const val BEND_STEP_SAMPLES = 32
        const val DEFAULT_SEED = 7L
        const val HZ_PER_KILOHERTZ = 1_000.0
        const val HIGHEST_OVERTONE_HZ = 4_000.0

        /** Too quiet to hear (about 75 dB below the note), so not worth computing. */
        const val INAUDIBLE = 0.0001

        /** Finger towards the neck, where the string gives its roundest tone; pickup nearer the bridge. */
        const val PLUCK_POSITION = 0.24
        const val PICKUP_POSITION = 0.17
        const val STIFFNESS = 0.00008
        const val TONE_CUTOFF_HZ = 1_100.0

        /** Rates at which overtones fade: a low E rings for seconds, its sparkle for a moment. */
        const val FADE_BASE = 0.6
        const val FADE_PER_KILOHERTZ = 3.0
        const val FADE_PER_SQUARE_KILOHERTZ = 1.5

        const val ATTACK_SECONDS = 0.004
        const val BLOOM_SHARE = 0.35
        const val BLOOM_SECONDS = 0.15
        const val FINGERTIP_LEVEL = 0.12
        const val FINGERTIP_CUTOFF_HZ = 600.0
        const val FINGERTIP_SECONDS = 0.008
        const val FINGERTIP_FADES = 6
        const val WARMTH = 1.2
        const val OUTPUT_GAIN = 0.8
        const val DAMPING_SECONDS = 0.045

        const val POSITION_SPREAD = 0.012
        const val TONE_SPREAD = 0.12
        const val LEVEL_SPREAD = 0.12

        /** Any louder and the output would clip. */
        const val LOUDEST = 1.24
    }
}
