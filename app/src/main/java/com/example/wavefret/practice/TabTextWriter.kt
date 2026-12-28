package com.example.wavefret.practice

/**
 * Writes an [Exercise] in WaveFret's own plain-text tab format, the exact
 * inverse of [TabTextParser], so imported songs can be stored as text.
 *
 * @property notesPerLine How many note tokens to put on each line. Type: Int
 */
class TabTextWriter(private val notesPerLine: Int = DEFAULT_NOTES_PER_LINE) {

    init {
        require(notesPerLine > 0) { "Each line must hold at least one note" }
    }

    /**
     * @param exercise Exercise to write. Type: Exercise
     * @return The exercise as tab text, ending with a newline. Type: String
     */
    fun write(exercise: Exercise): String = buildString {
        append("title: ").append(exercise.title).append('\n')
        append("tempo: ").append(exercise.tempoBpm).append('\n')
        if (exercise.keyFifths != 0) append(TabTextParser.KEY_HEADER).append(' ').append(exercise.keyFifths).append('\n')
        exercise.notes.chunked(notesPerLine).forEach { lineNotes ->
            append(lineNotes.joinToString(" ") { note ->
                TabTextParser.ARRIVAL_MARKS[note.arrival].orEmpty() + note.allTones.joinToString(TabTextParser.CHORD_SEPARATOR) { it.stringName(exercise.tuning) + it.fret }
            }).append('\n')
        }
        exercise.notes.forEachIndexed { index, note ->
            if (note.notation != Notation()) append(TabTextParser.MARK_HEADER).append(' ').append(index + 1).append(' ').append(NotationText.write(note.notation)).append('\n')
        }
        exercise.rhythm?.let { rhythm ->
            append("beats: ").append(rhythm.noteBeats.joinToString(" ", transform = ::beatsText)).append('\n')
            append("rests: ").append(rhythm.rests.joinToString(" ") { gap -> gap.ifEmpty { listOf(0.0) }.joinToString(TabTextParser.CHORD_SEPARATOR, transform = ::beatsText) }).append('\n')
            rhythm.beatsPerBar?.let { append("bar: ").append(it).append(' ').append(beatsText(rhythm.pickupBeats)).append(if (rhythm.beatUnit == TabTextParser.USUAL_BEAT_UNIT) "" else " ${rhythm.beatUnit}").append('\n') }
            if (rhythm.isGuess) append(TabTextParser.GUESSED_RHYTHM_LINE).append('\n')
        }
        exercise.noteOnsetsMillis?.let { noteOnsetsMillis ->
            append("timing: ").append(noteOnsetsMillis.joinToString(" ")).append('\n')
        }
        when (val mediaSource = exercise.mediaSource) {
            is LessonMediaSource.YouTubeVideo -> append("source: ${TabTextParser.YOUTUBE_SOURCE} ${mediaSource.videoId}\n")
            is LessonMediaSource.StoredAudio -> append("source: ${TabTextParser.AUDIO_SOURCE} ${mediaSource.fileName}\n")
            null -> Unit
        }
    }

    /**
     * @param beats A length in beats. Type: Double
     * @return It without a trailing ".0" for whole beats, e.g. "1" or "0.5". Type: String
     */
    private fun beatsText(beats: Double): String =
        if (beats == Math.rint(beats)) beats.toLong().toString() else beats.toString()

    private companion object {
        const val DEFAULT_NOTES_PER_LINE = 8
    }
}
