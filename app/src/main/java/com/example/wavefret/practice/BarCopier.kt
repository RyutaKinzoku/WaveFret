package com.example.wavefret.practice

/**
 * Builds a song out of stretches of another. What crosses the edge of a
 * stretch is cut there, and a note held into it is plucked. Going back to a
 * stretch in another key also goes back to that key, unless the whole source
 * is kept: what is added to a song stays in the key it ends in.
 *
 * @param source Song to copy from, with a written rhythm. Type: Exercise
 * @param keepsSource Whether the new song begins with all of the source. Type: Boolean
 */
internal class BarCopier(private val source: Exercise, private val keepsSource: Boolean) {

    private val rhythm = requireNotNull(source.rhythm)
    private val events = LessonTimeline(source).events
    private val notes = if (keepsSource) source.notes.toMutableList() else mutableListOf()
    private val noteBeats = if (keepsSource) rhythm.noteBeats.toMutableList() else mutableListOf()
    private val rests = if (keepsSource) rhythm.rests.toMutableList() else mutableListOf(emptyList())
    private val sourceIndices = if (keepsSource) source.notes.indices.toMutableList() else mutableListOf()

    /** Key of the first stretch. Type: KeySignature? */
    private var startKey: KeySignature? = null

    /** Key at the end of what was copied so far. Type: KeySignature? */
    private var latestKey: KeySignature? = null

    /** For each note so far, the one it was copied from. Type: List<Int> */
    val copiedFrom: List<Int> get() = sourceIndices

    /**
     * @param beats Silence to add. Type: Double
     * @return Unit
     */
    fun addRest(beats: Double) {
        rests[rests.lastIndex] += beats
    }

    /**
     * @param start Where the stretch begins, in beats of the source. Type: Double
     * @param end Where it ends. Type: Double
     * @param notationOf What a copied note keeps of what is written on it, told whether it was cut at the start. Type: (Notation, Boolean) -> Notation
     * @return Unit
     */
    fun copy(start: Double, end: Double, notationOf: (Notation, Boolean) -> Notation) {
        val firstNote = noteCount
        for (event in events) {
            val from = maxOf(event.startBeat, start)
            val isWhole = from == event.startBeat && event.startBeat + event.beats < end + ROUNDING_BEATS
            val beats = if (isWhole) event.beats else minOf(event.startBeat + event.beats, end) - from
            if (beats < ROUNDING_BEATS) continue
            when (event) {
                is LessonTimeline.RestEvent -> addRest(beats)
                is LessonTimeline.NoteEvent -> {
                    val isCut = from != event.startBeat
                    val note = source.notes[event.noteIndex]
                    notes += note.copy(arrival = source.arrivalAt(event.noteIndex).takeUnless { isCut }, notation = notationOf(if (isCut) note.notation.copy(keyFifths = null) else note.notation, isCut))
                    noteBeats += beats
                    rests += emptyList<Double>()
                    sourceIndices += event.noteIndex
                }
            }
        }
        if (!keepsSource) writeKey(firstNote, start, end)
    }

    /**
     * @param firstNote First note of the stretch just copied. Type: Int
     * @param start Where the stretch begins, in beats of the source. Type: Double
     * @param end Where it ends. Type: Double
     * @return Unit
     */
    private fun writeKey(firstNote: Int, start: Double, end: Double) {
        val keyHere = source.keyMap.keyAt(start + ROUNDING_BEATS)
        if (startKey == null) {
            startKey = keyHere
            latestKey = keyHere
        }
        val first = notes.getOrNull(firstNote) ?: return
        if (keyHere != latestKey) notes[firstNote] = first.copy(notation = first.notation.copy(keyFifths = first.notation.keyFifths ?: keyHere.fifths))
        latestKey = source.keyMap.keyAt(end - ROUNDING_BEATS)
    }

    /** Notes so far. Type: Int */
    val noteCount: Int get() = notes.size

    /**
     * @param noteIndex A note already copied. Type: Int
     * @param tempoBpm Tempo to write on its bar, unless it has one. Type: Int
     * @return Unit
     */
    fun writeTempo(noteIndex: Int, tempoBpm: Int) {
        val note = notes[noteIndex]
        notes[noteIndex] = note.copy(notation = note.notation.copy(tempoBpm = note.notation.tempoBpm ?: tempoBpm))
    }

    /** @return The new song. Type: Exercise */
    fun song(): Exercise = source.copy(keyFifths = startKey?.fifths ?: source.keyFifths, notes = notes.toList(), rhythm = rhythm.with(noteBeats.toList(), rests.toList()))

    companion object {
        private const val ROUNDING_BEATS = 1e-3

        /**
         * @param song Song with written bars. Type: Exercise
         * @return It with a rest up to the end of its last bar, if it stops before. Type: Exercise
         */
        fun filledToTheBarLine(song: Exercise): Exercise {
            val rhythm = requireNotNull(song.rhythm)
            val missing = rhythm.pickupFrom(LessonTimeline(song).totalBeats)
            return if (missing == 0.0) song else song.copy(rhythm = rhythm.withRests(song.noteCount, rhythm.rests.last() + missing))
        }
    }
}
