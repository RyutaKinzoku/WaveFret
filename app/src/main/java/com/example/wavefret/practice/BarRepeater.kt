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
        val filled = BarCopier.filledToTheBarLine(lesson)
        val rhythm = requireNotNull(filled.rhythm)
        val start = floor((LessonTimeline(filled).events[slot].startBeat - rhythm.pickupBeats + ROUNDING_BEATS) / barBeats) * barBeats + rhythm.pickupBeats
        val copier = BarCopier(filled, keepsSource = true)
        // A pickup is the end of a bar whose beginning is silent
        if (start < -ROUNDING_BEATS) copier.addRest(-start)
        copier.copy(start, start + barBeats) { notation, _ -> notation.withoutBarSigns }
        return Copy(copier.song(), firstNote = lesson.noteCount.takeIf { it < copier.noteCount })
    }

    private companion object {
        const val ROUNDING_BEATS = 1e-3
    }
}
