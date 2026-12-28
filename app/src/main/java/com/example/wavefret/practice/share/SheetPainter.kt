package com.example.wavefret.practice.share

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.util.DisplayMetrics
import androidx.appcompat.view.ContextThemeWrapper
import androidx.core.graphics.withScale
import androidx.core.graphics.withTranslation
import com.example.wavefret.R
import com.example.wavefret.practice.Arrival
import com.example.wavefret.practice.ArrivalPainter
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.LessonTimeline
import com.example.wavefret.practice.StaffPainter
import com.example.wavefret.practice.StaffScore
import com.example.wavefret.practice.TabNoteStatus

/**
 * Paints a song as printed sheet music: the staff with its lengths and, under
 * it, the same notes as tab. [SheetLayout] says what goes on each line.
 *
 * @param context Context the words come from. Type: Context
 * @param song Song to print. Type: Exercise
 */
internal class SheetPainter(context: Context, private val song: Exercise) {

    private val staffPainter = StaffPainter(paperContext(context))
    private val arrivalPainter = ArrivalPainter()
    private val layout: SheetLayout
    private val staffHeight: Float
    private val lineHeight: Float
    private val linesOnFirstPage: Int
    private val linesPerPage: Int
    private val ink = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    private val paper = Paint().apply { color = Color.WHITE }
    private val thinLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.GRAY
        strokeWidth = THIN_LINE
    }
    private val details = context.getString(R.string.practice_exercise_tempo, song.tempoBpm) + "  ·  " + song.tuning.strings.joinToString(" ") { it.name }
    private val explanation = Arrival.entries.filter { arrival -> song.notes.indices.any { song.arrivalAt(it) == arrival } }
        .joinToString("   ·   ") { context.getString(if (it == Arrival.SLIDE) R.string.sheet_explains_slide else R.string.sheet_explains_hammer) }

    init {
        val score = StaffScore(song)
        staffHeight = (score.highestStep - score.lowestStep + 1) * HALF_SPACE
        staffPainter.fit(score, staffHeight, HALF_SPACE)
        layout = SheetLayout(
            song,
            firstLineWidth = (WIDTH - staffPainter.headerWidth(score)) / HALF_SPACE,
            lineWidth = (WIDTH - staffPainter.headerWidth(score, showsMeter = false)) / HALF_SPACE
        )
        lineHeight = staffHeight + STAFF_TO_TAB + STRING_SPACING * (song.tuning.strings.size - 1) + LINE_GAP
        val room = HEIGHT - FOOTER_HEIGHT
        linesPerPage = (room / lineHeight).toInt().coerceAtLeast(1)
        linesOnFirstPage = ((room - TITLE_HEIGHT) / lineHeight).toInt().coerceAtLeast(1)
    }

    /** Pages the song takes. Type: Int */
    val pageCount: Int = 1 + ((layout.lines.size - linesOnFirstPage).coerceAtLeast(0) + linesPerPage - 1) / linesPerPage

    /**
     * @param canvas A page of [PAGE_WIDTH] by [PAGE_HEIGHT]. Type: Canvas
     * @param page Which one, from 0. Type: Int
     * @return Unit
     */
    fun drawPage(canvas: Canvas, page: Int) = canvas.withScale(SCALE, SCALE) {
        withTranslation(MARGIN, MARGIN) {
            var top = 0f
            if (page == 0) {
                drawTitle(this)
                top = TITLE_HEIGHT
            }
            val first = if (page == 0) 0 else linesOnFirstPage + (page - 1) * linesPerPage
            val count = if (page == 0) linesOnFirstPage else linesPerPage
            for (lineIndex in first until minOf(first + count, layout.lines.size)) {
                withTranslation(0f, top) { drawLine(this, lineIndex) }
                top += lineHeight
            }
            write(this, explanation, 0f, HEIGHT, SMALL_TEXT, Paint.Align.LEFT)
            if (pageCount > 1) write(this, "${page + 1} / $pageCount", WIDTH, HEIGHT, SMALL_TEXT, Paint.Align.RIGHT)
        }
    }

    /**
     * @param canvas Canvas to draw on. Type: Canvas
     * @return Unit
     */
    private fun drawTitle(canvas: Canvas) {
        ink.textSize = TITLE_TEXT
        val title = TextUtils.ellipsize(song.title, ink, WIDTH, TextUtils.TruncateAt.END).toString()
        write(canvas, title, WIDTH / 2, TITLE_TEXT, TITLE_TEXT, Paint.Align.CENTER)
        write(canvas, details, WIDTH / 2, TITLE_TEXT + SMALL_TEXT * 1.8f, SMALL_TEXT, Paint.Align.CENTER)
    }

    /**
     * @param canvas Canvas to draw on. Type: Canvas
     * @param words What to write. Type: String
     * @param x Where it is aligned. Type: Float
     * @param baseline Bottom of its letters. Type: Float
     * @param size Its size. Type: Float
     * @param align How it is aligned. Type: Paint.Align
     * @return Unit
     */
    private fun write(canvas: Canvas, words: String, x: Float, baseline: Float, size: Float, align: Paint.Align) {
        ink.textSize = size
        ink.textAlign = align
        ink.typeface = Typeface.DEFAULT
        canvas.drawText(words, x, baseline, ink)
    }

    /**
     * @param stringIndex A string, 0 being the lowest. Type: Int
     * @return Its height on the line of music. Type: Float
     */
    private fun stringY(stringIndex: Int): Float = staffHeight + STAFF_TO_TAB + (song.tuning.strings.lastIndex - stringIndex) * STRING_SPACING

    /**
     * Draws one line: staff, tab and everything on them.
     *
     * @param canvas Canvas whose top is the line's. Type: Canvas
     * @param lineIndex Which line. Type: Int
     * @return Unit
     */
    private fun drawLine(canvas: Canvas, lineIndex: Int) {
        val score = layout.score
        val showsMeter = lineIndex == 0
        val header = staffPainter.headerWidth(score, showsMeter)
        val line = layout.lines[lineIndex]
        val isLast = lineIndex == layout.lines.lastIndex
        val end = if (isLast) header + line.last().right * HALF_SPACE else WIDTH
        staffPainter.drawStaff(canvas, score, end, showsMeter)
        song.tuning.strings.forEachIndexed { index, string ->
            canvas.drawLine(STRING_NAME_WIDTH, stringY(index), end, stringY(index), thinLine)
            write(canvas, string.name, 0f, stringY(index) + SMALL_TEXT * CENTERED, SMALL_TEXT, Paint.Align.LEFT)
        }
        line.first().piece.barNumber?.let { staffPainter.drawBarNumber(canvas, HALF_SPACE * 1.5f, it) }

        line.forEachIndexed { index, symbol ->
            val x = header + symbol.x * HALF_SPACE
            if (symbol.piece.startsBar && index > 0) drawBarLine(canvas, header + symbol.left * HALF_SPACE)
            when (val event = symbol.event) {
                is LessonTimeline.RestEvent -> staffPainter.drawRest(canvas, x, 0f, listOf(symbol.piece))
                is LessonTimeline.NoteEvent -> {
                    val beforeX = line.getOrNull(index - 1)?.let { header + it.x * HALF_SPACE }
                    drawNote(canvas, event, symbol, x, beforeX, end.takeIf { index == line.lastIndex })
                }
            }
        }
        drawBarLine(canvas, end)
        if (isLast) for (step in 1..3) drawBarLine(canvas, end - step * thinLine.strokeWidth)
    }

    /**
     * @param canvas Canvas to draw on. Type: Canvas
     * @param x Where. Type: Float
     * @return Unit
     */
    private fun drawBarLine(canvas: Canvas, x: Float) {
        staffPainter.drawBarLine(canvas, x, number = null)
        canvas.drawLine(x, stringY(song.tuning.strings.lastIndex), x, stringY(0), thinLine)
    }

    /**
     * @param canvas Canvas to draw on. Type: Canvas
     * @param event The note. Type: LessonTimeline.NoteEvent
     * @param symbol Which of its symbols. Type: SheetLayout.Symbol
     * @param x Middle of the symbol. Type: Float
     * @param beforeX Middle of the symbol before, or null at the start of a line. Type: Float?
     * @param lineEnd Where the line ends if this is its last symbol, or null. Type: Float?
     * @return Unit
     */
    private fun drawNote(canvas: Canvas, event: LessonTimeline.NoteEvent, symbol: SheetLayout.Symbol, x: Float, beforeX: Float?, lineEnd: Float?) {
        val score = layout.score
        val shown = score.shownHeads[event.noteIndex]
        val isHeldOver = symbol.pieceIndex > 0
        val heads = if (isHeldOver) shown.map { it.copy(accidental = null) } else shown
        staffPainter.drawNote(canvas, x, 0f, heads, listOf(symbol.piece), score.hasRhythm, TabNoteStatus.UPCOMING)
        // From the line above, only its end is seen
        val cameFrom = beforeX ?: (x - HALF_SPACE * SHORT_REACH)
        val isHeldPastTheLine = lineEnd != null && symbol.pieceIndex < score.pieces[event.slot].lastIndex
        if (isHeldPastTheLine) staffPainter.drawTie(canvas, x, requireNotNull(lineEnd), heads)
        if (isHeldOver) {
            staffPainter.drawTie(canvas, cameFrom, x, heads)
            return
        }

        val frets = song.notes[event.noteIndex].allTones
        ink.textSize = FRET_TEXT
        ink.textAlign = Paint.Align.CENTER
        ink.typeface = Typeface.DEFAULT_BOLD
        for (tone in frets) {
            val halfWidth = ink.measureText(tone.fret.toString()) / 2 + 2
            canvas.drawRect(x - halfWidth, stringY(tone.stringIndex) - 2, x + halfWidth, stringY(tone.stringIndex) + 2, paper)
            canvas.drawText(tone.fret.toString(), x, stringY(tone.stringIndex) + FRET_TEXT * CENTERED, ink)
        }
        val arrival = song.arrivalAt(event.noteIndex) ?: return
        val isUp = score.isHigherThanBefore(event.noteIndex)
        staffPainter.drawArrival(canvas, score, event.noteIndex, cameFrom, x, arrival)
        for (tone in frets) {
            val y = stringY(tone.stringIndex)
            val lean = if (arrival == Arrival.SLIDE) HALF_SPACE * (if (isUp) -0.7f else 0.7f) else 0f
            val lift = if (arrival == Arrival.HAMMER) FRET_TEXT / 2 else 0f
            val beside = if (arrival == Arrival.SLIDE) FRET_TEXT * 0.8f else FRET_TEXT * 0.3f
            arrivalPainter.draw(canvas, arrival, isUp, ArrivalPainter.Span(cameFrom + beside, y - lean - lift, x - beside, y + lean - lift), HALF_SPACE * 0.7f, Color.BLACK, null)
        }
    }

    companion object {
        /** As wide as A4 and as tall as Letter, so it prints whole on both; in points. Type: Int */
        const val PAGE_WIDTH = 595

        /** See [PAGE_WIDTH]. Type: Int */
        const val PAGE_HEIGHT = 792

        /** Everything is drawn larger and scaled down, because the screen's painters think in dp. */
        private const val SCALE = 0.36f
        private const val MARGIN = 110f
        private const val WIDTH = PAGE_WIDTH / SCALE - 2 * MARGIN
        private const val HEIGHT = PAGE_HEIGHT / SCALE - 2 * MARGIN
        private const val HALF_SPACE = 9f
        private const val STRING_SPACING = 23f
        private const val STAFF_TO_TAB = 34f
        private const val LINE_GAP = 62f
        private const val TITLE_HEIGHT = 170f
        private const val FOOTER_HEIGHT = 40f
        private const val TITLE_TEXT = 62f
        private const val SMALL_TEXT = 26f
        private const val FRET_TEXT = 28f
        private const val STRING_NAME_WIDTH = 28f
        private const val THIN_LINE = 1.8f
        private const val SHORT_REACH = 5f

        /** How far below the middle letters stand, for their size. */
        private const val CENTERED = 0.36f

        /**
         * @param context Any context. Type: Context
         * @return The app's daytime colours, one pixel to a dp. Type: Context
         */
        private fun paperContext(context: Context): Context {
            val day = Configuration(context.resources.configuration).apply {
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_NO
                densityDpi = DisplayMetrics.DENSITY_DEFAULT
            }
            return ContextThemeWrapper(context.createConfigurationContext(day), R.style.Theme_WaveFret)
        }
    }
}
