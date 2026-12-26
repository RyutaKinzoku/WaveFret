package com.example.wavefret.practice.jam

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.common.music.NoteMapper
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.LessonRhythm
import com.example.wavefret.practice.TabNote

/**
 * One note of a riff, on a grid of half beats.
 *
 * @property step When it starts: 0 is the riff's first downbeat, 2 the next beat. Type: Int
 * @property lengthSteps How long it is held, in half beats. Type: Int
 * @property tabNote Where it is played. Type: TabNote
 */
data class RiffNote(val step: Int, val lengthSteps: Int, val tabNote: TabNote) {

    /** Pitch as a MIDI note number, in standard tuning. Type: Int */
    val midiNumber: Int get() = OPEN_E_MIDI + tabNote.stringIndex * SEMITONES_BETWEEN_STRINGS + tabNote.fret

    /** Its name without the octave, such as "G". Type: String */
    val letter: String get() = NoteMapper.nameOf(midiNumber)

    private companion object {
        const val OPEN_E_MIDI = 28
        const val SEMITONES_BETWEEN_STRINGS = 5
    }
}

/**
 * A two-bar bass riff: short enough to hold in your head, long enough to
 * be a groove. It is read as two rows of eight half beats, a question and
 * its answer.
 *
 * @property name What the riff is called. Type: String
 * @property skill What it practises. Type: JamSkill
 * @property chords The band's chord behind each row. Type: List<Chord>
 * @property notes Its notes, first to last. Type: List<RiffNote>
 * @property isNoteCall True if the band only names the notes, so any octave of them counts. Type: Boolean
 */
data class Riff(val name: String, val skill: JamSkill, val chords: List<Chord>, val notes: List<RiffNote>, val isNoteCall: Boolean = false) {

    init {
        require(notes.isNotEmpty()) { "A riff needs at least one note" }
        require(chords.size == STEPS / STEPS_PER_ROW) { "A riff needs one chord per row" }
        require(notes.zipWithNext().all { (note, next) -> note.step + note.lengthSteps <= next.step }) { "Notes must be in order and not overlap" }
        require(notes.first().step >= 0 && notes.last().run { step + lengthSteps } <= STEPS) { "Notes must fit in the riff" }
    }

    /**
     * Strips the riff to its skeleton, to learn first and build back up:
     * the notes on the beat or, if they all are, every other one.
     *
     * @return The simpler riff; the same one if it cannot get simpler. Type: Riff
     */
    fun simplified(): Riff {
        val onTheBeat = notes.filter { it.step % STEPS_PER_BEAT == 0 }
        val skeleton = if (onTheBeat.size < notes.size) onTheBeat else notes.filterIndexed { index, _ -> index % 2 == 0 }
        return copy(notes = skeleton.ifEmpty { notes.take(1) })
    }

    /**
     * @param tempoBpm Tempo it was jammed at. Type: Int
     * @return The riff as a lesson for the library, rests included. Type: Exercise
     */
    fun toLesson(tempoBpm: Int): Exercise {
        val ends = notes.map { it.step + it.lengthSteps }
        return Exercise(
            title = name,
            tuning = BassTunings.STANDARD,
            tempoBpm = tempoBpm,
            notes = notes.map { it.tabNote },
            rhythm = LessonRhythm(
                noteBeats = notes.map { beatsIn(it.lengthSteps) },
                restBeatsBefore = notes.mapIndexed { index, note -> beatsIn(note.step - (ends.getOrNull(index - 1) ?: 0)) },
                restBeatsAtEnd = beatsIn(STEPS - ends.last())
            )
        )
    }

    /**
     * @param steps Half beats. Type: Int
     * @return Beats. Type: Double
     */
    private fun beatsIn(steps: Int): Double = steps.toDouble() / STEPS_PER_BEAT

    companion object {
        /** Half beats in a riff. Type: Int */
        const val STEPS = 16

        /** Half beats in one of its two rows (a bar). Type: Int */
        const val STEPS_PER_ROW = 8

        /** Half beats in a beat. Type: Int */
        const val STEPS_PER_BEAT = 2
    }
}
