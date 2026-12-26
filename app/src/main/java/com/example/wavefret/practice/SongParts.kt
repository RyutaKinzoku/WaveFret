package com.example.wavefret.practice

import kotlin.math.abs
import kotlin.math.floor

/** Cuts a long song into parts short enough to learn, each starting at a bar. */
object SongParts {

    /** Longest piece worth learning in one go. Type: Int */
    const val LONGEST_PART_NOTES = 40
    private const val USUAL_PART_NOTES = 32
    private const val SHORTEST_PART_NOTES = 16
    private const val ROUNDING_BEATS = 1e-3

    /**
     * @param song Any lesson. Type: Exercise
     * @return First and last note of each part, in order; one part for a short lesson. Type: List<IntRange>
     */
    fun of(song: Exercise): List<IntRange> {
        val barOfNote = barOfEachNote(song)
        val parts = mutableListOf<IntRange>()
        var first = 0
        while (song.noteCount - first > LONGEST_PART_NOTES) {
            val usual = first + USUAL_PART_NOTES
            val next = (first + SHORTEST_PART_NOTES..first + LONGEST_PART_NOTES)
                .filter { barOfNote != null && barOfNote[it] != barOfNote[it - 1] }
                .minByOrNull { abs(it - usual) } ?: usual
            parts += first until next
            first = next
        }
        return parts.apply { add(first until song.noteCount) }
    }

    /**
     * @param song Any lesson. Type: Exercise
     * @return Which bar each note starts in, or null if the lesson doesn't say. Type: List<Int>?
     */
    private fun barOfEachNote(song: Exercise): List<Int>? {
        val rhythm = song.rhythm ?: return null
        val beatsPerBar = rhythm.beatsPerBar ?: return null
        val timeline = LessonTimeline(song)
        return List(song.noteCount) { floor((timeline.noteStartBeat(it) - rhythm.pickupBeats + ROUNDING_BEATS) / beatsPerBar).toInt() }
    }
}
