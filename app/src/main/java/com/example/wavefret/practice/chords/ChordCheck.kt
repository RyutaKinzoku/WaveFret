package com.example.wavefret.practice.chords

import com.example.wavefret.common.audio.ChordDetector
import kotlin.math.sqrt

/**
 * Judges a player's chord until it is right. Then the check is over: a
 * chord that fades loses its notes one by one, and that is not a mistake.
 *
 * @property chordHz Pitches of the chord, lowest first. Type: List<Double>
 * @property chordDetector Hears which notes are there. Type: ChordDetector
 */
class ChordCheck(private val chordHz: List<Double>, private val chordDetector: ChordDetector = ChordDetector()) {

    /**
     * @property heard Whether each note is there, or null where that can't be told. Type: List<Boolean?>
     */
    data class Result(val heard: List<Boolean?>) {
        /** Whether no note is missing. Type: Boolean */
        val isRight: Boolean get() = heard.none { it == false }
    }

    private var isOver = false
    private var lastHeard: List<Boolean?>? = null
    private var loudest = 0.0
    private var unknownInARow = 0

    /**
     * @param samples The latest moment of sound. Type: FloatArray
     * @param sampleRate Samples per second. Type: Int
     * @return What to tell the player, once two moments in a row agree, or null for nothing new. Type: Result?
     */
    fun onSound(samples: FloatArray, sampleRate: Int): Result? {
        if (isOver) return null
        val heard = chordDetector.heardTones(samples, sampleRate, chordHz)
        val isSteady = heard == lastHeard
        lastHeard = heard
        if (isSomethingElse(samples, heard)) return Result(heard)
        if (!isSteady || heard.none { it == true }) return null
        return Result(heard).also { isOver = it.isRight }
    }

    /**
     * Strings that should be quiet can drown the whole chord. A chord that
     * is only fading is left alone.
     *
     * @param samples The latest moment of sound. Type: FloatArray
     * @param heard Which of the chord's notes are in it. Type: List<Boolean?>
     * @return True once, when strings have rung for a while without any note of the chord. Type: Boolean
     */
    private fun isSomethingElse(samples: FloatArray, heard: List<Boolean?>): Boolean {
        val loudness = sqrt(samples.sumOf { it.toDouble() * it } / samples.size)
        loudest = maxOf(loudness, loudest * LOUDEST_FADE)
        unknownInARow = if (heard.none { it == true } && loudness > loudest * STILL_LOUD) unknownInARow + 1 else 0
        return unknownInARow == MOMENTS_TO_BE_SURE
    }

    private companion object {

        /** Moments come about twenty times a second. */
        const val MOMENTS_TO_BE_SURE = 8
        const val LOUDEST_FADE = 0.99
        const val STILL_LOUD = 0.4
    }
}
