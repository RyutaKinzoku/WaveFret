package com.example.wavefret.practice.songimport

import com.example.wavefret.practice.TabNote

/**
 * One system of an ASCII tab (a line per string) with the text around it,
 * where some people write its rhythm.
 *
 * @property stringLines Tab marks of each line, top line first. Type: List<String>
 * @property firstColumn Column of the original text where the marks start. Type: Int
 * @property notes Its notes by column, low string first. Type: List<PositionedNote>
 * @property surroundingLines Lines of text just above and below. Type: List<String>
 */
data class AsciiTabSystem(
    val stringLines: List<String>,
    val firstColumn: Int,
    val notes: List<PositionedNote>,
    val surroundingLines: List<String>
) {
    /** Columns where a note starts, in order. Type: List<Int> */
    val noteColumns: List<Int> = notes.map { it.column }.distinct()

    /** Columns where the string is stopped without a pitch (x), in order. Type: List<Int> */
    val deadColumns: List<Int> = stringLines
        .flatMap { line -> line.indices.filter { line[it] == 'x' || line[it] == 'X' } }
        .distinct().sorted() - noteColumns.toSet()

    /**
     * @property column Column of the fret number's first digit. Type: Int
     * @property tabNote The note itself. Type: TabNote
     */
    data class PositionedNote(val column: Int, val tabNote: TabNote)
}
