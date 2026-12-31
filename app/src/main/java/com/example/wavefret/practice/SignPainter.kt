package com.example.wavefret.practice

import android.graphics.Canvas
import android.graphics.Paint
import android.text.TextPaint
import android.text.TextUtils

/**
 * Paints what is written around the notes: tempo and chord names in a row
 * above, how to play the notes in the row below it, fingers and words
 * underneath, and repeat signs. Rows nobody needs take no room.
 *
 * @property textSize Size of the letters, in px. Type: Float
 * @property color Colour of everything. Type: Int
 * @property showsDead Whether dead notes are named too, where their own symbol doesn't show it. Type: Boolean
 */
internal class SignPainter(private val textSize: Float, private val color: Int, private val showsDead: Boolean = false) {

    /** The rows, from the top. */
    private enum class Row(val isBelow: Boolean = false) { NAMES, MARKS, FINGERS(isBelow = true), WORDS(isBelow = true) }

    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = this@SignPainter.color }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = this@SignPainter.color }
    private val rowHeight = textSize * ROW_HEIGHT
    private var textsByRow: Map<Row, List<String?>> = emptyMap()

    /** For each note of a row, the next one with something in it. */
    private var nextByRow: Map<Row, List<Int?>> = emptyMap()

    /** Room needed above the notes, in px. Type: Float */
    var above = 0f
        private set

    /** Room needed below them, in px. Type: Float */
    var below = 0f
        private set

    /**
     * @param lesson Song to paint the signs of. Type: Exercise
     * @param fingers Finger to write under each note, or null for none; empty to write none at all. Type: List<Int?>
     * @return Unit
     */
    fun prepare(lesson: Exercise, fingers: List<Int?> = emptyList()) {
        textsByRow = Row.entries.associateWith { row ->
            if (row == Row.FINGERS) fingers.map { it?.toString() } else lesson.notes.map { textOf(row, it) }
        }.filterValues { texts -> texts.any { it != null } }
        nextByRow = textsByRow.mapValues { (_, texts) ->
            var next: Int? = null
            texts.indices.reversed().map { index -> next.also { if (texts[index] != null) next = index } }.reversed()
        }
        above = rowHeight * textsByRow.keys.count { !it.isBelow }
        below = rowHeight * textsByRow.keys.count { it.isBelow }
    }

    /**
     * @param row A row. Type: Row
     * @param note A note. Type: TabNote
     * @return What it says there, or null. Type: String?
     */
    private fun textOf(row: Row, note: TabNote): String? = when (row) {
        Row.NAMES -> listOfNotNull(note.notation.tempoBpm?.let { "♩=$it" }, note.notation.chordName).joinToString("  ")
        Row.MARKS -> note.marks.filter { showsDead || it != NoteMark.DEAD }.sorted().joinToString(" ") { it.symbol }
        Row.WORDS -> note.notation.lyric.orEmpty()
        Row.FINGERS -> ""
    }.ifEmpty { null }

    /**
     * @param noteIndex A note. Type: Int
     * @return Room what is written on it needs to the next note, in px. Type: Float
     */
    fun widthOf(noteIndex: Int): Float = Row.entries.maxOf { row ->
        text.textSize = textSize
        text.isFakeBoldText = row != Row.WORDS
        textsByRow[row]?.get(noteIndex)?.let { text.measureText(it) + textSize * GAP } ?: 0f
    }

    /**
     * @param canvas Canvas to draw on. Type: Canvas
     * @param noteIndex A note. Type: Int
     * @param xOf Middle of a note, or null if it isn't on this line. Type: (Int) -> Float?
     * @param right Where the line ends, in px. Type: Float
     * @param top Top of the room above. Type: Float
     * @param bottom Bottom of the room below. Type: Float
     * @return Unit
     */
    fun drawSigns(canvas: Canvas, noteIndex: Int, xOf: (Int) -> Float?, right: Float, top: Float, bottom: Float) {
        val x = xOf(noteIndex) ?: return
        textsByRow.keys.forEachIndexed { rowIndex, row ->
            val words = textsByRow.getValue(row)[noteIndex] ?: return@forEachIndexed
            val left = x - textSize * START
            val limit = nextByRow.getValue(row)[noteIndex]?.let(xOf)?.let { it - textSize * (START + GAP) } ?: maxOf(right, left + textSize * LEAST_WIDTH)
            val room = maxOf(limit - left, textSize)
            text.textSize = textSize
            text.isFakeBoldText = row != Row.WORDS
            // A little smaller is easier to read than cut off
            text.textSize = textSize * (room / text.measureText(words)).coerceIn(SMALLEST_SHARE, 1f)
            val baseline = if (row.isBelow) bottom - rowHeight * (textsByRow.size - 1 - rowIndex + BELOW_BASELINE) else top + rowHeight * (rowIndex + 1 - BELOW_BASELINE)
            canvas.drawText(TextUtils.ellipsize(words, text, room, TextUtils.TruncateAt.END).toString(), left, baseline, text)
        }
    }

    /**
     * @param canvas Canvas to draw on. Type: Canvas
     * @param sign The sign. Type: RepeatSign
     * @param x The bar line it stands at. Type: Float
     * @param top Highest line. Type: Float
     * @param bottom Lowest line. Type: Float
     * @param unit Size of its parts, in px. Type: Float
     * @return Unit
     */
    fun drawRepeat(canvas: Canvas, sign: RepeatSign, x: Float, top: Float, bottom: Float, unit: Float) {
        val inward = if (sign.isStart) 1 else -1
        line.strokeWidth = unit * THICK
        canvas.drawLine(x, top, x, bottom, line)
        line.strokeWidth = unit * THIN
        canvas.drawLine(x + inward * unit, top, x + inward * unit, bottom, line)
        val middle = (top + bottom) / 2
        for (side in listOf(-1, 1)) canvas.drawCircle(x + inward * unit * DOTS_AT, middle + side * (bottom - top) / DOTS_APART, unit * DOT, line)
        val times = sign.times?.takeIf { it > 2 } ?: return
        text.textSize = textSize
        text.isFakeBoldText = true
        val words = "×$times"
        canvas.drawText(words, x - unit * 2 - text.measureText(words), top - unit * 2, text)
    }

    private companion object {
        const val ROW_HEIGHT = 1.35f
        const val BELOW_BASELINE = 0.28f
        const val START = 0.4f
        const val GAP = 0.4f
        const val LEAST_WIDTH = 6f
        const val SMALLEST_SHARE = 0.7f
        const val THICK = 0.8f
        const val THIN = 0.3f
        const val DOTS_AT = 2f
        const val DOTS_APART = 8f
        const val DOT = 0.45f
    }
}
