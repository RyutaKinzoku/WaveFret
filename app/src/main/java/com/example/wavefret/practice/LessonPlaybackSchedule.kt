package com.example.wavefret.practice

import com.example.wavefret.common.audio.NoteTouch
import kotlin.math.roundToLong

/**
 * Decides when each note of a lesson sounds when it is played back to be
 * heard. Lessons with a written rhythm play each note for its length at
 * their tempo, with silence for the rests; lessons taken from a recording
 * keep its rhythm, starting at the first note, with long silences
 * shortened; other lessons play one note per beat at their tempo. Notes are played one after another, so
 * notes that started together in the song are still each heard briefly.
 */
class LessonPlaybackSchedule {

    /**
     * @param lesson Lesson to play back. Type: Exercise
     * @param fromNoteIndex First note to play; playback time starts there. Type: Int
     * @return Its notes from that one on, in order, each with its start and length. Type: List<ScheduledNote>
     */
    fun schedule(lesson: Exercise, fromNoteIndex: Int = 0): List<ScheduledNote> {
        val notes = scheduleOnsets(lesson, fromNoteIndex).map { note ->
            note.copy(touch = lesson.notes[note.noteIndex].marks.sorted().fold(NoteTouch()) { touch, mark -> mark.changed(touch) })
        }
        return notes.mapIndexed { position, note ->
            // The first one sounded has nothing to slide from
            val before = notes.getOrNull(position - 1) ?: return@mapIndexed note
            when (lesson.arrivalAt(note.noteIndex)) {
                Arrival.SLIDE -> note.copy(glideMillis = minOf(SLIDE_MILLIS, before.durationMillis / 2))
                Arrival.HAMMER -> note.copy(glideMillis = HAMMER_MILLIS)
                null -> note
            }
        }
    }

    /**
     * @param lesson Lesson to play back. Type: Exercise
     * @param fromNoteIndex First note to play. Type: Int
     * @return Its notes from that one on, as if each were plucked. Type: List<ScheduledNote>
     */
    private fun scheduleOnsets(lesson: Exercise, fromNoteIndex: Int): List<ScheduledNote> {
        val rhythm = lesson.rhythm
        if (rhythm != null) return scheduleWrittenRhythm(lesson, rhythm, fromNoteIndex)
        val beatMillis = MILLIS_PER_MINUTE / lesson.tempoBpm
        val onsetsMillis = lesson.noteOnsetsMillis
        var startMillis = 0L
        return lesson.notes.withIndex().drop(fromNoteIndex).map { (index, note) ->
            val durationMillis = if (onsetsMillis == null || index == lesson.notes.lastIndex) {
                beatMillis
            } else {
                (onsetsMillis[index + 1] - onsetsMillis[index]).coerceIn(SHORTEST_NOTE_MILLIS, LONGEST_GAP_MILLIS)
            }
            ScheduledNote(index, note.expectedFrequencyHz(lesson.tuning), startMillis, durationMillis, note.chordHz(lesson.tuning))
                .also { startMillis += durationMillis }
        }
    }

    /**
     * @param lesson Lesson to play back. Type: Exercise
     * @param rhythm Its written rhythm. Type: LessonRhythm
     * @param fromNoteIndex First note to play. Type: Int
     * @return Its notes from that one on, each starting on its beat and lasting its length. Type: List<ScheduledNote>
     */
    private fun scheduleWrittenRhythm(lesson: Exercise, rhythm: LessonRhythm, fromNoteIndex: Int): List<ScheduledNote> {
        val tempoMap = lesson.tempoMap
        val timeline = LessonTimeline(lesson)
        val firstMillis = tempoMap.millisAt(timeline.noteStartBeat(fromNoteIndex))
        return (fromNoteIndex until lesson.noteCount).map { index ->
            val startBeat = timeline.noteStartBeat(index)
            val startMillis = tempoMap.millisAt(startBeat)
            val ringsOn = NoteMark.LET_RING in lesson.notes[index].marks
            val endBeat = if (!ringsOn) startBeat + rhythm.noteBeats[index] else if (index == lesson.notes.lastIndex) timeline.totalBeats else timeline.noteStartBeat(index + 1)
            ScheduledNote(
                noteIndex = index,
                frequencyHz = lesson.notes[index].expectedFrequencyHz(lesson.tuning),
                startMillis = (startMillis - firstMillis).roundToLong(),
                durationMillis = (tempoMap.millisAt(endBeat) - startMillis).roundToLong(),
                chordHz = lesson.notes[index].chordHz(lesson.tuning)
            )
        }
    }

    private companion object {
        const val MILLIS_PER_MINUTE = 60_000L
        const val SLIDE_MILLIS = 150L
        const val HAMMER_MILLIS = 8L
        const val SHORTEST_NOTE_MILLIS = 80L
        const val LONGEST_GAP_MILLIS = 2_000L
    }
}
