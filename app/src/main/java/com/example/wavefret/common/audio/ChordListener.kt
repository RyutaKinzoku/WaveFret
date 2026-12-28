package com.example.wavefret.common.audio

import kotlin.math.sqrt

/**
 * Follows a player strumming one chord after another, and tells the notes
 * of each strum once: after it has rung for about a second, and when two
 * looks at it agree. A strum that stays unclear is told as no notes.
 *
 * It expects windows that half overlap, as [SlidingWindowAudioSource] gives.
 *
 * @property sampleRate Samples per second. Type: Int
 * @property chordEar Tells the notes apart. Type: ChordEar
 */
class ChordListener(private val sampleRate: Int, private val chordEar: ChordEar = ChordEar()) {

    private val recent = FloatArray((sampleRate * ChordEar.LISTENING_SECONDS).toInt())
    private val levels = ArrayDeque<Double>()
    private var windowsSinceStrum = 0
    private var lastFound: List<Int> = emptyList()
    private var isTold = false
    private var looks = 0

    /**
     * @param window The latest moment of sound, or null while no string rings. Type: FloatArray?
     * @return Notes of a strum as MIDI numbers, lowest first, the moment they are sure; none if it stays unclear; otherwise null. Type: List<Int>?
     */
    fun onSound(window: FloatArray?): List<Int>? {
        if (window == null) {
            levels.clear()
            startOver()
            return null
        }
        val hop = window.size / 2
        recent.copyInto(recent, 0, hop)
        window.copyInto(recent, recent.size - hop, window.size - hop)
        val level = sqrt(window.sumOf { it.toDouble() * it } / window.size)
        if (levels.isNotEmpty() && level > levels.min() * STRUM_RISE) startOver()
        levels.addLast(level)
        if (levels.size > WINDOWS_COMPARED) levels.removeFirst()

        val steadyWindows = ++windowsSinceStrum - ATTACK_WINDOWS - recent.size / hop - 1
        if (isTold || steadyWindows < 0 || steadyWindows % WINDOWS_BETWEEN_LOOKS != 0) return null
        val found = chordEar.notesIn(recent, sampleRate)
        isTold = found.isNotEmpty() && found == lastFound
        lastFound = found
        looks++
        return when {
            isTold -> found
            looks == LOOKS_TO_ADMIT -> emptyList()
            else -> null
        }
    }

    /** Waits for the next strum to ring. */
    private fun startOver() {
        windowsSinceStrum = 0
        lastFound = emptyList()
        isTold = false
        looks = 0
    }

    private companion object {
        const val STRUM_RISE = 1.6
        const val WINDOWS_COMPARED = 3

        /** The fingers cross the strings and click on them; about a tenth of a second. */
        const val ATTACK_WINDOWS = 2
        const val WINDOWS_BETWEEN_LOOKS = 4
        const val LOOKS_TO_ADMIT = 4
    }
}
