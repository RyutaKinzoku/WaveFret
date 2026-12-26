package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.songimport.FretboardPositionFinder

/**
 * Writes a song by tapping where its notes go, on a tab or on a staff. A
 * tap after the last note adds one; a tap on another note selects it; a tap
 * in the selected note's own column moves it there. Every step returns a
 * new writer, and can be undone.
 *
 * @property lesson The song so far. Type: Exercise
 * @property selectedIndex Note the next choice changes. Type: Int
 * @property noteBeats Length of the next note or rest, in beats. Type: Double
 * @property addsToChord Whether a tap on another string joins the selected note instead of moving it. Type: Boolean
 * @param toneIndex Which of a chord's notes was touched last, lowest first. Type: Int
 * @param writtenStep Line or space the selected note was put on, or null to leave it to the staff. Type: Int?
 * @param previous The writer before the latest edit, or null at the start. Type: LessonWriter?
 */
data class LessonWriter(
    val lesson: Exercise,
    val selectedIndex: Int = 0,
    val noteBeats: Double = lesson.rhythm?.noteBeats?.getOrNull(selectedIndex) ?: NoteValue.QUARTER.beats,
    val addsToChord: Boolean = false,
    private val toneIndex: Int = 0,
    private val writtenStep: Int? = null,
    private val previous: LessonWriter? = null
) {
    private val editor get() = LessonEditor(lesson)
    private val positionFinder get() = FretboardPositionFinder(lesson.tuning)

    /** The selected note's part that a fret or a sign changes. Type: TabNote */
    val selectedTone: TabNote get() = lesson.notes[selectedIndex].allTones.let { it[toneIndex.coerceIn(it.indices)] }

    /** Whether there is an edit to undo. Type: Boolean */
    val canUndo: Boolean get() = previous != null

    /**
     * @param noteIndex Note to select. Type: Int
     * @return A writer with it selected and its length chosen. Type: LessonWriter
     */
    fun select(noteIndex: Int): LessonWriter =
        copy(selectedIndex = noteIndex, toneIndex = 0, writtenStep = null, noteBeats = lesson.rhythm?.noteBeats?.get(noteIndex) ?: noteBeats)

    /**
     * @param place Where the player tapped. Type: StaffPlace
     * @return A writer with what that means; unchanged for a pitch the bass doesn't have. Type: LessonWriter
     */
    fun tap(place: StaffPlace): LessonWriter {
        if (place.noteIndex != null && place.noteIndex != selectedIndex) return select(place.noteIndex)
        val tapped = positionOf(place) ?: return this
        val writer = when {
            place.noteIndex == null -> append(tapped)
            addsToChord -> toggleTone(tapped)
            else -> edited(editor.changeNote(selectedIndex, tapped)).copy(toneIndex = 0)
        }
        return writer.copy(writtenStep = place.step)
    }

    /**
     * @param fret Fret for the selected note. Type: Int
     * @return A writer with it there. Type: LessonWriter
     */
    fun chooseFret(fret: Int): LessonWriter = replaceTone(selectedTone.copy(fret = fret))

    /**
     * Puts a sign on the line or space the selected note is written on.
     *
     * @param accidental The sign. Type: StaffPitch.Accidental
     * @return A writer with the note raised, lowered or plain. Type: LessonWriter
     */
    fun chooseAccidental(accidental: StaffPitch.Accidental): LessonWriter {
        val step = writtenPitch().step
        return positionOf(StaffPitch.midiAt(step, accidental))?.let { replaceTone(it).copy(writtenStep = step) } ?: this
    }

    /**
     * Keeps to the line or space the player chose: a flat D is the same key
     * as a sharp C, which the staff may prefer, but its natural is a D.
     *
     * @return How the selected note is written. Type: StaffPitch
     */
    fun writtenPitch(): StaffPitch {
        val midi = positionFinder.openStringMidiNumbers()[selectedTone.stringIndex] + selectedTone.fret
        val asChosen = writtenStep?.let { step ->
            (listOf(null) + StaffPitch.Accidental.entries).firstOrNull { StaffPitch.midiAt(step, it) == midi }.let { StaffPitch(step, it) }
        }?.takeIf { StaffPitch.midiAt(it.step, it.accidental) == midi }
        return asChosen ?: StaffScore(lesson).heads[selectedIndex].first { StaffPitch.midiAt(it.step, it.accidental) == midi }
    }

    /**
     * @param beats Length for the selected note and the ones after it, in beats. Type: Double
     * @return A writer using it. Type: LessonWriter
     */
    fun chooseLength(beats: Double): LessonWriter = edited(editor.setNoteLength(selectedIndex, beats)).copy(noteBeats = beats)

    /** @return A writer with a rest of the chosen length after the selected note, added to any already there. Type: LessonWriter */
    fun addRest(): LessonWriter {
        val rhythm = lesson.rhythm
        val restBeats = rhythm?.restBeatsBefore?.getOrNull(selectedIndex + 1) ?: rhythm?.restBeatsAtEnd ?: 0.0
        return edited(editor.setRestAfter(selectedIndex, restBeats + noteBeats))
    }

    /**
     * @param beats Beats in each bar. Type: Int
     * @return A writer with the bars drawn that way. Type: LessonWriter
     */
    fun chooseBeatsPerBar(beats: Int): LessonWriter {
        val rhythm = lesson.rhythm ?: LessonRhythm.oneBeatPerNote(lesson.noteCount)
        return edited(LessonEditor(lesson.copy(rhythm = rhythm.copy(beatsPerBar = beats, pickupBeats = rhythm.pickupBeats.mod(beats.toDouble())))))
    }

    /** @return A writer without the selected note; the only note stays. Type: LessonWriter */
    fun delete(): LessonWriter {
        if (lesson.noteCount == 1) return this
        return edited(editor.deleteNote(selectedIndex)).copy(selectedIndex = (selectedIndex - 1).coerceAtLeast(0), toneIndex = 0)
    }

    /** @return The writer before the latest edit. Type: LessonWriter */
    fun undo(): LessonWriter = previous ?: this

    /**
     * @param editedLesson Result of an edit. Type: LessonEditor
     * @return A writer holding it, able to go back. Type: LessonWriter
     */
    fun edited(editedLesson: LessonEditor): LessonWriter =
        if (editedLesson.lesson == lesson) this
        else copy(lesson = editedLesson.lesson, selectedIndex = selectedIndex.coerceAtMost(editedLesson.lesson.noteCount - 1), previous = this)

    /**
     * @param note Note to add at the end. Type: TabNote
     * @return A writer with it selected; a rest at the end stays before it. Type: LessonWriter
     */
    private fun append(note: TabNote): LessonWriter {
        val last = lesson.noteCount - 1
        val longer = editor.insertNoteAfter(last, note).lesson
        val rhythm = longer.rhythm?.let { rhythm ->
            rhythm.copy(
                noteBeats = rhythm.noteBeats.dropLast(1) + noteBeats,
                restBeatsBefore = rhythm.restBeatsBefore.dropLast(1) + rhythm.restBeatsAtEnd,
                restBeatsAtEnd = 0.0
            )
        }
        return edited(LessonEditor(longer.copy(rhythm = rhythm))).copy(selectedIndex = last + 1, toneIndex = 0)
    }

    /**
     * @param tone Note to add to the selected one, or to leave out if its string is already in it. Type: TabNote
     * @return A writer with the chord. Type: LessonWriter
     */
    private fun toggleTone(tone: TabNote): LessonWriter {
        val tones = lesson.notes[selectedIndex].allTones
        val others = tones.filter { it.stringIndex != tone.stringIndex }
        if (others.isEmpty()) return replaceTone(tone)
        return withTones(if (others.size == tones.size) others + tone else others, tone.stringIndex)
    }

    /**
     * @param tone What the selected tone becomes. Type: TabNote
     * @return A writer with it, unless its string is already taken in the chord. Type: LessonWriter
     */
    private fun replaceTone(tone: TabNote): LessonWriter {
        val others = lesson.notes[selectedIndex].allTones - selectedTone
        return if (others.any { it.stringIndex == tone.stringIndex }) this else withTones(others + tone, tone.stringIndex)
    }

    /**
     * @param tones Every note to pluck together. Type: List<TabNote>
     * @param touchedString String of the one just touched. Type: Int
     * @return A writer with them as the selected note. Type: LessonWriter
     */
    private fun withTones(tones: List<TabNote>, touchedString: Int): LessonWriter {
        val sorted = tones.sortedBy { it.stringIndex }
        return edited(editor.changeNote(selectedIndex, sorted.first().copy(chordTones = sorted.drop(1))))
            .copy(toneIndex = sorted.indexOfFirst { it.stringIndex == touchedString }.coerceAtLeast(0))
    }

    /**
     * @param place Where the player tapped. Type: StaffPlace
     * @return Where that note is played: on a new string open, on a staff near the note before. Type: TabNote?
     */
    private fun positionOf(place: StaffPlace): TabNote? {
        place.stringIndex?.let { return TabNote(it, if (it == selectedTone.stringIndex) selectedTone.fret else 0) }
        return place.step?.let { positionOf(StaffPitch.midiAt(it)) }
    }

    /**
     * @param midiNumber Pitch as it sounds. Type: Int
     * @return Where to play it near the selected note, or null if the bass can't. Type: TabNote?
     */
    private fun positionOf(midiNumber: Int): TabNote? {
        val openStrings = positionFinder.openStringMidiNumbers()
        val canBePlayed = midiNumber in openStrings.first()..openStrings.last() + positionFinder.highestFret
        // Low frets first: that is where a beginner reads
        return if (canBePlayed) positionFinder.positionFor(midiNumber, previousNote = null) else null
    }

    companion object {
        private const val USUAL_TEMPO_BPM = 80
        private const val USUAL_BEATS_PER_BAR = 4

        /**
         * @param title Name to start with. Type: String
         * @return A song of one open string, to write from. Type: Exercise
         */
        fun newSong(title: String): Exercise = Exercise(
            title, BassTunings.STANDARD, USUAL_TEMPO_BPM, listOf(TabNote(0, 0)),
            rhythm = LessonRhythm.oneBeatPerNote(1).copy(beatsPerBar = USUAL_BEATS_PER_BAR)
        )
    }
}
