package com.example.wavefret.practice.memorize

import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.LessonTimeline

/**
 * Notices that the next note isn't coming, so that it alone can be shown.
 * Nothing the microphone takes for a wrong note counts as being stuck: a
 * car or a ringing string would.
 *
 * @param phrase What is being played, at its real tempo. Type: Exercise
 * @param startMillis When listening began. Type: Long
 */
class StuckWatch(phrase: Exercise, startMillis: Long) {

    private val timeline = LessonTimeline(phrase)
    private val millisPerBeat = MILLIS_PER_MINUTE / phrase.tempoBpm
    private val lastNote = phrase.noteCount - 1
    private var noteIndex = 0
    private var helpAtMillis = startMillis + PATIENCE_MILLIS

    /** Whether any note has had to be shown. Type: Boolean */
    var hasHelped = false
        private set

    /**
     * @param noteIndex Note waited for; past the last one when all came. Type: Int
     * @param nowMillis Now. Type: Long
     * @return The note to show, or null while the player needs no help. Type: Int?
     */
    fun onProgress(noteIndex: Int, nowMillis: Long): Int? {
        if (noteIndex > lastNote) return null
        if (noteIndex != this.noteIndex) {
            val beatsToWait = timeline.noteStartBeat(noteIndex) - timeline.noteStartBeat(noteIndex - 1)
            helpAtMillis = nowMillis + (beatsToWait * millisPerBeat).toLong() + PATIENCE_MILLIS
            this.noteIndex = noteIndex
        }
        if (nowMillis < helpAtMillis) return null
        hasHelped = true
        return noteIndex
    }

    private companion object {
        const val MILLIS_PER_MINUTE = 60_000.0
        const val PATIENCE_MILLIS = 4_000L
    }
}
