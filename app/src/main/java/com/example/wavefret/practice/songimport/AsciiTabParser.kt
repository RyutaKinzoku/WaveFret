package com.example.wavefret.practice.songimport

import com.example.wavefret.common.music.BassTuning
import com.example.wavefret.practice.LessonRhythm
import com.example.wavefret.practice.TabNote

/**
 * Reads the ASCII bass tabs commonly shared online:
 *
 * ```
 * G|-------------|
 * D|-------------|
 * A|-----0--2--3-|
 * E|--3----------|
 * ```
 *
 * A "system" is one line per string of the tuning, consecutively. Notes
 * are read left to right by column; notes in the same column are ordered
 * low string first. Any text between systems (titles, lyrics, chord
 * names) is ignored, and technique marks (h, p, /, ~ …) are skipped, so
 * only the fretted notes remain. Tabs copied from websites, PDFs or
 * photos are tolerated: typographic dashes, missing string names, dead
 * or ghost note letters, repeat counts after the last bar and 5-string
 * systems (the low B line is dropped). ASCII tab has no standard way to
 * write rhythm; [AsciiTabRhythmReader] finds what it can.
 *
 * @property tuning Tuning whose string names and count the tab uses. Type: BassTuning
 * @property rhythmReader Finds the rhythm of the tab. Type: AsciiTabRhythmReader
 */
class AsciiTabParser(
    val tuning: BassTuning,
    private val rhythmReader: AsciiTabRhythmReader = AsciiTabRhythmReader()
) {

    /**
     * Reads the tab as a bass line, chords included, with its rhythm if the
     * tab tells it.
     *
     * @param asciiTabText Full pasted tab text. Type: String
     * @return The notes and their rhythm. Type: ParsedTab
     * @throws IllegalArgumentException If no tab system or no notes are found.
     */
    fun parse(asciiTabText: String): ParsedTab {
        val lines = asciiTabText.lines().map(::normalizedLine)
        val systems = readSystems(lines).filter { it.notes.isNotEmpty() }
        val beatsPerBar = lines.firstNotNullOfOrNull(::beatsPerBarIn) ?: DEFAULT_BEATS_PER_BAR
        return ParsedTab(
            notes = systems.flatMap { system -> system.notes.groupBy { it.column }.values.map { stack -> chordOf(stack.map { it.tabNote }) } },
            rhythm = rhythmReader.read(systems, beatsPerBar)
        )
    }

    /**
     * @param tones Notes written one above the other. Type: List<TabNote>
     * @return Them as one note to pluck. Type: TabNote
     */
    private fun chordOf(tones: List<TabNote>): TabNote {
        val lowestFirst = tones.distinctBy { it.stringIndex }.sortedBy { it.stringIndex }
        return lowestFirst.first().copy(chordTones = lowestFirst.drop(1))
    }

    /**
     * @param asciiTabText Full pasted tab text. Type: String
     * @return Every note in the tab, in playing order. Type: List<TabNote>
     * @throws IllegalArgumentException If no tab system or no notes are found.
     */
    fun parseNotes(asciiTabText: String): List<TabNote> {
        return readSystems(asciiTabText.lines().map(::normalizedLine)).flatMap { system -> system.notes.map { it.tabNote } }
    }

    /**
     * @param lines All lines of the text, normalized. Type: List<String>
     * @return Every system with its notes and the text next to it. Type: List<AsciiTabSystem>
     * @throws IllegalArgumentException If no tab system or no notes are found.
     */
    private fun readSystems(lines: List<String>): List<AsciiTabSystem> {
        val tabSystems = findTabSystems(lines)
        require(tabSystems.isNotEmpty()) { "No ${tuning.strings.size}-line tab system found" }
        val systems = tabSystems.map { systemLines ->
            AsciiTabSystem(
                stringLines = systemLines.map { it.content },
                firstColumn = systemLines.first().contentColumn,
                notes = notesInSystem(systemLines),
                surroundingLines = surroundingLineIndices(systemLines, lines).map { lines[it] }
            )
        }
        require(systems.any { it.notes.isNotEmpty() }) { "The tab contains no fretted notes" }
        return systems
    }

    /**
     * @param systemLines Lines of one system. Type: List<TabLine>
     * @param lines All lines of the text. Type: List<String>
     * @return Indices of the lines close enough to hold its rhythm, nearest above first. Type: List<Int>
     */
    private fun surroundingLineIndices(systemLines: List<TabLine>, lines: List<String>): List<Int> {
        val first = systemLines.first().lineIndex
        val last = systemLines.last().lastLineIndex
        return ((first - 1 downTo first - RHYTHM_LINE_REACH) + (last + 1..last + RHYTHM_LINE_REACH)).filter { it in lines.indices }
    }

    /**
     * Cuts the tab out of a longer text, such as everything on a web page:
     * from the first line of the first system to the last line of the last
     * system, keeping section names and blank lines in between, and any
     * rhythm written just above or below.
     *
     * @param text Text that may contain a tab. Type: String
     * @return The tab part of the text, or null if it has no tab system. Type: String?
     */
    fun extractTab(text: String): String? {
        val lines = text.lines()
        val tabSystems = findTabSystems(lines.map(::normalizedLine))
        if (tabSystems.isEmpty()) return null
        val rhythmLineIndices = listOf(tabSystems.first(), tabSystems.last())
            .flatMap { surroundingLineIndices(it, lines) }
            .filter { rhythmReader.isRhythmLine(lines[it]) }
        val firstLineIndex = (rhythmLineIndices + tabSystems.first().first().lineIndex).min()
        val lastLineIndex = (rhythmLineIndices + tabSystems.last().last().lastLineIndex).max()
        return lines.subList(firstLineIndex, lastLineIndex + 1).joinToString("\n")
    }

    /**
     * Groups consecutive tab lines into systems of exactly one line per
     * string. A run of several systems written back to back is split; a
     * run with one or two extra lines (a 5- or 6-string tab) keeps its top
     * lines, which are the strings this tuning has.
     *
     * @param lines All lines of the pasted text, normalized. Type: List<String>
     * @return Each complete system, as parsed lines, top line first. Type: List<List<TabLine>>
     */
    private fun findTabSystems(lines: List<String>): List<List<TabLine>> {
        val stringCount = tuning.strings.size
        val runs = mutableListOf<List<TabLine>>()
        var currentRun = mutableListOf<TabLine>()
        for (sourceLine in joinWrappedLines(lines)) {
            val tabLine = parseTabLine(sourceLine)
            if (tabLine != null) {
                currentRun += tabLine
            } else if (currentRun.isNotEmpty()) {
                runs += currentRun
                currentRun = mutableListOf()
            }
        }
        if (currentRun.isNotEmpty()) runs += currentRun
        return runs.flatMap { run ->
            when {
                run.size % stringCount == 0 -> run.chunked(stringCount)
                run.size in stringCount + 1..stringCount + EXTRA_STRINGS_ALLOWED -> listOf(run.take(stringCount))
                else -> emptyList()
            }
        }
    }

    /**
     * Undoes the line wrapping of websites and PDFs: when a system of named
     * lines (G|, D|, A|, E|) is directly followed by the same number of
     * unnamed tab fragments, each fragment is the rest of the matching
     * line, so it is appended to it. Fragments may start with a fret number.
     *
     * @param lines All lines, normalized. Type: List<String>
     * @return The lines with wrapped parts joined back. Type: List<SourceLine>
     */
    private fun joinWrappedLines(lines: List<String>): List<SourceLine> {
        val stringCount = tuning.strings.size
        val joinedLines = mutableListOf<SourceLine>()
        var lineIndex = 0
        while (lineIndex < lines.size) {
            val namedEnd = lineIndex + stringCount
            val continuationEnd = namedEnd + stringCount
            val isWrappedSystem = continuationEnd <= lines.size &&
                (lineIndex until namedEnd).all { NAMED_LINE_START.containsMatchIn(lines[it]) } &&
                (namedEnd until continuationEnd).all { WRAPPED_FRAGMENT.matches(lines[it]) }
            if (isWrappedSystem) {
                for (stringLine in 0 until stringCount) {
                    val continuationIndex = namedEnd + stringLine
                    joinedLines += SourceLine(
                        text = lines[lineIndex + stringLine].trimEnd() + lines[continuationIndex].trim(),
                        firstLineIndex = lineIndex + stringLine,
                        lastLineIndex = continuationIndex
                    )
                }
                lineIndex = continuationEnd
            } else {
                joinedLines += SourceLine(lines[lineIndex], lineIndex, lineIndex)
                lineIndex++
            }
        }
        return joinedLines
    }

    /**
     * @param sourceLine One normalized line of text, possibly joined from wrapped parts. Type: SourceLine
     * @return The line's string name and tab content, or null if it is not a tab line. Type: TabLine?
     */
    private fun parseTabLine(sourceLine: SourceLine): TabLine? {
        val lineMatch = TAB_LINE_PATTERN.matchEntire(sourceLine.text) ?: return null
        val content = withoutTextAfterLastBar(lineMatch.groupValues[2])
        val dashCount = content.count { it == '-' }
        val markCount = content.count { !it.isWhitespace() }
        if (dashCount < MINIMUM_DASHES || dashCount * DASH_SHARE_DIVISOR < markCount) return null
        return TabLine(
            stringName = lineMatch.groupValues[1],
            content = content,
            contentColumn = lineMatch.groups[2]!!.range.first,
            lineIndex = sourceLine.firstLineIndex,
            lastLineIndex = sourceLine.lastLineIndex
        )
    }

    /**
     * @param systemLines One line per string, top (highest) string first. Type: List<TabLine>
     * @return The system's notes ordered by column, then low string first. Type: List<PositionedNote>
     */
    private fun notesInSystem(systemLines: List<TabLine>): List<AsciiTabSystem.PositionedNote> {
        val positionedNotes = systemLines.flatMapIndexed { lineIndex, tabLine ->
            val stringIndex = stringIndexFor(tabLine.stringName, lineIndex)
            FRET_NUMBER_PATTERN.findAll(tabLine.content).map { fretMatch ->
                AsciiTabSystem.PositionedNote(column = fretMatch.range.first, TabNote(stringIndex, fretMatch.value.toInt()))
            }.toList()
        }
        return positionedNotes.sortedWith(compareBy({ it.column }, { it.tabNote.stringIndex }))
    }

    /**
     * Resolves a line's string by its name when that name is unique in the
     * tuning, otherwise by its position (top line = highest string).
     *
     * @param stringName Name written at the start of the line. Type: String
     * @param lineIndex Line's position in the system, 0 being the top. Type: Int
     * @return Zero-based string index, 0 being the lowest string. Type: Int
     */
    private fun stringIndexFor(stringName: String, lineIndex: Int): Int {
        val matchingIndices = tuning.strings.indices.filter { tuning.strings[it].name.equals(stringName, ignoreCase = true) }
        return matchingIndices.singleOrNull() ?: (tuning.strings.size - 1 - lineIndex)
    }

    /**
     * A tab read as a bass line.
     *
     * @property notes One note per moment, in playing order. Type: List<TabNote>
     * @property rhythm Their lengths and rests, or null if the tab does not tell. Type: LessonRhythm?
     */
    data class ParsedTab(val notes: List<TabNote>, val rhythm: LessonRhythm?)

    /**
     * One line of a tab system.
     *
     * @property stringName Name written before the line, or empty if none. Type: String
     * @property content The line's tab marks. Type: String
     * @property contentColumn Column of the text where the marks start. Type: Int
     * @property lineIndex The line's first position in the original text. Type: Int
     * @property lastLineIndex Its last position, further down when the line was wrapped. Type: Int
     */
    private data class TabLine(
        val stringName: String,
        val content: String,
        val contentColumn: Int,
        val lineIndex: Int,
        val lastLineIndex: Int
    )

    /**
     * A line of the original text, or a wrapped line joined back together.
     *
     * @property text The line's text. Type: String
     * @property firstLineIndex Where it starts in the original text. Type: Int
     * @property lastLineIndex Where it ends in the original text. Type: Int
     */
    private data class SourceLine(val text: String, val firstLineIndex: Int, val lastLineIndex: Int)

    private companion object {
        /** An optional string name, then tab content starting with a bar, colon or dash. */
        val TAB_LINE_PATTERN = Regex("^\\s*([A-Ga-g][#b]?)?\\s*([|:-].*)$")
        val FRET_NUMBER_PATTERN = Regex("\\d+")
        val NAMED_LINE_START = Regex("^\\s*[A-Ga-g][#b]?\\s*[|:-]")
        val WRAPPED_FRAGMENT = Regex("^\\s*[-0-9|hpbsrx~/\\\\.()^*<>=]*[-|][-0-9|hpbsrx~/\\\\.()^*<>=]*\\s*$")
        val DASH_LOOKALIKES = Regex("[\u2010-\u2015\u2212\uFE58\uFE63\uFF0D]")
        const val MINIMUM_DASHES = 3
        /** A tab line is at least one third dashes; text lines are not. */
        const val DASH_SHARE_DIVISOR = 3
        const val EXTRA_STRINGS_ALLOWED = 2
        const val RHYTHM_LINE_REACH = 2
        const val DEFAULT_BEATS_PER_BAR = 4

        /** A line that is only a time signature, such as "Time: 3/4". */
        val TIME_SIGNATURE = Regex("^\\s*(?:time(?: signature)?\\s*[:=]?\\s*)?([2-7])/4\\s*$", RegexOption.IGNORE_CASE)

        /**
         * @param line One line of text. Type: String
         * @return Beats in a bar if the line is a time signature, otherwise null. Type: Int?
         */
        fun beatsPerBarIn(line: String): Int? = TIME_SIGNATURE.matchEntire(line)?.groupValues?.get(1)?.toInt()

        /**
         * Undoes what websites, PDFs and word processors do to tabs: typographic
         * dashes, non-breaking spaces, tab characters and broken bars.
         *
         * @param line Raw line. Type: String
         * @return The line in plain ASCII tab form. Type: String
         */
        fun normalizedLine(line: String): String {
            return line
                .replace(DASH_LOOKALIKES, "-")
                .replace('\u00A0', ' ')
                .replace('\t', ' ')
                .replace('\u00A6', '|')
        }

        /**
         * Drops repeat counts and comments written after the closing bar, such as "x4".
         *
         * @param content Tab content of one line. Type: String
         * @return The content up to and including the last bar, if what follows has no dashes. Type: String
         */
        fun withoutTextAfterLastBar(content: String): String {
            val lastBarIndex = content.lastIndexOf('|')
            if (lastBarIndex < 0) return content
            val trailingText = content.substring(lastBarIndex + 1)
            return if ('-' in trailingText) content else content.substring(0, lastBarIndex + 1)
        }
    }
}
