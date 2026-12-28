package com.example.wavefret.practice

import kotlin.math.floor

/**
 * Repeats a bar at the end of a song: songs are mostly the same few bars,
 * and writing them again by hand takes long. The copy lasts exactly one
 * bar, so the bars after it stay in place.
 *
 * @param lesson Song to lengthen. Type: Exercise
 */
class BarRepeater(private val lesson: Exercise) {

    /**
     * What a copy adds after the last note.
     *
     * @property lesson The longer song. Type: Exercise
     * @property firstNote First note of the copy, or null if the bar is silent. Type: Int?
     */
    data class Copy(val lesson: Exercise, val firstNote: Int?)

    /** Whether the song has written bars; a recording keeps its own time. Type: Boolean */
    val canRepeat: Boolean = lesson.rhythm?.barBeats != null && lesson.noteOnsetsMillis == null

    /** Whether there is a whole bar worth repeating yet. Type: Boolean */
    val hasWholeBar: Boolean get() = canRepeat && LessonTimeline(lesson).totalBeats + ROUNDING_BEATS > (lesson.rhythm?.barBeats ?: 0.0)

    /**
     * An unfinished last bar is filled with a rest first. What crosses a bar
     * line is cut there, and a note held into the bar is plucked in the copy.
     *
     * @param slot A note or rest in the bar, by [LessonTimeline.Event.slot]. Type: Int
     * @return The song with that bar again at its end. Type: Copy
     */
    fun repeat(slot: Int): Copy {
        val barBeats = requireNotNull(lesson.rhythm?.barBeats)
        val filled = filledToTheBarLine()
        val rhythm = requireNotNull(filled.rhythm)
        val events = LessonTimeline(filled).events
        val start = floor((events[slot].startBeat - rhythm.pickupBeats + ROUNDING_BEATS) / barBeats) * barBeats + rhythm.pickupBeats
        val end = start + barBeats

        val notes = filled.notes.toMutableList()
        val noteBeats = rhythm.noteBeats.toMutableList()
        val rests = rhythm.rests.toMutableList()
        // A pickup is the end of a bar whose beginning is silent
        if (start < -ROUNDING_BEATS) rests[rests.lastIndex] += -start
        for (event in events) {
            val from = maxOf(event.startBeat, start)
            val beats = if (from == event.startBeat && event.startBeat + event.beats < end + ROUNDING_BEATS) event.beats else minOf(event.startBeat + event.beats, end) - from
            if (beats < ROUNDING_BEATS) continue
            when (event) {
                is LessonTimeline.RestEvent -> rests[rests.lastIndex] += beats
                is LessonTimeline.NoteEvent -> {
                    notes += filled.notes[event.noteIndex].copy(arrival = filled.arrivalAt(event.noteIndex).takeIf { from == event.startBeat })
                    noteBeats += beats
                    rests += emptyList<Double>()
                }
            }
        }
        val longer = filled.copy(notes = notes, rhythm = rhythm.with(noteBeats, rests))
        return Copy(longer, firstNote = lesson.noteCount.takeIf { it < notes.size })
    }

    /** @return The song with a rest up to the end of its last bar, if it stops before. Type: Exercise */
    private fun filledToTheBarLine(): Exercise {
        val rhythm = requireNotNull(lesson.rhythm)
        val missing = rhythm.pickupFrom(LessonTimeline(lesson).totalBeats)
        return if (missing == 0.0) lesson else lesson.copy(rhythm = rhythm.withRests(lesson.noteCount, rhythm.rests.last() + missing))
    }

    private companion object {
        const val ROUNDING_BEATS = 1e-3
    }
}
