package com.example.wavefret.practice.chords

import com.example.wavefret.common.audio.ChordDetector
import com.example.wavefret.common.audio.NotePluckDetector

/**
 * Judges a player's strums of one chord. Once a strum is right it stays
 * right: a chord that fades loses its notes one by one, and that is not a
 * mistake. The next strum is judged afresh.
 *
 * @property chordHz Pitches of the chord, lowest first. Type: List<Double>
 * @property chordDetector Hears which notes are there. Type: ChordDetector
 * @property notePluckDetector Tells a new strum from one still ringing. Type: NotePluckDetector
 */
class ChordCheck(
    private val chordHz: List<Double>,
    private val chordDetector: ChordDetector = ChordDetector(),
    private val notePluckDetector: NotePluckDetector = NotePluckDetector()
) {

    /**
     * @property heard Whether each note is there, or null where that can't be told. Type: List<Boolean?>
     */
    data class Result(val heard: List<Boolean?>) {
        /** Whether no note is missing. Type: Boolean */
        val isRight: Boolean get() = heard.none { it == false }
    }

    private var isSettled = false
    private var lastHeard: List<Boolean?>? = null

    /**
     * @param samples The latest moment of sound. Type: FloatArray
     * @param sampleRate Samples per second. Type: Int
     * @return What to tell the player, once two moments in a row agree, or null for nothing new. Type: Result?
     */
    fun onSound(samples: FloatArray, sampleRate: Int): Result? {
        val isNewStrum = notePluckDetector.startsPluck(samples, sampleRate, chordHz.first())
        if (isSettled && !isNewStrum) return null
        if (isNewStrum) lastHeard = null
        isSettled = false
        val heard = chordDetector.heardTones(samples, sampleRate, chordHz)
        val isSteady = heard == lastHeard
        lastHeard = heard
        if (!isSteady || heard.none { it == true }) return null
        return Result(heard).also {
            isSettled = it.isRight
            if (isSettled) notePluckDetector.onNoteCounted()
        }
    }
}
