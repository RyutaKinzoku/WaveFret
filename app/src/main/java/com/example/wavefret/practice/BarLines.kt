package com.example.wavefret.practice

import kotlin.math.floor

/**
 * Where the bars of a song begin, for what is written on whole bars.
 *
 * @param song Any lesson. Type: Exercise
 */
class BarLines(song: Exercise) {

    private val barBeats: Double? = song.rhythm?.barBeats.takeIf { song.noteOnsetsMillis == null }
    private val pickupBeats = song.rhythm?.pickupBeats ?: 0.0
    private val timeline by lazy { LessonTimeline(song) }
    private val lastNote = song.notes.lastIndex

    /** Whether the song has written bars; a recording keeps its own time. Type: Boolean */
    val areKnown: Boolean get() = barBeats != null

    /**
     * @param noteIndex A note. Type: Int
     * @return The bar it starts in, 0 being the first full one, or null when bars aren't known. Type: Int?
     */
    fun barOf(noteIndex: Int): Int? = barBeats?.let { floor((timeline.noteStartBeat(noteIndex) - pickupBeats + ROUNDING_BEATS) / it).toInt() }

    /**
     * @param bar A bar, by [barOf]. Type: Int
     * @return When it begins, in beats; a pickup begins with the song. Type: Double
     */
    fun startOf(bar: Int): Double = (pickupBeats + bar * requireNotNull(barBeats)).coerceAtLeast(0.0)

    /**
     * @param noteIndex A note. Type: Int
     * @return Every note that starts in its bar; only itself when bars aren't known. Type: IntRange
     */
    fun notesBeside(noteIndex: Int): IntRange {
        val bar = barOf(noteIndex) ?: return noteIndex..noteIndex
        val first = (noteIndex downTo 0).takeWhile { barOf(it) == bar }.last()
        return first..(noteIndex..lastNote).takeWhile { barOf(it) == bar }.last()
    }

    private companion object {
        const val ROUNDING_BEATS = 1e-3
    }
}
