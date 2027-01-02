package com.example.wavefret.practice

import kotlin.math.abs
import kotlin.math.floor

/**
 * Adds an empty bar between the bars of a song, for one that was forgotten.
 * Every note stays in its own bar, with its signs; one held over the bar
 * line is split there, and its second half is plucked.
 *
 * @param lesson Song to lengthen. Type: Exercise
 */
class BarInserter(private val lesson: Exercise) {

    /**
     * @property lesson The longer song. Type: Exercise
     * @property emptyBar The rest that fills the new bar. Type: LessonTimeline.RestEvent
     */
    data class Inserted(val lesson: Exercise, val emptyBar: LessonTimeline.RestEvent)

    private val barBeats: Double? = lesson.rhythm?.barBeats.takeIf { lesson.noteOnsetsMillis == null }

    /** Whether the song has written bars; a recording keeps its own time. Type: Boolean */
    val canInsert: Boolean get() = barBeats != null

    /**
     * @param slot A note or rest, by [LessonTimeline.Event.slot]. Type: Int
     * @return When its bar begins, in beats; negative in a pickup, whose bar began before the song. Type: Double
     */
    fun startOfBarAt(slot: Int): Double {
        val beats = requireNotNull(barBeats) { "Only written bars have a start" }
        val pickupBeats = lesson.rhythm?.pickupBeats ?: 0.0
        return floor((LessonTimeline(lesson).events[slot].startBeat - pickupBeats + ROUNDING_BEATS) / beats) * beats + pickupBeats
    }

    /**
     * @param slot A note or rest in the bar, by [LessonTimeline.Event.slot]. Type: Int
     * @return Whether a bar can go before it: nothing goes before a pickup. Type: Boolean
     */
    fun canInsertBefore(slot: Int): Boolean = canInsert && startOfBarAt(slot) > -ROUNDING_BEATS

    /**
     * @param slot A note or rest in the bar, by [LessonTimeline.Event.slot]. Type: Int
     * @param isAfter Whether the new bar goes after that one instead of before. Type: Boolean
     * @return The song with the empty bar; an unfinished last bar is filled with a rest first. Type: Inserted
     */
    fun insert(slot: Int, isAfter: Boolean): Inserted {
        val newBeats = requireNotNull(barBeats)
        val line = (startOfBarAt(slot) + if (isAfter) newBeats else 0.0).coerceAtLeast(0.0)
        val filled = BarCopier.filledToTheBarLine(lesson)
        val total = LessonTimeline(filled).totalBeats
        val copier = BarCopier(filled, keepsSource = false)
        if (line > ROUNDING_BEATS) copier.copy(0.0, line) { notation, _ -> notation }
        val notesBefore = copier.noteCount
        copier.addRest(newBeats)
        if (total - line > ROUNDING_BEATS) {
            copier.copy(line, total) { notation, isCut -> if (isCut) notation.withoutBarSigns.copy(chordName = null, lyric = null) else notation }
        }
        val longer = copier.song()
        // It would come back, from another note, once the bar is full
        val plucked = longer.copy(notes = longer.notes.mapIndexed { index, note -> if (index == notesBefore) note.copy(arrival = null) else note })
        return Inserted(plucked, LessonTimeline(plucked).rests.first { abs(it.startBeat - line) < ROUNDING_BEATS })
    }

    private companion object {
        const val ROUNDING_BEATS = 1e-3
    }
}
