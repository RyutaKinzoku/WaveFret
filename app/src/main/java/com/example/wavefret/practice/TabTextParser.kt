package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTuning

/**
 * Parses WaveFret's own plain-text tab format into an [Exercise]:
 *
 * ```
 * # comment
 * title: Open strings
 * tempo: 80
 * E0 A0 D0 G0
 * ```
 *
 * Optional `beats:` and `rests:` lines give the written rhythm, in beats
 * (a quarter note is 1): each note's length, then the rest before each
 * note followed by the rest after the last one, as in
 * `beats: 0.5 1` and `rests: 0 1.5 0.25`. Rests written one after another
 * are joined by `+`, as in `rests: 0 0.5+1 0`. A `rhythm: guessed` line marks
 * a rhythm worked out from a tab's spacing.
 *
 * An optional `bar:` line gives the beats in a bar and, for a tune that
 * leads into its first bar, the beats before it, as in `bar: 3 1`. A third
 * number says what the bar counts if not quarters: `bar: 6 0 8` is 6/8.
 *
 * An optional `key:` line gives the sharps of the key signature, or its flats
 * as a negative number: `key: -2` has two flats.
 *
 * A `mark:` line says what is written on a note, counted from 1: how to play
 * it, the chord and the words with it, and the repeat signs and tempo of its
 * bar, as in `mark: 3 slap accent chord=Am` or `mark: 8 repeat-end=2`.
 *
 * An optional `timing:` line lists each note's start time in milliseconds,
 * and an optional `source:` line names the recording it came from
 * (`source: audio <storedFileName>`; the `source: youtube <videoId>` of songs
 * saved before 0.50 is read and left out).
 *
 * Each note token is a string name from the tuning (case-insensitive)
 * immediately followed by a fret number. Note lines are read in order and
 * joined into one sequence; `+` joins notes plucked together, lowest
 * string first, as in `E3+G4`. A note reached without a pluck starts with `/`
 * for a slide or `^` for a hammer-on or pull-off, as in `A5 /A7`. `#` starts a comment that runs to end of line.
 *
 * @property tuning Tuning whose string names the tab refers to. Type: BassTuning
 */
class TabTextParser(private val tuning: BassTuning) {

    /**
     * @param tabText Full text of the tab. Type: String
     * @return The parsed exercise. Type: Exercise
     * @throws TabParseException If any line is malformed or no notes are present.
     */
    fun parse(tabText: String): Exercise {
        var title = UNTITLED_EXERCISE_TITLE
        var tempoBpm = DEFAULT_TEMPO_BPM
        val notes = mutableListOf<TabNote>()
        var noteOnsetsMillis: List<Long>? = null
        var timingLineNumber = 0
        var mediaSource: LessonMediaSource? = null
        var noteBeats: List<Double>? = null
        var restBeats: List<List<Double>>? = null
        var rhythmLineNumber = 0
        var isRhythmGuess = false
        var bar: List<Double>? = null
        var keyFifths = 0
        val notations = mutableMapOf<Int, Pair<Notation, Int>>()

        tabText.lines().forEachIndexed { lineIndex, rawLine ->
            val lineNumber = lineIndex + 1
            val line = rawLine.substringBefore(COMMENT_MARKER).trim()
            when {
                line.isEmpty() -> Unit
                line.startsWith(TITLE_HEADER, ignoreCase = true) ->
                    // A name may have a sharp in it
                    title = rawLine.trim().substring(TITLE_HEADER.length).trim()
                line.startsWith(TIMING_HEADER, ignoreCase = true) -> {
                    noteOnsetsMillis = parseTimings(line.substring(TIMING_HEADER.length).trim(), lineNumber)
                    timingLineNumber = lineNumber
                }
                line.startsWith(BEATS_HEADER, ignoreCase = true) -> {
                    noteBeats = parseBeats(line.substring(BEATS_HEADER.length).trim(), lineNumber)
                    rhythmLineNumber = lineNumber
                }
                line.startsWith(RESTS_HEADER, ignoreCase = true) -> {
                    restBeats = line.substring(RESTS_HEADER.length).trim().split(WHITESPACE)
                        .map { gap -> parseBeats(gap.replace(CHORD_SEPARATOR, " "), lineNumber).filter { it > 0.0 } }
                    rhythmLineNumber = lineNumber
                }
                line.equals(GUESSED_RHYTHM_LINE, ignoreCase = true) -> isRhythmGuess = true
                line.startsWith(BAR_HEADER, ignoreCase = true) -> {
                    bar = parseBeats(line.substring(BAR_HEADER.length).trim(), lineNumber)
                    rhythmLineNumber = lineNumber
                }
                line.startsWith(MARK_HEADER, ignoreCase = true) -> {
                    val (noteNumber, notation) = parseMark(line.substring(MARK_HEADER.length).trim(), lineNumber)
                    notations[noteNumber] = notation to lineNumber
                }
                line.startsWith(KEY_HEADER, ignoreCase = true) -> keyFifths = parseKey(line.substring(KEY_HEADER.length).trim(), lineNumber)
                line.startsWith(SOURCE_HEADER, ignoreCase = true) ->
                    mediaSource = parseMediaSource(line.substring(SOURCE_HEADER.length).trim(), lineNumber)
                line.startsWith(TEMPO_HEADER, ignoreCase = true) ->
                    tempoBpm = parseTempo(line.substring(TEMPO_HEADER.length).trim(), lineNumber)
                else -> line.split(WHITESPACE).mapTo(notes) { parseNoteToken(it, lineNumber) }
            }
        }

        if (notes.isEmpty()) throw TabParseException(null, "Tab contains no notes")
        for ((noteNumber, marked) in notations) {
            val note = notes.getOrNull(noteNumber - 1) ?: throw TabParseException(marked.second, "There is no note $noteNumber")
            notes[noteNumber - 1] = note.copy(notation = marked.first)
        }
        if (noteOnsetsMillis != null && noteOnsetsMillis.size != notes.size) {
            throw TabParseException(timingLineNumber, "Expected ${notes.size} timings, found ${noteOnsetsMillis.size}")
        }
        val rhythm = rhythmOf(noteBeats, restBeats, notes.size, rhythmLineNumber)?.copy(isGuess = isRhythmGuess)?.let { withBars(it, bar, rhythmLineNumber) }
        return try {
            Exercise(
                title = title,
                tuning = tuning,
                tempoBpm = tempoBpm,
                notes = notes,
                noteOnsetsMillis = noteOnsetsMillis,
                mediaSource = mediaSource,
                rhythm = rhythm,
                keyFifths = keyFifths
            )
        } catch (invalidTiming: IllegalArgumentException) {
            throw TabParseException(timingLineNumber, invalidTiming.message ?: "Invalid timing")
        }
    }

    /**
     * @param tempoText Text after the tempo header. Type: String
     * @param lineNumber Line being parsed, for error reporting. Type: Int
     * @return The tempo in beats per minute. Type: Int
     */
    private fun parseTempo(tempoText: String, lineNumber: Int): Int {
        val tempoBpm = tempoText.toIntOrNull()
        if (tempoBpm == null || tempoBpm <= 0) {
            throw TabParseException(lineNumber, "Tempo must be a positive whole number, was '$tempoText'")
        }
        return tempoBpm
    }

    /**
     * @param markText Text after the mark header, e.g. "3 slap chord=Am". Type: String
     * @param lineNumber Line being parsed, for error reporting. Type: Int
     * @return Which note, counted from 1, and what is written on it. Type: Pair<Int, Notation>
     */
    private fun parseMark(markText: String, lineNumber: Int): Pair<Int, Notation> {
        val noteNumber = markText.substringBefore(' ').toIntOrNull() ?: throw TabParseException(lineNumber, "'$markText' does not say which note")
        return try {
            noteNumber to NotationText.read(markText.substringAfter(' '))
        } catch (notAMark: IllegalArgumentException) {
            throw TabParseException(lineNumber, notAMark.message ?: "Invalid mark")
        }
    }

    /**
     * @param keyText Text after the key header. Type: String
     * @param lineNumber Line being parsed, for error reporting. Type: Int
     * @return Its sharps, or its flats as a negative number. Type: Int
     */
    private fun parseKey(keyText: String, lineNumber: Int): Int =
        keyText.toIntOrNull()?.takeIf { it in KeySignature.RANGE } ?: throw TabParseException(lineNumber, "'$keyText' is not a key signature")

    /**
     * @param sourceText Text after the source header, e.g. "audio 1700000000000.mp3". Type: String
     * @param lineNumber Line being parsed, for error reporting. Type: Int
     * @return The lesson's recording, or null for the videos lessons could have before 0.50. Type: LessonMediaSource?
     */
    private fun parseMediaSource(sourceText: String, lineNumber: Int): LessonMediaSource? {
        val sourceKind = sourceText.substringBefore(' ').lowercase()
        val sourceValue = sourceText.substringAfter(' ', missingDelimiterValue = "").trim()
        if (sourceValue.isEmpty()) throw TabParseException(lineNumber, "Source '$sourceText' has no value")
        return when (sourceKind) {
            YOUTUBE_SOURCE -> null
            AUDIO_SOURCE -> LessonMediaSource.StoredAudio(sourceValue)
            else -> throw TabParseException(lineNumber, "Unknown source '$sourceKind'")
        }
    }

    /**
     * @param timingText Text after the timing header. Type: String
     * @param lineNumber Line being parsed, for error reporting. Type: Int
     * @return Each note's start time, in milliseconds. Type: List<Long>
     */
    private fun parseTimings(timingText: String, lineNumber: Int): List<Long> {
        return timingText.split(WHITESPACE).filter { it.isNotEmpty() }.map { timingToken ->
            timingToken.toLongOrNull()?.takeIf { it >= 0 }
                ?: throw TabParseException(lineNumber, "'$timingToken' is not a time in milliseconds")
        }
    }

    /**
     * @param beatsText Text after a beats or rests header. Type: String
     * @param lineNumber Line being parsed, for error reporting. Type: Int
     * @return Each length, in beats. Type: List<Double>
     */
    private fun parseBeats(beatsText: String, lineNumber: Int): List<Double> {
        return beatsText.split(WHITESPACE).filter { it.isNotEmpty() }.map { beatsToken ->
            // A file can come from anyone, and an endless length would hang the app
            beatsToken.toDoubleOrNull()?.takeIf { it == 0.0 || it in SHORTEST_BEATS..LONGEST_BEATS }
                ?: throw TabParseException(lineNumber, "'$beatsToken' is not a length in beats")
        }
    }

    /**
     * @param noteBeats Note lengths, or null if the tab has none. Type: List<Double>?
     * @param restBeats Rests before each note and after the last, or null. Type: List<List<Double>>?
     * @param noteCount Notes in the tab. Type: Int
     * @param lineNumber Last rhythm line, for error reporting. Type: Int
     * @return The rhythm, or null when the tab has none. Type: LessonRhythm?
     */
    private fun rhythmOf(noteBeats: List<Double>?, restBeats: List<List<Double>>?, noteCount: Int, lineNumber: Int): LessonRhythm? {
        if (noteBeats == null && restBeats == null) return null
        if (noteBeats == null || restBeats == null) throw TabParseException(lineNumber, "Note lengths and rests must be given together")
        if (noteBeats.size != noteCount) throw TabParseException(lineNumber, "Expected $noteCount note lengths, found ${noteBeats.size}")
        if (restBeats.size != noteCount + 1) throw TabParseException(lineNumber, "Expected ${noteCount + 1} rests, found ${restBeats.size}")
        return try {
            LessonRhythm.of(noteBeats, restBeats.dropLast(1), restBeats.last())
        } catch (invalidRhythm: IllegalArgumentException) {
            throw TabParseException(lineNumber, invalidRhythm.message ?: "Invalid rhythm")
        }
    }

    /**
     * @param rhythm The tab's rhythm. Type: LessonRhythm
     * @param bar Numbers of the bar line: beats in a bar, beats before the first and what they count, or null if there is none. Type: List<Double>?
     * @param lineNumber Last rhythm line, for error reporting. Type: Int
     * @return The rhythm with its bars. Type: LessonRhythm
     */
    private fun withBars(rhythm: LessonRhythm, bar: List<Double>?, lineNumber: Int): LessonRhythm {
        if (bar == null) return rhythm
        return try {
            rhythm.copy(beatsPerBar = bar.firstOrNull()?.toInt() ?: 0, pickupBeats = bar.getOrElse(1) { 0.0 }, beatUnit = bar.getOrNull(2)?.toInt() ?: USUAL_BEAT_UNIT)
        } catch (invalidBar: IllegalArgumentException) {
            throw TabParseException(lineNumber, invalidBar.message ?: "Invalid bar")
        }
    }

    /**
     * @param noteToken One or several notes plucked together, such as "A5" or "E3+G4". Type: String
     * @param lineNumber Line being parsed, for error reporting. Type: Int
     * @return The note the token describes. Type: TabNote
     */
    private fun parseNoteToken(noteToken: String, lineNumber: Int): TabNote {
        val arrival = ARRIVAL_MARKS.entries.find { noteToken.startsWith(it.value) }
        val tones = noteToken.removePrefix(arrival?.value.orEmpty()).split(CHORD_SEPARATOR).map { parseTone(it, lineNumber) }
        return try {
            tones.first().copy(chordTones = tones.drop(1), arrival = arrival?.key)
        } catch (invalidChord: IllegalArgumentException) {
            throw TabParseException(lineNumber, invalidChord.message ?: "Invalid chord")
        }
    }

    /**
     * @param noteToken A single note such as "A5". Type: String
     * @param lineNumber Line being parsed, for error reporting. Type: Int
     * @return The note it describes. Type: TabNote
     */
    private fun parseTone(noteToken: String, lineNumber: Int): TabNote {
        val tokenMatch = NOTE_TOKEN_PATTERN.matchEntire(noteToken)
            ?: throw TabParseException(lineNumber, "'$noteToken' is not a string name followed by a fret")
        val (stringName, fretText) = tokenMatch.destructured
        val stringIndex = tuning.strings.indexOfFirst { it.name.equals(stringName, ignoreCase = true) }
        if (stringIndex < 0) {
            throw TabParseException(lineNumber, "'$stringName' is not a string in the ${tuning.name} tuning")
        }
        val fret = fretText.toIntOrNull()?.takeIf { it <= HIGHEST_FRET } ?: throw TabParseException(lineNumber, "There is no fret $fretText")
        return TabNote(stringIndex = stringIndex, fret = fret)
    }

    companion object {
        /** Tempo used when the tab has no tempo line. Type: Int */
        const val DEFAULT_TEMPO_BPM = 80

        /** Title used when the tab has no title line. Type: String */
        const val UNTITLED_EXERCISE_TITLE = "Untitled"

        private const val SHORTEST_BEATS = 1e-3
        private const val LONGEST_BEATS = 10_000.0
        private const val HIGHEST_FRET = 99
        private const val COMMENT_MARKER = "#"
        private const val BEATS_HEADER = "beats:"
        private const val RESTS_HEADER = "rests:"
        private const val TITLE_HEADER = "title:"
        private const val TEMPO_HEADER = "tempo:"
        private const val TIMING_HEADER = "timing:"
        private const val SOURCE_HEADER = "source:"

        /** Line that marks the rhythm as a guess. Type: String */
        const val GUESSED_RHYTHM_LINE = "rhythm: guessed"

        /** Source kind lessons made from a video had before 0.50. Type: String */
        const val YOUTUBE_SOURCE = "youtube"

        /** Source kind for stored audio files. Type: String */
        const val AUDIO_SOURCE = "audio"

        /** Bars count quarters unless they say otherwise. Type: Int */
        const val USUAL_BEAT_UNIT = 4

        /** Joins notes plucked together. Type: String */
        const val CHORD_SEPARATOR = "+"

        /** What a note reached without a pluck starts with. Type: Map<Arrival, String> */
        val ARRIVAL_MARKS = mapOf(Arrival.SLIDE to "/", Arrival.HAMMER to "^")
        private const val BAR_HEADER = "bar:"

        /** Starts a line with what is written on a note. Type: String */
        const val MARK_HEADER = "mark:"

        /** Starts the line of the key signature. Type: String */
        const val KEY_HEADER = "key:"
        private val WHITESPACE = Regex("\\s+")
        private val NOTE_TOKEN_PATTERN = Regex("([A-Za-z]+)(\\d+)")
    }
}
