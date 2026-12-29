package com.example.wavefret.practice

import com.example.wavefret.practice.songimport.FretboardPositionFinder
import kotlin.math.roundToInt

/**
 * A lesson as written music: which line or space each note goes on, with
 * which sign, how long it is and where the bars begin. Everything keeps the
 * slot it has in the tab, so both scroll alike.
 *
 * Every raised or lowered note carries its own sign, which a beginner reads
 * more easily, unless the player wrote a key signature,
 * which any bar can change.
 *
 * @param lesson Lesson to write. Type: Exercise
 */
class StaffScore(lesson: Exercise) {

    /**
     * One symbol of a note or rest; a length no single symbol has takes several.
     *
     * @property symbol Its length. Type: NoteSymbol
     * @property startsBar Whether a bar line comes just before it. Type: Boolean
     * @property barNumber Which bar begins with it, counting from 1 after any pickup, or null if none does. Type: Int?
     */
    data class Piece(val symbol: NoteSymbol, val startsBar: Boolean, val barNumber: Int? = null)

    /** Whether the note lengths are known, and so can be written. Type: Boolean */
    val hasRhythm: Boolean = lesson.rhythm?.let { !it.isGuess } ?: (lesson.noteOnsetsMillis == null)

    /** Beats in a bar, or null if the lesson doesn't say. Type: Int? */
    val beatsPerBar: Int? = when {
        !hasRhythm -> null
        lesson.rhythm == null -> USUAL_BEATS_PER_BAR
        else -> lesson.rhythm.beatsPerBar
    }

    /** What the time signature counts, 4 being quarters. Type: Int */
    val beatUnit: Int = lesson.rhythm?.beatUnit ?: USUAL_BEAT_UNIT

    private val barBeats: Double? = beatsPerBar?.let { lesson.rhythm?.barBeats ?: it.toDouble() }

    /** Time between two beats as they are felt: three eighths in 6/8. Type: Double */
    private val beatLength: Double =
        if (beatUnit == EIGHTH_UNIT && (beatsPerBar ?: 0) % EIGHTHS_IN_A_LONG_BEAT == 0) EIGHTHS_IN_A_LONG_BEAT / 2.0
        else minOf(1.0, USUAL_BEAT_UNIT.toDouble() / beatUnit)

    /** What each note looks like: one head, or a stack for a chord, lowest first. Type: List<List<StaffPitch>> */
    val heads: List<List<StaffPitch>>

    private val events = LessonTimeline(lesson).events
    private val keysOfSlots: List<KeySignature> = events.map { lesson.keyMap.keyAt(it.startBeat + ROUNDING_BEATS) }

    /** Signs beside the first clef. Type: KeySignature */
    val key: KeySignature = keysOfSlots.first()

    /** The key with the most signs, which the clef needs room for. Type: KeySignature */
    val widestKey: KeySignature = keysOfSlots.maxBy { it.steps.size }

    /** The same, only with the signs to write: none where the key signature already says it. Type: List<List<StaffPitch>> */
    val shownHeads: List<List<StaffPitch>>

    /** Symbols in each slot, by [LessonTimeline.Event.slot]. Type: List<List<Piece>> */
    val pieces: List<List<Piece>>

    /** Whether a bar line comes before each slot. Type: List<Boolean> */
    val startsBar: List<Boolean> get() = pieces.map { it.first().startsBar }

    private val piecesOfNotes: List<List<Piece>>

    /** Lowest step that needs room. Type: Int */
    val lowestStep: Int

    /** Highest step that needs room. Type: Int */
    val highestStep: Int

    init {
        val noteKeys = events.filterIsInstance<LessonTimeline.NoteEvent>().map { keysOfSlots[it.slot] }
        val openStrings = FretboardPositionFinder(lesson.tuning).openStringMidiNumbers()
        val pitches = lesson.notes.map { note -> note.allTones.map { openStrings[it.stringIndex] + it.fret } }
        // A key signature decides; without one the notes do
        val flatsByKey = noteKeys.distinct().associateWith { key ->
            if (key.fifths == 0) flatPitchClasses(pitches.filterIndexed { index, _ -> noteKeys[index] == key }.flatten())
            else if (key.fifths < 0) allButLeadingNote(FIFTH * key.fifths) else emptySet()
        }
        heads = pitches.mapIndexed { index, chord ->
            val key = noteKeys[index]
            val flats = flatsByKey.getValue(key)
            chord.sorted().map { midi ->
                key.pitchOf(midi).takeIf { key.fifths != 0 } ?: StaffPitch.of(midi, prefersFlat = midi.mod(SEMITONES_PER_OCTAVE) in flats)
            }
        }
        shownHeads = signsToWrite(noteKeys)
        val pickupBeats = lesson.rhythm?.pickupBeats ?: 0.0
        pieces = events.map { event ->
            if (hasRhythm) piecesOf(event.startBeat, event.beats, pickupBeats) else listOf(Piece(NoteSymbol(NoteValue.QUARTER), startsBar = false))
        }
        piecesOfNotes = events.filterIsInstance<LessonTimeline.NoteEvent>().map { pieces[it.slot] }
        lowestStep = minOf(LOWEST_STEP_SHOWN, heads.minOf { it.first().step } - 1)
        highestStep = maxOf(HIGHEST_STEP_SHOWN, heads.maxOf { it.last().step } + 1)
    }

    /**
     * @param slot A note or rest, by [LessonTimeline.Event.slot]. Type: Int
     * @return The key signature that holds there. Type: KeySignature
     */
    fun keyAtSlot(slot: Int): KeySignature = keysOfSlots[slot]

    /**
     * @param slot A note or rest, by [LessonTimeline.Event.slot]. Type: Int
     * @return Signs of the new key to write before it, naturals if it takes the old ones away; none where the key stays. Type: List<StaffPitch>
     */
    fun keySignsAt(slot: Int): List<StaffPitch> {
        val key = keysOfSlots.getOrNull(slot) ?: return emptyList()
        val before = keysOfSlots.getOrNull(slot - 1) ?: return emptyList()
        return if (key == before) emptyList() else key.signs.ifEmpty { before.steps.map { StaffPitch(it, StaffPitch.Accidental.NATURAL) } }
    }

    /**
     * @param noteIndex A note. Type: Int
     * @return Its symbols. Type: List<Piece>
     */
    fun piecesOfNote(noteIndex: Int): List<Piece> = piecesOfNotes[noteIndex]

    /**
     * @param noteIndex A note after the first. Type: Int
     * @return Whether it sounds higher than the one before. Type: Boolean
     */
    fun isHigherThanBefore(noteIndex: Int): Boolean {
        val (before, here) = listOf(heads[noteIndex - 1], heads[noteIndex]).map { chord -> chord.first().let { StaffPitch.midiAt(it.step, it.accidental) } }
        return here > before
    }

    /**
     * @param startBeat When the note or rest starts. Type: Double
     * @param beats How long it lasts. Type: Double
     * @param pickupBeats Beats before the first full bar. Type: Double
     * @return Its symbols, cut at every bar line it crosses. Type: List<Piece>
     */
    private fun piecesOf(startBeat: Double, beats: Double, pickupBeats: Double): List<Piece> {
        val barBeats = barBeats ?: return NoteSymbol.spelling(beats).map { Piece(it, startsBar = false) }
        val found = mutableListOf<Piece>()
        var at = startBeat
        val end = startBeat + beats
        while (end - at > ROUNDING_BEATS) {
            val intoBar = (at - pickupBeats + ROUNDING_BEATS).mod(barBeats) - ROUNDING_BEATS
            val next = minOf(end, at + barBeats - intoBar)
            val isOnBarLine = intoBar < ROUNDING_BEATS && at > ROUNDING_BEATS
            val barNumber = (((at - pickupBeats) / barBeats).roundToInt() + 1).takeIf { intoBar < ROUNDING_BEATS }
            NoteSymbol.spelling(next - at, (beatLength - intoBar).mod(beatLength)).forEachIndexed { index, symbol ->
                found += Piece(symbol, isOnBarLine && index == 0, barNumber.takeIf { index == 0 })
            }
            at = next
        }
        return found.ifEmpty { listOf(Piece(NoteSymbol(NoteValue.SIXTEENTH), startsBar = false)) }
    }

    /**
     * A note outside the key carries its sign; the next plain one on its line does too, to be sure.
     *
     * @param noteKeys Key signature each note is under. Type: List<KeySignature>
     * @return The heads with only the signs a reader needs. Type: List<List<StaffPitch>>
     */
    private fun signsToWrite(noteKeys: List<KeySignature>): List<List<StaffPitch>> {
        val altered = mutableSetOf<Int>()
        return heads.mapIndexed { index, chord ->
            val key = noteKeys[index]
            // A new signature starts over
            if (index > 0 && key != noteKeys[index - 1]) altered.clear()
            chord.map { pitch ->
                val isInKey = pitch.accidental == key.accidentalAt(pitch.step)
                when {
                    !isInKey -> pitch.copy(accidental = pitch.accidental ?: StaffPitch.Accidental.NATURAL).also { altered += it.step }
                    altered.remove(pitch.step) -> pitch.copy(accidental = pitch.accidental ?: StaffPitch.Accidental.NATURAL)
                    else -> pitch.copy(accidental = null)
                }
            }
        }
    }

    /**
     * Finds the key that has most of the notes, simplest first, because the
     * same black key is a sharp in some keys and a flat in others.
     *
     * @param midiNumbers Every pitch in the lesson. Type: List<Int>
     * @return Pitch classes to write as flats. Type: Set<Int>
     */
    private fun flatPitchClasses(midiNumbers: List<Int>): Set<Int> {
        val pitchClasses = midiNumbers.map { it.mod(SEMITONES_PER_OCTAVE) }
        val key = KEYS_SIMPLEST_FIRST.maxBy { key -> pitchClasses.count { (it - key).mod(SEMITONES_PER_OCTAVE) in MAJOR_SCALE } }
        if (key !in FLAT_KEYS) return emptySet()
        return allButLeadingNote(key)
    }

    /**
     * @param key Pitch class of a flat key's keynote. Type: Int
     * @return Pitch classes to write as flats: the note that leads into the relative minor is a raised one, even there. Type: Set<Int>
     */
    private fun allButLeadingNote(key: Int): Set<Int> =
        (0 until SEMITONES_PER_OCTAVE).toSet() - (key + LEADING_NOTE_OF_RELATIVE_MINOR).mod(SEMITONES_PER_OCTAVE)

    private companion object {
        const val SEMITONES_PER_OCTAVE = 12
        const val FIFTH = 7
        const val USUAL_BEATS_PER_BAR = 4
        const val USUAL_BEAT_UNIT = 4
        const val EIGHTH_UNIT = 8
        const val EIGHTHS_IN_A_LONG_BEAT = 3
        const val ROUNDING_BEATS = 1e-3

        /** Room for a stem that points away from the staff's middle. */
        const val LOWEST_STEP_SHOWN = -3
        const val HIGHEST_STEP_SHOWN = 11
        const val LEADING_NOTE_OF_RELATIVE_MINOR = 8
        val MAJOR_SCALE = setOf(0, 2, 4, 5, 7, 9, 11)

        /** C, then G and F, D and B flat, and so on. */
        val KEYS_SIMPLEST_FIRST = listOf(0, 7, 5, 2, 10, 9, 3, 4, 8, 11, 1, 6)
        val FLAT_KEYS = setOf(5, 10, 3, 8, 1)
    }
}
