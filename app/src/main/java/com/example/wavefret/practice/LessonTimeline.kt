package com.example.wavefret.practice

import kotlin.math.abs
import kotlin.math.floor

/**
 * Lays a lesson out in time and on the staff: when each note and rest
 * starts, in beats, and the slot it takes on the scrolling tab. Every note
 * and every rest gets one slot, so short notes stay readable; a lesson
 * without a rhythm plays one note per beat.
 *
 * Positions on the staff are measured in note positions (note 2 is at
 * position 2, halfway to note 3 is 2.5); [slotAtNotePosition] turns them
 * into slots so rests sit between the notes around them.
 *
 * @param exercise Lesson to lay out. Type: Exercise
 */
class LessonTimeline(exercise: Exercise) {

    /**
     * Something that takes time in the lesson: a note or a rest.
     *
     * @property slot Its place on the staff, counting notes and rests. Type: Int
     * @property startBeat When it starts, in beats from the start of the lesson. Type: Double
     * @property beats How long it lasts, in beats. Type: Double
     */
    sealed interface Event {
        val slot: Int
        val startBeat: Double
        val beats: Double
    }

    /**
     * @property noteIndex Which note of the lesson it is. Type: Int
     */
    data class NoteEvent(val noteIndex: Int, override val slot: Int, override val startBeat: Double, override val beats: Double) : Event

    /**
     * @property spelling Standard rest values that write it. Type: List<NoteValue>
     * @property before Note it comes before, one past the last at the end. Type: Int
     * @property part Which one it is of the rests there, 0 being the first. Type: Int
     */
    data class RestEvent(
        override val slot: Int,
        override val startBeat: Double,
        override val beats: Double,
        val spelling: List<NoteValue>,
        val before: Int,
        val part: Int
    ) : Event

    /** Notes and rests in order. Type: List<Event> */
    val events: List<Event>

    /** The rests alone, in order. Type: List<RestEvent> */
    val rests: List<RestEvent>

    /** Length of the whole lesson, final rest included, in beats. Type: Double */
    val totalBeats: Double

    private val noteEvents: List<NoteEvent>

    init {
        val rhythm = exercise.rhythm ?: LessonRhythm.oneBeatPerNote(exercise.noteCount)
        val laidOut = mutableListOf<Event>()
        var beat = 0.0

        val rests = rhythm.rests

        /** Adds the rests before a note, or at the end. */
        fun addRests(before: Int) = rests[before].forEachIndexed { part, restBeats ->
            laidOut += RestEvent(laidOut.size, beat, restBeats, NoteValue.spelling(restBeats), before, part)
            beat += restBeats
        }
        for (noteIndex in 0 until exercise.noteCount) {
            addRests(noteIndex)
            laidOut += NoteEvent(noteIndex, laidOut.size, beat, rhythm.noteBeats[noteIndex])
            beat += rhythm.noteBeats[noteIndex]
        }
        addRests(exercise.noteCount)
        events = laidOut
        this.rests = laidOut.filterIsInstance<RestEvent>()
        noteEvents = laidOut.filterIsInstance<NoteEvent>()
        totalBeats = beat
    }

    /**
     * @param noteIndex A note of the lesson. Type: Int
     * @return When it starts, in beats. Type: Double
     */
    fun noteStartBeat(noteIndex: Int): Double = noteEvents[noteIndex].startBeat

    /**
     * @param noteIndex A note of the lesson. Type: Int
     * @return Its slot on the staff. Type: Double
     */
    fun slotOfNote(noteIndex: Int): Double = noteEvents[noteIndex].slot.toDouble()

    /**
     * @param slot A place on the staff. Type: Double
     * @return The note whose slot is nearest. Type: Int
     */
    fun noteNearest(slot: Double): Int = noteEvents.indices.minBy { abs(noteEvents[it].slot - slot) }

    /** The last note's index. Type: Int */
    val lastNoteIndex: Int get() = noteEvents.lastIndex

    /**
     * @param beat Time in beats from the start of the lesson; negative during the count-in. Type: Double
     * @return Where the staff is at that time, in note positions; before the first note, one position per beat. Type: Double
     */
    fun notePositionAtBeat(beat: Double): Double {
        val firstStart = noteEvents.first().startBeat
        if (beat <= firstStart) return beat - firstStart
        val noteIndex = noteEvents.indexOfLast { it.startBeat <= beat }
        val note = noteEvents[noteIndex]
        val beatsToNextPosition = noteEvents.getOrNull(noteIndex + 1)?.let { it.startBeat - note.startBeat } ?: note.beats
        return noteIndex + (beat - note.startBeat) / beatsToNextPosition
    }

    /**
     * @param notePosition Position on the staff, in note positions. Type: Double
     * @return The matching slot; rests between notes take their own slots, each for as long as it lasts. Type: Double
     */
    fun slotAtNotePosition(notePosition: Double): Double {
        val lastIndex = noteEvents.lastIndex
        if (notePosition <= 0.0) return slotAtBeat(noteEvents.first().startBeat + notePosition)
        if (notePosition >= lastIndex) return slotAtBeat(noteEvents.last().let { it.startBeat + (notePosition - lastIndex) * it.beats })
        val noteIndex = floor(notePosition).toInt()
        val fromBeat = noteEvents[noteIndex].startBeat
        return slotAtBeat(fromBeat + (notePosition - noteIndex) * (noteEvents[noteIndex + 1].startBeat - fromBeat))
    }

    /**
     * @param beat Time in beats from the start of the lesson. Type: Double
     * @return The slot sounding then and how much of it is over; before the start, one slot per beat. Type: Double
     */
    private fun slotAtBeat(beat: Double): Double {
        val event = events.lastOrNull { it.startBeat <= beat } ?: return beat
        return if (event.beats > 0) event.slot + (beat - event.startBeat) / event.beats else event.slot.toDouble()
    }
}
