package com.example.wavefret.practice

import kotlin.math.roundToLong

/**
 * Edits a lesson, typically one produced by audio transcription, without
 * breaking its invariants: every note keeps a timing (if the lesson is
 * timed) and a length and a rest (if it has a written rhythm), inserted
 * notes are timed sensibly, a deleted note leaves a rest so later notes
 * keep their beat, and a lesson always keeps at least one note and a
 * title. Each edit returns a new editor.
 *
 * @property lesson The lesson as edited so far. Type: Exercise
 */
class LessonEditor(val lesson: Exercise) {

    /**
     * @param noteIndex Note to change. Type: Int
     * @param newNote Where it should be played instead. Type: TabNote
     * @return An editor with the change applied. Type: LessonEditor
     */
    fun changeNote(noteIndex: Int, newNote: TabNote): LessonEditor =
        LessonEditor(lesson.copy(notes = lesson.notes.toMutableList().also { it[noteIndex] = newNote }))

    /**
     * @param noteIndex Note to remove. Type: Int
     * @return An editor without that note. Type: LessonEditor
     * @throws IllegalStateException If it is the only note left.
     */
    fun deleteNote(noteIndex: Int): LessonEditor {
        check(lesson.noteCount > 1) { "A lesson needs at least one note" }
        return LessonEditor(
            lesson.copy(
                notes = lesson.notes.without(noteIndex),
                noteOnsetsMillis = lesson.noteOnsetsMillis?.without(noteIndex),
                rhythm = lesson.rhythm?.let { rhythmWithout(it, noteIndex) }
            )
        )
    }

    /**
     * @param noteIndex Note after which to insert. Type: Int
     * @param newNote Note to insert. Type: TabNote
     * @return An editor with the new note, timed halfway to the next note (or a beat later at the end). Type: LessonEditor
     */
    fun insertNoteAfter(noteIndex: Int, newNote: TabNote): LessonEditor {
        val noteOnsetsMillis = lesson.noteOnsetsMillis
        val newOnsetsMillis = noteOnsetsMillis?.let { onsets ->
            // One before the first note, after a rest that opens the lesson
            val previousOnset = onsets.getOrNull(noteIndex) ?: 0L
            val newOnset = onsets.getOrNull(noteIndex + 1)?.let { nextOnset -> (previousOnset + nextOnset) / 2 }
                ?: (previousOnset + (MILLIS_PER_MINUTE / lesson.tempoBpm).roundToLong())
            onsets.toMutableList().also { it.add(noteIndex + 1, newOnset) }
        }
        return LessonEditor(
            lesson.copy(
                notes = lesson.notes.toMutableList().also { it.add(noteIndex + 1, newNote) },
                noteOnsetsMillis = newOnsetsMillis,
                rhythm = lesson.rhythm?.let { rhythm ->
                    rhythm.copy(
                        noteBeats = rhythm.noteBeats.toMutableList().also { it.add(noteIndex + 1, INSERTED_NOTE_BEATS) },
                        restBeatsBefore = rhythm.restBeatsBefore.toMutableList().also { it.add(noteIndex + 1, 0.0) }
                    )
                }
            )
        )
    }

    /**
     * @param noteIndex Note after which the rest falls. Type: Int
     * @param restBeats Length of the rest, in beats; 0 removes it. Type: Double
     * @return An editor with that rest; a lesson without a rhythm gets one beat per note first. Type: LessonEditor
     */
    fun setRestAfter(noteIndex: Int, restBeats: Double): LessonEditor {
        val rhythm = lesson.rhythm ?: LessonRhythm.oneBeatPerNote(lesson.noteCount)
        // One before the first note is a rest that opens the lesson
        val newRhythm = if (noteIndex == lesson.noteCount - 1) {
            rhythm.copy(restBeatsAtEnd = restBeats)
        } else {
            rhythm.copy(restBeatsBefore = rhythm.restBeatsBefore.toMutableList().also { it[noteIndex + 1] = restBeats })
        }
        return LessonEditor(lesson.copy(rhythm = newRhythm))
    }

    /**
     * @param noteIndex Note to change. Type: Int
     * @param noteBeats How long it lasts, in beats. Type: Double
     * @return An editor with that length; a lesson without a rhythm gets one beat per note first. Type: LessonEditor
     */
    fun setNoteLength(noteIndex: Int, noteBeats: Double): LessonEditor {
        val rhythm = lesson.rhythm ?: LessonRhythm.oneBeatPerNote(lesson.noteCount)
        return LessonEditor(lesson.copy(rhythm = rhythm.copy(noteBeats = rhythm.noteBeats.toMutableList().also { it[noteIndex] = noteBeats })))
    }

    /**
     * Ties a note to the one before it: both become one pluck that lasts as
     * long as the two.
     *
     * @param noteIndex The second note. Type: Int
     * @return An editor with one note in their place, played where the first one is. Type: LessonEditor
     */
    fun tieToPrevious(noteIndex: Int): LessonEditor {
        val rhythm = requireNotNull(lesson.rhythm) { "Only written lengths can be tied" }
        val tiedBeats = rhythm.noteBeats[noteIndex - 1] + rhythm.noteBeats[noteIndex]
        return LessonEditor(
            lesson.copy(
                notes = lesson.notes.without(noteIndex),
                noteOnsetsMillis = lesson.noteOnsetsMillis?.without(noteIndex),
                rhythm = rhythm.copy(
                    noteBeats = rhythm.noteBeats.without(noteIndex).toMutableList().also { it[noteIndex - 1] = tiedBeats },
                    restBeatsBefore = rhythm.restBeatsBefore.without(noteIndex)
                )
            )
        )
    }

    /**
     * @param index Which one to leave out. Type: Int
     * @return A list without it. Type: List<T>
     */
    private fun <T> List<T>.without(index: Int): List<T> = filterIndexed { at, _ -> at != index }

    /**
     * Gives a phrase the rhythm the player tapped; the notes around it and
     * the rest leading into it stay as they were.
     *
     * @param fromNoteIndex First note tapped. Type: Int
     * @param tapped Lengths and rests of the tapped notes. Type: LessonRhythm
     * @return An editor with that rhythm; it stops being a guess once every note was tapped. Type: LessonEditor
     */
    fun applyTappedRhythm(fromNoteIndex: Int, tapped: LessonRhythm): LessonEditor {
        val tappedCount = tapped.noteBeats.size
        if (tappedCount == lesson.noteCount) {
            val barsKept = lesson.rhythm?.let { tapped.copy(beatsPerBar = it.beatsPerBar, beatUnit = it.beatUnit, pickupBeats = it.pickupBeats) }
            return LessonEditor(lesson.copy(rhythm = barsKept ?: tapped))
        }
        val rhythm = lesson.rhythm ?: LessonRhythm.oneBeatPerNote(lesson.noteCount).copy(isGuess = true)
        val noteBeats = rhythm.noteBeats.toMutableList()
        val restBeatsBefore = rhythm.restBeatsBefore.toMutableList()
        for (offset in 0 until tappedCount) {
            noteBeats[fromNoteIndex + offset] = tapped.noteBeats[offset]
            if (offset > 0) restBeatsBefore[fromNoteIndex + offset] = tapped.restBeatsBefore[offset]
        }
        return LessonEditor(lesson.copy(rhythm = rhythm.copy(noteBeats = noteBeats, restBeatsBefore = restBeatsBefore)))
    }

    /**
     * @param rhythm Rhythm of the lesson. Type: LessonRhythm
     * @param noteIndex Note being deleted. Type: Int
     * @return The rhythm without that note, its time and the rest before it added to the next rest. Type: LessonRhythm
     */
    private fun rhythmWithout(rhythm: LessonRhythm, noteIndex: Int): LessonRhythm {
        val freedBeats = rhythm.restBeatsBefore[noteIndex] + rhythm.noteBeats[noteIndex]
        val restBeatsBefore = rhythm.restBeatsBefore.toMutableList()
        var restBeatsAtEnd = rhythm.restBeatsAtEnd
        if (noteIndex + 1 < restBeatsBefore.size) restBeatsBefore[noteIndex + 1] += freedBeats else restBeatsAtEnd += freedBeats
        restBeatsBefore.removeAt(noteIndex)
        return rhythm.copy(
            noteBeats = rhythm.noteBeats.without(noteIndex),
            restBeatsBefore = restBeatsBefore,
            restBeatsAtEnd = restBeatsAtEnd
        )
    }

    /**
     * @param newTitle New title; surrounding spaces are removed. Type: String
     * @return An editor with the new title. Type: LessonEditor
     * @throws IllegalArgumentException If the title is blank.
     */
    fun rename(newTitle: String): LessonEditor {
        require(newTitle.isNotBlank()) { "A lesson needs a title" }
        return LessonEditor(lesson.copy(title = newTitle.trim()))
    }

    /**
     * @param newTempoBpm New tempo for tempo mode. Type: Int
     * @return An editor with the new tempo. Type: LessonEditor
     */
    fun changeTempo(newTempoBpm: Int): LessonEditor = LessonEditor(lesson.copy(tempoBpm = newTempoBpm))

    private companion object {
        const val MILLIS_PER_MINUTE = 60_000.0
        const val INSERTED_NOTE_BEATS = 1.0
    }
}
