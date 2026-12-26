package com.example.wavefret.common.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sqrt

/**
 * Recognises a new pluck of one particular note: that note, rather than the
 * sound as a whole, suddenly gets louder. Other strings may ring on
 * meanwhile. A ringing note only fades, even when a louder one over it
 * stops, and pressing a ringing string adds no loudness, so neither counts.
 *
 * It expects windows that half overlap, as [SlidingWindowAudioSource] is
 * set up to give, so one pluck grows over two or three of them.
 */
class NotePluckDetector {

    /** Windows since the note began to be waited for, oldest first; only as many as are compared. */
    private val earlierWindows = ArrayDeque<FloatArray>()
    private var isRising = false
    private var windowsSinceNoteCounted = Int.MAX_VALUE

    /**
     * A note was just counted: the rest of its pluck is not a new one.
     *
     * @return Unit
     */
    fun onNoteCounted() {
        earlierWindows.clear()
        isRising = false
        windowsSinceNoteCounted = 0
    }

    /**
     * @param samples Latest audio window. Type: FloatArray
     * @param sampleRate Samples per second. Type: Int
     * @param noteHz Pitch of the note waited for, in Hz. Type: Double
     * @param isStringRinging True if the note before it was on the same string, so just pressing that
     *   string gives the new note: then the whole sound must get louder too. Type: Boolean
     * @return True if this window starts a new pluck of that note. Type: Boolean
     */
    fun startsPluck(samples: FloatArray, sampleRate: Int, noteHz: Double, isStringRinging: Boolean = false): Boolean {
        if (windowsSinceNoteCounted < Int.MAX_VALUE) windowsSinceNoteCounted++
        // The window the counted pluck was still filling is too quiet to compare with
        if (windowsSinceNoteCounted == WINDOWS_STILL_FILLING + 1) earlierWindows.removeFirstOrNull()
        val wasRising = isRising
        isRising = isLouder(samples, sampleRate, noteHz, isStringRinging)
        earlierWindows.addLast(samples)
        if (earlierWindows.size > WINDOWS_COMPARED) earlierWindows.removeFirst()
        return isRising && !wasRising
    }

    /**
     * @param samples Latest audio window. Type: FloatArray
     * @param sampleRate Samples per second. Type: Int
     * @param noteHz Pitch of the note waited for, in Hz. Type: Double
     * @param isStringRinging True if the note before it was on the same string. Type: Boolean
     * @return True if the note is clearly louder than in the quietest window just before. Type: Boolean
     */
    private fun isLouder(samples: FloatArray, sampleRate: Int, noteHz: Double, isStringRinging: Boolean): Boolean {
        val loudness = rootMeanSquare(samples)
        if (loudness < MINIMUM_RMS) return false
        // Nothing to compare with: a first sound is a pluck, but what follows a counted note is still that note.
        if (earlierWindows.isEmpty()) return windowsSinceNoteCounted > WINDOWS_COMPARED
        val wholeRise = loudness / earlierWindows.minOf(::rootMeanSquare)
        if (isStringRinging && wholeRise < RISE_OVER_A_PRESSED_STRING) return false
        val overtonesNeeded = if (wholeRise < WHOLE_RISE) OVERTONES_IF_NO_LOUDER else OVERTONES_THAT_RISE
        val rise = if (windowsSinceNoteCounted <= WINDOWS_STILL_FILLING) RISE_WHILE_FILLING else RISE
        val turns = List(OVERTONES) { 2 * PI * noteHz * (it + 1) / sampleRate }
        val levels = turns.map { levelAt(samples, it) }
        val leastGain = maxOf(FAINTEST_OVERTONE, levels.max() * SHARE_OF_STRONGEST)
        return turns.indices.count { overtone ->
            levels[overtone] > earlierWindows.minOf { levelAt(it, turns[overtone]) } * rise + leastGain
        } >= overtonesNeeded
    }

    /**
     * Goertzel's algorithm: the strength of a single frequency.
     *
     * @param samples Audio window. Type: FloatArray
     * @param turn How far the frequency turns per sample, in radians. Type: Double
     * @return Its level; 1 for a full-scale sine. Type: Double
     */
    private fun levelAt(samples: FloatArray, turn: Double): Double {
        val coefficient = 2 * cos(turn)
        // A window that fades in and out keeps neighbouring notes apart; its cosine is turned step by step too.
        val fadeTurn = 2 * PI / samples.size
        val fadeCoefficient = 2 * cos(fadeTurn)
        var fade = 1.0
        var previousFade = cos(fadeTurn)
        var last = 0.0
        var beforeLast = 0.0
        for (sample in samples) {
            val next = sample * (1 - fade) / 2 + coefficient * last - beforeLast
            beforeLast = last
            last = next
            val nextFade = fadeCoefficient * fade - previousFade
            previousFade = fade
            fade = nextFade
        }
        val power = last * last + beforeLast * beforeLast - coefficient * last * beforeLast
        return sqrt(power) * 4.0 / samples.size
    }

    /**
     * @param samples Audio window. Type: FloatArray
     * @return Its root-mean-square level, 0 when empty. Type: Double
     */
    private fun rootMeanSquare(samples: FloatArray): Double =
        if (samples.isEmpty()) 0.0 else sqrt(samples.sumOf { it * it.toDouble() } / samples.size)

    private companion object {
        /** Quieter windows are room noise. */
        const val MINIMUM_RMS = 0.003
        const val FAINTEST_OVERTONE = 0.0005

        /** Two ringing strings make faint overtones swell and fade; a pluck adds more than this. */
        const val SHARE_OF_STRONGEST = 0.05

        /** A pluck raises them all; a clash with another ringing string, or an overtone they share, only a few. */
        const val OVERTONES = 6
        const val OVERTONES_THAT_RISE = 3

        /** One pluck grows over this many windows. */
        const val WINDOWS_COMPARED = 3
        const val RISE = 1.5

        /** A soft pluck may not make the whole sound louder; then more overtones must show it was one. */
        const val OVERTONES_IF_NO_LOUDER = 4
        const val WHOLE_RISE = 1.05

        /** Pressing a ringing string barely makes the sound louder. */
        const val RISE_OVER_A_PRESSED_STRING = 1.15

        /** Right after a counted note its own pluck may still be filling the window, which at most doubles it. */
        const val WINDOWS_STILL_FILLING = 2
        const val RISE_WHILE_FILLING = 3.0
    }
}
