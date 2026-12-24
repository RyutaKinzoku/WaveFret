package com.example.wavefret.practice.songimport

import com.example.wavefret.practice.BeatGrid
import com.example.wavefret.practice.LessonRhythm

/**
 * Finds the rhythm of an ASCII tab, which has no standard way to write it.
 * For each system it tries, most reliable first:
 *
 * 1. note-length letters above it (`Q E E H`; a letter over nothing is a rest);
 * 2. a count above or below it (`1 + 2 + 3 + 4 +`);
 * 3. how far apart the notes are inside each bar, which is only a guess.
 *
 * A tab without bar lines says nothing about time, so it gets no rhythm.
 *
 * @property beatGrid Decides which position a measured one stands for. Type: BeatGrid
 */
class AsciiTabRhythmReader(private val beatGrid: BeatGrid = BeatGrid()) {

    /**
     * @param systems Systems of the tab, in order. Type: List<AsciiTabSystem>
     * @param beatsPerBar Beats in a bar. Type: Int
     * @return Length and rests of each note column, or null if the tab does not tell. Type: LessonRhythm?
     */
    fun read(systems: List<AsciiTabSystem>, beatsPerBar: Int): LessonRhythm? {
        val timings = systems.map { system ->
            lettersTiming(system) ?: countTiming(system) ?: spacingTiming(system, beatsPerBar)
        }
        if (timings.all { it == null }) return null
        return rhythmOf(systems.zip(timings) { system, timing -> timing ?: oneBeatEach(system) }, beatsPerBar)
    }

    /**
     * @param line A line of text near a tab. Type: String
     * @return Whether it is written like note lengths or a count. Type: Boolean
     */
    fun isRhythmLine(line: String): Boolean = letterTokens(line) != null || countTokens(line) != null

    /**
     * @param system System to read. Type: AsciiTabSystem
     * @return Its timing by the letters above it, or null if there are none that fit. Type: SystemTiming?
     */
    private fun lettersTiming(system: AsciiTabSystem): SystemTiming? = system.surroundingLines.firstNotNullOfOrNull { line ->
        val tokens = letterTokens(line) ?: return@firstNotNullOfOrNull null
        val noteColumns = system.noteColumns.map { it + system.firstColumn }.toSet()
        val shift = COLUMN_SHIFTS.firstOrNull { shift -> tokens.map { it.column + shift }.containsAll(noteColumns) }
            ?: return@firstNotNullOfOrNull null
        var beat = 0.0
        val marks = tokens.map { token -> Mark(beat, token.column + shift in noteColumns).also { beat += token.beats } }
        SystemTiming(marks, totalBeats = beat, longestNoteBeats = Double.MAX_VALUE, isGuess = false)
    }

    /**
     * @param system System to read. Type: AsciiTabSystem
     * @return Its timing by the count next to it, or null if there is none that fits. Type: SystemTiming?
     */
    private fun countTiming(system: AsciiTabSystem): SystemTiming? = system.surroundingLines.firstNotNullOfOrNull { line ->
        val tokens = countTokens(line) ?: return@firstNotNullOfOrNull null
        val columns = system.noteColumns.map { it + system.firstColumn }
        val shift = COLUMN_SHIFTS.maxBy { shift -> columns.count { column -> tokens.any { it.column + shift == column } } }
        val countedNotes = columns.count { column -> tokens.any { it.column + shift == column } }
        if (countedNotes * 2 < columns.size) return@firstNotNullOfOrNull null

        /** Beat counted at a column of the tab, or null outside the count. */
        fun beatAt(column: Int): Double? {
            val before = tokens.lastOrNull { it.column + shift <= column } ?: return null
            val after = tokens.firstOrNull { it.column + shift > column } ?: return before.beats.takeIf { before.column + shift == column }
            val share = (column - before.column - shift).toDouble() / (after.column - before.column)
            return beatGrid.snap(before.beats + share * (after.beats - before.beats)).beats
        }
        val noteMarks = columns.map { Mark(beatAt(it) ?: return@firstNotNullOfOrNull null, isNote = true) }
        val deadMarks = system.deadColumns.mapNotNull { column -> beatAt(column + system.firstColumn)?.let { Mark(it, isNote = false) } }
        val beatsPerBar = line.filter(Char::isDigit).maxOf(Char::digitToInt)
        val totalBeats = (tokens.last().beats.toInt() / beatsPerBar + 1.0) * beatsPerBar
        timingOrNull(noteMarks + deadMarks, totalBeats, isGuess = false)
    }

    /**
     * @param system System to read. Type: AsciiTabSystem
     * @param beatsPerBar Beats in a bar. Type: Int
     * @return Its timing by the spacing of its bars, or null if it has none that make sense. Type: SystemTiming?
     */
    private fun spacingTiming(system: AsciiTabSystem, beatsPerBar: Int): SystemTiming? {
        val bars = barsOf(system)
        if (bars.isEmpty() || bars.any { it.marks.size > MOST_NOTES_IN_A_BAR }) return null
        if (bars.size == 1 && bars.single().width > WIDEST_LONE_BAR) return null
        // The dash many people put after each bar line is the same in every bar.
        val sharedPadding = bars.mapNotNull { bar -> bar.marks.firstOrNull()?.column }.minOrNull() ?: 0
        val fittedBars = (0..sharedPadding.coerceAtMost(WIDEST_PADDING)).map { padding ->
            bars.map { bar -> fitBar(bar, padding, beatsPerBar) }
        }.filter { fits -> fits.none { it == null } }.minByOrNull { fits -> fits.sumOf { it!!.cost } } ?: return null
        val marks = fittedBars.flatMapIndexed { index, fit -> fit!!.marks.map { it.copy(beat = it.beat + index * beatsPerBar) } }
        return SystemTiming(marks, bars.size * beatsPerBar.toDouble(), LONGEST_GUESSED_NOTE_BEATS, isGuess = true)
    }

    /**
     * Spreads a bar's columns over its beats, trying it a dash narrower and
     * wider, since the last dash is often missing or doubled.
     *
     * @param bar Bar to read. Type: Bar
     * @param padding Columns before its first beat. Type: Int
     * @param beatsPerBar Beats in the bar. Type: Int
     * @return The best fit, or null if two marks land on the same moment. Type: BarFit?
     */
    private fun fitBar(bar: Bar, padding: Int, beatsPerBar: Int): BarFit? = listOf(0, -1, 1).mapNotNull { extraWidth ->
        val width = bar.width - padding + extraWidth
        if (bar.marks.any { it.column - padding >= width }) return@mapNotNull null
        val snaps = bar.marks.map { beatGrid.snap((it.column - padding) * beatsPerBar.toDouble() / width) }
        val isInOrder = snaps.zipWithNext().all { (earlier, later) -> earlier.beats < later.beats }
        if (!isInOrder || snaps.any { it.beats >= beatsPerBar }) return@mapNotNull null
        BarFit(
            marks = bar.marks.zip(snaps) { mark, snap -> Mark(snap.beats, mark.isNote) },
            cost = snaps.sumOf { it.cost } + if (extraWidth == 0) 0.0 else RESIZED_BAR_COST
        )
    }.minByOrNull { it.cost }

    /**
     * @param system System to cut. Type: AsciiTabSystem
     * @return Its bars, without repeat signs; empty if it has no bar lines. Type: List<Bar>
     */
    private fun barsOf(system: AsciiTabSystem): List<Bar> {
        val width = system.stringLines.maxOf { it.length }

        /** Counts the strings with one of these characters in a column. */
        fun stringsWith(characters: String, column: Int) = system.stringLines.count { it.getOrNull(column)?.let(characters::contains) == true }
        val barColumns = (0 until width).filter { stringsWith("|", it) * 2 >= system.stringLines.size }
        if (barColumns.isEmpty()) return emptyList()
        return (listOf(-1) + barColumns + width).zipWithNext().mapNotNull { (startBar, endBar) ->
            var start = startBar + 1
            var end = endBar
            while (start < end && stringsWith(REPEAT_SIGNS, start) > 0) start++
            while (end > start && stringsWith(REPEAT_SIGNS, end - 1) > 0) end--
            val marks = system.noteColumns.map { BarMark(it, isNote = true) } + system.deadColumns.map { BarMark(it, isNote = false) }
            val barMarks = marks.filter { it.column in start until end }.map { it.copy(column = it.column - start) }.sortedBy { it.column }
            Bar(end - start, barMarks).takeIf { it.width >= NARROWEST_BAR }
        }
    }

    /**
     * @param system System that does not tell its rhythm. Type: AsciiTabSystem
     * @return One beat per note. Type: SystemTiming
     */
    private fun oneBeatEach(system: AsciiTabSystem): SystemTiming {
        val noteCount = system.noteColumns.size
        return SystemTiming(List(noteCount) { Mark(it.toDouble(), isNote = true) }, noteCount.toDouble(), LONGEST_GUESSED_NOTE_BEATS, isGuess = true)
    }

    /**
     * @param marks Marks in any order. Type: List<Mark>
     * @param totalBeats Length of the system. Type: Double
     * @param isGuess Whether the timing is a guess. Type: Boolean
     * @return The timing, or null if two marks land on the same moment. Type: SystemTiming?
     */
    private fun timingOrNull(marks: List<Mark>, totalBeats: Double, isGuess: Boolean): SystemTiming? {
        val sortedMarks = marks.sortedBy { it.beat }
        if (sortedMarks.zipWithNext().any { (earlier, later) -> earlier.beat >= later.beat }) return null
        return SystemTiming(sortedMarks, totalBeats, LONGEST_GUESSED_NOTE_BEATS, isGuess)
    }

    /**
     * Joins the systems: each note lasts until the next mark, but not
     * longer than its system allows, and what is left over is silence.
     *
     * @param timings Timing of each system, in order. Type: List<SystemTiming>
     * @param beatsPerBar Beats in a bar. Type: Int
     * @return The rhythm of the whole tab. Type: LessonRhythm
     */
    private fun rhythmOf(timings: List<SystemTiming>, beatsPerBar: Int): LessonRhythm {
        val systemStarts = timings.runningFold(0.0) { start, timing -> start + timing.totalBeats }
        val marks = timings.flatMapIndexed { index, timing -> timing.marks.map { it.copy(beat = it.beat + systemStarts[index]) to timing.longestNoteBeats } }
        val noteBeats = mutableListOf<Double>()
        val restBeatsBefore = mutableListOf<Double>()
        var silentFrom = 0.0
        marks.forEachIndexed { index, (mark, longestNoteBeats) ->
            if (!mark.isNote) return@forEachIndexed
            val nextBeat = marks.getOrNull(index + 1)?.first?.beat ?: systemStarts.last()
            val silence = mark.beat - silentFrom
            restBeatsBefore += if (noteBeats.isEmpty()) silence % beatsPerBar else silence.coerceAtMost(LONGEST_REST_BEATS)
            noteBeats += (nextBeat - mark.beat).coerceAtMost(longestNoteBeats)
            silentFrom = mark.beat + noteBeats.last()
        }
        val restBeatsAtEnd = (systemStarts.last() - silentFrom).coerceIn(0.0, LONGEST_REST_BEATS)
        return LessonRhythm(noteBeats, restBeatsBefore, restBeatsAtEnd, isGuess = timings.any { it.isGuess })
    }

    /**
     * @param line A line of text. Type: String
     * @return Its note lengths with their columns, or null if it is anything else. Type: List<Token>?
     */
    private fun letterTokens(line: String): List<Token>? {
        val words = WORD.findAll(line.replace('|', ' ')).toList()
        if (words.size < 2 || words.any { !LENGTH_LETTER.matches(it.value) }) return null
        return words.map { word ->
            val beats = LETTER_BEATS.getValue(word.value.first())
            Token(word.range.first, if (word.value.endsWith('.')) beats * DOTTED else beats)
        }
    }

    /**
     * @param line A line of text. Type: String
     * @return Its counted moments, in beats from the first bar, or null if it is not a count. Type: List<Token>?
     */
    private fun countTokens(line: String): List<Token>? {
        val columns = line.indices.filter { !line[it].isWhitespace() && line[it] != '|' }
        val digits = columns.map { line[it] }.filter(Char::isDigit).map(Char::digitToInt)
        val isCount = columns.all { line[it].isDigit() || line[it] in COUNT_OFFSETS } &&
            columns.firstOrNull()?.let { line[it].isDigit() } == true && digits.max() >= 2 &&
            digits.zipWithNext().all { (previous, next) -> next == previous + 1 || next == 1 }
        if (!isCount) return null
        val beatsPerBar = digits.max()
        var bar = 0
        var countedBeat = 0
        return columns.mapIndexed { index, column ->
            val character = line[column]
            if (character.isDigit()) {
                if (index > 0 && character == '1') bar++
                countedBeat = bar * beatsPerBar + character.digitToInt() - 1
            }
            Token(column, countedBeat + (COUNT_OFFSETS[character] ?: 0.0))
        }
    }

    /** A written length or counted moment: its column, and its length or time in beats. */
    private data class Token(val column: Int, val beats: Double)

    /** Something that happens at a beat: a note starts, or the sound stops. */
    private data class Mark(val beat: Double, val isNote: Boolean)

    /** A [Mark] still measured in columns from the start of its bar. */
    private data class BarMark(val column: Int, val isNote: Boolean)

    /** The space between two bar lines, in columns, with what is in it. */
    private data class Bar(val width: Int, val marks: List<BarMark>)

    /** A bar placed on its beats, and how badly it fits them. */
    private data class BarFit(val marks: List<Mark>, val cost: Double)

    /** When everything in a system happens, in beats from its start. */
    private data class SystemTiming(val marks: List<Mark>, val totalBeats: Double, val longestNoteBeats: Double, val isGuess: Boolean)

    private companion object {
        val WORD = Regex("\\S+")
        val LENGTH_LETTER = Regex("[WHQES]\\.?")
        val LETTER_BEATS = mapOf('W' to 4.0, 'H' to 2.0, 'Q' to 1.0, 'E' to 0.5, 'S' to 0.25)
        const val DOTTED = 1.5
        val COUNT_OFFSETS = mapOf('e' to 0.25, '+' to 0.5, '&' to 0.5, 'a' to 0.75)

        /** Rhythm lines are often a column or two off the notes they belong to. */
        val COLUMN_SHIFTS = listOf(0, 1, -1, 2, -2)
        const val REPEAT_SIGNS = ":*"
        const val NARROWEST_BAR = 2
        const val WIDEST_PADDING = 2
        const val WIDEST_LONE_BAR = 40
        const val MOST_NOTES_IN_A_BAR = 16
        const val RESIZED_BAR_COST = 0.05

        /** A plucked note fades; a longer empty stretch in a tab is usually silence. */
        const val LONGEST_GUESSED_NOTE_BEATS = 2.0
        const val LONGEST_REST_BEATS = 8.0
    }
}
