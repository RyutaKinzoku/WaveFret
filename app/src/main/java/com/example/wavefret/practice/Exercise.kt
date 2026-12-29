package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTuning
import com.example.wavefret.common.time.TempoChange
import com.example.wavefret.common.time.TempoMap
import kotlin.math.roundToInt

/**
 * A practice piece: an ordered sequence of tab notes, the tuning they are
 * played in, and the tempo used when practicing in time.
 *
 * @property title Display name of the exercise. Type: String
 * @property tuning Tuning the notes are written for. Type: BassTuning
 * @property tempoBpm Tempo for tempo mode, one note per beat, in beats per minute. Type: Int
 * @property notes The notes to play, in order. Type: List<TabNote>
 * @property noteOnsetsMillis When each note starts in the original recording, or null
 *   for exercises without timing. Type: List<Long>?
 * @property mediaSource Recording the timings refer to, for play-along, or null. Type: LessonMediaSource?
 * @property rhythm Written rhythm with rests, or null to play one note per beat. Type: LessonRhythm?
 * @property keyFifths Sharps of the key signature it starts with, or flats when negative; 0 when none is written. Type: Int
 */
data class Exercise(
    val title: String,
    val tuning: BassTuning,
    val tempoBpm: Int,
    val notes: List<TabNote>,
    val noteOnsetsMillis: List<Long>? = null,
    val mediaSource: LessonMediaSource? = null,
    val rhythm: LessonRhythm? = null,
    val keyFifths: Int = 0
) {
    init {
        require(notes.isNotEmpty()) { "Exercise must contain at least one note" }
        require(tempoBpm > 0) { "Tempo must be positive, was $tempoBpm" }
        require(notes.all { note -> note.allTones.all { it.stringIndex < tuning.strings.size } }) {
            "Every note must be on a string of the ${tuning.name} tuning"
        }
        require(rhythm == null || rhythm.noteBeats.size == notes.size) { "The rhythm must give every note a length" }
        require(keyFifths in KeySignature.RANGE) { "There is no key signature with $keyFifths signs" }
        if (noteOnsetsMillis != null) {
            require(noteOnsetsMillis.size == notes.size) { "There must be one timing per note" }
            require(noteOnsetsMillis.zipWithNext().all { (earlier, later) -> later >= earlier }) {
                "Note timings must not go backwards"
            }
        }
    }

    /**
     * @param offsetMillis Time to add to every note, e.g. where in a video listening started. Type: Long
     * @return The same lesson with every timing moved by the offset. Type: Exercise
     */
    fun withTimingsShiftedBy(offsetMillis: Long): Exercise =
        copy(noteOnsetsMillis = noteOnsetsMillis?.map { onsetMillis -> onsetMillis + offsetMillis })

    /**
     * Cuts out a part to practise on its own, such as the riff of a song.
     *
     * @param noteRange First and last note of the part. Type: IntRange
     * @return The part, with its rhythm and without the recording. Type: Exercise
     */
    fun excerpt(noteRange: IntRange): Exercise {
        val onsetsMillis = noteOnsetsMillis?.slice(noteRange)
        return copy(
            tempoBpm = tempoMap.bpmAt(LessonTimeline(this).noteStartBeat(noteRange.first) + ROUNDING_BEATS),
            keyFifths = keyMap.keyAt(LessonTimeline(this).noteStartBeat(noteRange.first) + ROUNDING_BEATS).fifths,
            notes = notes.slice(noteRange),
            noteOnsetsMillis = onsetsMillis?.map { it - onsetsMillis.first() },
            mediaSource = null,
            rhythm = rhythm?.let { whole ->
                whole.with(whole.noteBeats.slice(noteRange), listOf(emptyList<Double>()) + whole.rests.slice(noteRange.first + 1..noteRange.last + 1))
                    .copy(pickupBeats = whole.pickupFrom(LessonTimeline(this).noteStartBeat(noteRange.first)))
            }
        )
    }

    /**
     * @param noteIndex A note. Type: Int
     * @return How it is reached from the one before, or null if it is plucked. Type: Arrival?
     */
    fun arrivalAt(noteIndex: Int): Arrival? = notes[noteIndex].arrival?.takeIf { canArriveAt(noteIndex, it) }

    /**
     * @param noteIndex A note. Type: Int
     * @param arrival A way to reach it. Type: Arrival
     * @return Whether the note before it can lead there: the same strings, other frets and no rest between. Type: Boolean
     */
    fun canArriveAt(noteIndex: Int, arrival: Arrival): Boolean {
        val from = notes.getOrNull(noteIndex - 1)?.allTones ?: return false
        val to = notes[noteIndex].allTones
        val keepsRinging = (rhythm?.restBeatsBefore?.get(noteIndex) ?: 0.0) == 0.0
        if (listOf(noteIndex - 1, noteIndex).any { index -> notes[index].isDead || NoteMark.HARMONIC in notes[index].marks }) return false
        if (!keepsRinging || from.map { it.stringIndex } != to.map { it.stringIndex } || from == to) return false
        return when (arrival) {
            Arrival.SLIDE -> (from + to).none { it.fret == 0 }
            Arrival.HAMMER -> to.size == 1
        }
    }

    /** The tempo at the start and wherever a bar has its own. Type: TempoMap */
    val tempoMap: TempoMap by lazy {
        val marked = notes.indices.filter { notes[it].notation.tempoBpm != null }
        val bars = BarLines(this)
        if (marked.isEmpty() || !bars.areKnown) return@lazy TempoMap(tempoBpm)
        val tempoByBeat = marked.associate { bars.startOf(requireNotNull(bars.barOf(it))) to requireNotNull(notes[it].notation.tempoBpm) }
        TempoMap(tempoByBeat[0.0] ?: tempoBpm, (tempoByBeat - 0.0).map { (beat, bpm) -> TempoChange(beat, bpm) }.sortedBy { it.beat })
    }

    /** The key signature at the start and wherever a bar has its own. Type: KeyMap */
    val keyMap: KeyMap by lazy {
        val marked = notes.indices.filter { notes[it].notation.keyFifths != null }
        val bars = BarLines(this)
        if (marked.isEmpty() || !bars.areKnown) return@lazy KeyMap(KeySignature(keyFifths))
        val keyByBeat = marked.associate { bars.startOf(requireNotNull(bars.barOf(it))) to KeySignature(requireNotNull(notes[it].notation.keyFifths)) }
        KeyMap(keyByBeat[0.0] ?: KeySignature(keyFifths), (keyByBeat - 0.0).map { (beat, key) -> KeyMap.Change(beat, key) }.sortedBy { it.beat })
    }

    /**
     * @param newTempoBpm Tempo to play it at. Type: Int
     * @return It at that tempo, with every tempo written in it as much faster or slower. Type: Exercise
     */
    fun atTempo(newTempoBpm: Int): Exercise = copy(
        tempoBpm = newTempoBpm,
        notes = if (notes.all { it.notation.tempoBpm == null }) notes else notes.map { note ->
            val scaled = note.notation.tempoBpm?.let { (it.toDouble() * newTempoBpm / tempoBpm).roundToInt().coerceAtLeast(1) }
            note.copy(notation = note.notation.copy(tempoBpm = scaled))
        }
    )

    /** How many notes the exercise has. Type: Int */
    val noteCount: Int get() = notes.size

    private companion object {
        /** Triplets don't add up to whole beats exactly. */
        const val ROUNDING_BEATS = 1e-3
    }
}
