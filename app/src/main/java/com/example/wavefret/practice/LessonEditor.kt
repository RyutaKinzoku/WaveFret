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
     * @return An editor with the change applied; what is written on it stays. Type: LessonEditor
     */
    fun changeNote(noteIndex: Int, newNote: TabNote): LessonEditor =
        LessonEditor(lesson.copy(notes = lesson.notes.toMutableList().also { it[noteIndex] = newNote.copy(
            chordTones = newNote.chordTones.map { tone -> tone.copy(notation = Notation()) }, arrival = it[noteIndex].arrival, notation = it[noteIndex].notation
        ) }))

    /**
     * @param noteIndex Note to change. Type: Int
     * @param arrival How it is reached from the one before, or null to pluck it. Type: Arrival?
     * @return An editor with the change applied. Type: LessonEditor
     */
    fun setArrival(noteIndex: Int, arrival: Arrival?): LessonEditor =
        LessonEditor(lesson.copy(notes = lesson.notes.toMutableList().also { it[noteIndex] = it[noteIndex].copy(arrival = arrival) }))

    /**
     * @param noteIndex Note to remove. Type: Int
     * @return An editor without that note. Type: LessonEditor
     * @throws IllegalStateException If it is the only note left.
     */
    fun deleteNote(noteIndex: Int): LessonEditor {
        check(lesson.noteCount > 1) { "A lesson needs at least one note" }
        return LessonEditor(
            lesson.copy(
                // What slid from it has nothing to slide from
                notes = notesInheritingFrom(noteIndex).mapIndexed { index, note -> if (index == noteIndex + 1) note.copy(arrival = null) else note }.without(noteIndex),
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
                notes = lesson.notes.toMutableList().also { it.add(noteIndex + 1, newNote.copy(arrival = null)) },
                noteOnsetsMillis = newOnsetsMillis,
                rhythm = lesson.rhythm?.let { rhythm ->
                    rhythm.with(
                        noteBeats = rhythm.noteBeats.toMutableList().also { it.add(noteIndex + 1, INSERTED_NOTE_BEATS) },
                        rests = rhythm.rests.toMutableList().also { it.add(noteIndex + 1, emptyList()) }
                    )
                }
            )
        )
    }

    /**
     * @param noteIndex Note after which the rest falls. Type: Int
     * @param restBeats Length of the one rest there, in beats; 0 for none. Type: Double
     * @return An editor with that rest; a lesson without a rhythm gets one beat per note first. Type: LessonEditor
     */
    fun setRestAfter(noteIndex: Int, restBeats: Double): LessonEditor = setRestsAfter(noteIndex, listOf(restBeats).filter { it > 0.0 })

    /**
     * @param noteIndex Note after which the rests fall; one before the first for rests that open the lesson. Type: Int
     * @param rests Length of each, in order. Type: List<Double>
     * @return An editor with them; a lesson without a rhythm gets one beat per note first. Type: LessonEditor
     */
    fun setRestsAfter(noteIndex: Int, rests: List<Double>): LessonEditor {
        val rhythm = lesson.rhythm ?: LessonRhythm.oneBeatPerNote(lesson.noteCount)
        return LessonEditor(lesson.copy(rhythm = rhythm.withRests(noteIndex + 1, rests)))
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
                notes = notesInheritingFrom(noteIndex).without(noteIndex),
                noteOnsetsMillis = lesson.noteOnsetsMillis?.without(noteIndex),
                rhythm = rhythm.with(rhythm.noteBeats.without(noteIndex).toMutableList().also { it[noteIndex - 1] = tiedBeats }, rhythm.rests.without(noteIndex))
            )
        )
    }

    /**
     * What is written on a whole bar must not go away with one of its notes.
     *
     * @param noteIndex Note about to go. Type: Int
     * @return The notes, with its chord name and bar signs on a neighbour in the same bar. Type: List<TabNote>
     */
    private fun notesInheritingFrom(noteIndex: Int): List<TabNote> {
        val besides = BarLines(lesson).notesBeside(noteIndex)
        val heir = (noteIndex + 1).takeIf { it in besides } ?: (noteIndex - 1).takeIf { it in besides } ?: return lesson.notes
        return lesson.notes.mapIndexed { index, note -> if (index == heir) note.copy(notation = note.notation.inheriting(lesson.notes[noteIndex].notation)) else note }
    }

    /**
     * @param noteIndex A note. Type: Int
     * @return What is written on it, with the signs of its whole bar. Type: Notation
     */
    fun notationAt(noteIndex: Int): Notation {
        val bar = BarLines(lesson).notesBeside(noteIndex).map { lesson.notes[it].notation }
        return lesson.notes[noteIndex].notation.copy(
            tempoBpm = bar.firstNotNullOfOrNull { it.tempoBpm }, keyFifths = bar.firstNotNullOfOrNull { it.keyFifths },
            startsRepeat = bar.any { it.startsRepeat }, repeatTimes = bar.mapNotNull { it.repeatTimes }.maxOrNull()
        )
    }

    /**
     * @param noteIndex A note. Type: Int
     * @return The key signature that holds just before its bar, or that of the song in the first one. Type: KeySignature
     */
    fun keyBefore(noteIndex: Int): KeySignature {
        val bars = BarLines(lesson)
        val barStart = bars.barOf(noteIndex)?.let(bars::startOf)?.takeIf { it > 0.0 } ?: return KeySignature(lesson.keyFifths)
        return lesson.keyMap.keyAt(barStart - KEY_JUST_BEFORE_BEATS)
    }

    /**
     * @param noteIndex Note to change. Type: Int
     * @param notation What to write on it, as [notationAt] gives it; the signs of the bar go on its first note. Type: Notation
     * @return An editor with the change applied. Type: LessonEditor
     */
    fun setNotation(noteIndex: Int, notation: Notation): LessonEditor {
        val bar = BarLines(lesson).notesBeside(noteIndex)
        return LessonEditor(lesson.copy(notes = lesson.notes.mapIndexed { index, note ->
            if (index !in bar) return@mapIndexed note
            val own = (if (index == noteIndex) notation else note.notation).withoutBarSigns
            note.copy(
                notation = if (index != bar.first) own
                else own.copy(tempoBpm = notation.tempoBpm, keyFifths = notation.keyFifths, startsRepeat = notation.startsRepeat, repeatTimes = notation.repeatTimes)
            )
        }))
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
        val rests = rhythm.rests.toMutableList()
        for (offset in 0 until tappedCount) {
            noteBeats[fromNoteIndex + offset] = tapped.noteBeats[offset]
            if (offset > 0) rests[fromNoteIndex + offset] = tapped.rests[offset]
        }
        return LessonEditor(lesson.copy(rhythm = rhythm.with(noteBeats, rests)))
    }

    /**
     * @param rhythm Rhythm of the lesson. Type: LessonRhythm
     * @param noteIndex Note being deleted. Type: Int
     * @return The rhythm without that note, its time turned into rest. Type: LessonRhythm
     */
    private fun rhythmWithout(rhythm: LessonRhythm, noteIndex: Int): LessonRhythm {
        val (before, after) = rhythm.rests[noteIndex] to rhythm.rests[noteIndex + 1]
        val inARow = before + rhythm.noteBeats[noteIndex] + after
        // Rests written one by one stay so; otherwise the silence is one rest, however many notes are deleted
        val silence = if (before.size > 1 || after.size > 1) inARow else listOf(inARow.sum())
        val rests = rhythm.rests.toMutableList().also { it[noteIndex + 1] = silence }
        return rhythm.with(rhythm.noteBeats.without(noteIndex), rests.without(noteIndex))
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
        const val KEY_JUST_BEFORE_BEATS = 1e-3
        const val INSERTED_NOTE_BEATS = 1.0
    }
}
