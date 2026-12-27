package com.example.wavefret.practice

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import androidx.core.graphics.withRotation
import com.google.android.material.color.MaterialColors
import com.google.android.material.R as MaterialR

/**
 * Paints the bass-clef staff and its symbols; [StaffScore] says what to
 * write and [TabStaffView] where each slot is.
 *
 * All sizes follow [halfSpace], the distance from a line to the space above it.
 *
 * @param context Themed context the colours come from. Type: Context
 */
internal class StaffPainter(context: Context) {

    private val inkColor = MaterialColors.getColor(context, MaterialR.attr.colorOnSurface, 0)
    private val quietColor = MaterialColors.getColor(context, MaterialR.attr.colorOnSurfaceVariant, 0)
    private val lineColor = MaterialColors.getColor(context, MaterialR.attr.colorOutline, 0)
    private val haloColor = MaterialColors.getColor(context, MaterialR.attr.colorPrimaryContainer, 0)
    private val statusColors = mapOf(
        TabNoteStatus.HIT to MaterialColors.getColor(context, MaterialR.attr.colorSecondary, 0),
        TabNoteStatus.MISSED to MaterialColors.getColor(context, androidx.appcompat.R.attr.colorError, 0),
        TabNoteStatus.CURRENT to MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary, 0),
        TabNoteStatus.UPCOMING to inkColor
    )
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val path = Path()
    private val restPainter = RestPainter(context)

    /** Distance from a line to the space next to it, in px. Type: Float */
    var halfSpace = 0f
        private set
    private var bottomLineY = 0f

    /**
     * @param score What will be written. Type: StaffScore
     * @param height Room for it, in px. Type: Float
     * @param largestHalfSpace Size beyond which notes only take up room, in px. Type: Float
     * @return Unit
     */
    fun fit(score: StaffScore, height: Float, largestHalfSpace: Float) {
        val steps = score.highestStep - score.lowestStep + 1
        halfSpace = minOf(largestHalfSpace, height / steps)
        bottomLineY = height / 2 + (score.highestStep + score.lowestStep) * halfSpace / 2
    }

    /**
     * Sizes one symbol drawn without a staff.
     *
     * @param newHalfSpace Half the distance between two lines, in px. Type: Float
     * @param middleY Where the middle of the staff would be, in px. Type: Float
     * @return Unit
     */
    fun sizeTo(newHalfSpace: Float, middleY: Float) {
        halfSpace = newHalfSpace
        bottomLineY = middleY + TOP_LINE_STEP / 2f * newHalfSpace
    }

    /**
     * Draws the piece of line that tells a whole rest, which hangs, from a half rest, which sits.
     *
     * @param canvas Canvas to draw on. Type: Canvas
     * @param x Centre, in px. Type: Float
     * @param value The rest's length. Type: NoteValue
     * @return Unit
     */
    fun drawRestLine(canvas: Canvas, x: Float, value: NoteValue) {
        if (value != NoteValue.WHOLE && value != NoteValue.HALF) return
        val y = yOf(if (value == NoteValue.WHOLE) TOP_LINE_STEP / 2f + 2 else TOP_LINE_STEP / 2f)
        stroke.color = quietColor
        stroke.strokeWidth = halfSpace * STEM_WIDTH
        canvas.drawLine(x - halfSpace * LEDGER_HALF_WIDTH, y, x + halfSpace * LEDGER_HALF_WIDTH, y, stroke)
    }

    /**
     * @param step Lines and spaces above the bottom line. Type: Float
     * @return Its height on the view, in px. Type: Float
     */
    fun yOf(step: Float): Float = bottomLineY - step * halfSpace

    /**
     * @param y A height on the view, in px. Type: Float
     * @return The nearest line or space, in steps above the bottom line. Type: Int
     */
    fun stepAt(y: Float): Int = Math.round((bottomLineY - y) / halfSpace)

    /**
     * @param score What will be written. Type: StaffScore
     * @return Room the clef and the time signature take on the left, in px. Type: Float
     */
    fun headerWidth(score: StaffScore): Float = halfSpace * (if (score.beatsPerBar == null) CLEF_WIDTH else CLEF_WIDTH + METER_WIDTH)

    /**
     * @param score What will be written. Type: StaffScore
     * @return Room each slot needs so that tied symbols don't touch, in px. Type: Float
     */
    fun slotWidth(score: StaffScore): Float = halfSpace * PIECE_SPACING / PIECES_SHARE * score.pieces.maxOf { it.size }.coerceAtMost(MOST_PIECES_WITH_ROOM)

    /**
     * Draws the five lines, the clef and the time signature.
     *
     * @param canvas Canvas to draw on. Type: Canvas
     * @param score What is written. Type: StaffScore
     * @param width Width of the view, in px. Type: Float
     * @return Unit
     */
    fun drawStaff(canvas: Canvas, score: StaffScore, width: Float) {
        stroke.color = lineColor
        stroke.strokeWidth = halfSpace * LINE_WIDTH
        for (line in 0..TOP_LINE_STEP step 2) canvas.drawLine(0f, yOf(line.toFloat()), width, yOf(line.toFloat()), stroke)

        val left = halfSpace * CLEF_LEFT
        val right = left + halfSpace * CLEF_CURVE_WIDTH
        fill.color = inkColor
        stroke.color = inkColor
        stroke.strokeWidth = halfSpace * CLEF_STROKE
        canvas.drawCircle(left + halfSpace * DOT_RADIUS, yOf(F_LINE_STEP), halfSpace * CLEF_HEAD_RADIUS, fill)
        path.reset()
        path.moveTo(left, yOf(F_LINE_STEP))
        path.cubicTo(left, yOf(8.6f), right, yOf(8.6f), right, yOf(5.4f))
        path.cubicTo(right, yOf(3f), left + halfSpace * 1.6f, yOf(1.6f), left - halfSpace * 0.4f, yOf(0.8f))
        canvas.drawPath(path, stroke)
        for (step in listOf(F_LINE_STEP + 1, F_LINE_STEP - 1)) canvas.drawCircle(right + halfSpace * 1.1f, yOf(step), halfSpace * DOT_RADIUS, fill)

        val beatsPerBar = score.beatsPerBar ?: return
        text.color = inkColor
        text.textSize = halfSpace * METER_TEXT_SIZE
        val x = halfSpace * (CLEF_WIDTH + METER_WIDTH / 2 - 1)
        for ((number, step) in listOf(beatsPerBar to 6f, score.beatUnit to 2f)) {
            canvas.drawText(number.toString(), x, yOf(step) - (text.ascent() + text.descent()) / 2, text)
        }
    }

    /**
     * @param canvas Canvas to draw on. Type: Canvas
     * @param x Where the bar begins, in px. Type: Float
     * @return Unit
     */
    fun drawBarLine(canvas: Canvas, x: Float) {
        stroke.color = quietColor
        stroke.strokeWidth = halfSpace * STEM_WIDTH
        canvas.drawLine(x, yOf(0f), x, yOf(TOP_LINE_STEP.toFloat()), stroke)
    }

    /**
     * Draws a note or chord, its symbols tied together if it takes several.
     *
     * @param canvas Canvas to draw on. Type: Canvas
     * @param centerX Middle of its slot, in px. Type: Float
     * @param slotWidth Room it may take, in px. Type: Float
     * @param heads The notes in it, lowest first. Type: List<StaffPitch>
     * @param pieces Its lengths. Type: List<StaffScore.Piece>
     * @param hasRhythm Whether to show lengths at all. Type: Boolean
     * @param status Decides its colour. Type: TabNoteStatus
     * @return Unit
     */
    fun drawNote(
        canvas: Canvas, centerX: Float, slotWidth: Float, heads: List<StaffPitch>, pieces: List<StaffScore.Piece>, hasRhythm: Boolean, status: TabNoteStatus
    ) {
        val color = statusColors.getValue(status)
        val spacing = minOf(halfSpace * PIECE_SPACING, slotWidth * PIECES_SHARE / pieces.size)
        val firstX = centerX - spacing * (pieces.size - 1) / 2
        if (status == TabNoteStatus.CURRENT) {
            fill.color = haloColor
            for (head in heads) canvas.drawCircle(firstX, yOf(head.step.toFloat()), halfSpace * HALO_RADIUS, fill)
        }
        pieces.forEachIndexed { index, piece ->
            val x = firstX + spacing * index
            if (piece.startsBar && index > 0) drawBarLine(canvas, x - spacing / 2)
            if (index > 0) drawTie(canvas, x - spacing, x, heads, color)
            drawHeads(canvas, x, heads, piece.symbol, color, showsAccidentals = index == 0)
            if (hasRhythm && piece.symbol.value != NoteValue.WHOLE) drawStem(canvas, x, heads, piece.symbol, color)
        }
    }

    /**
     * @param canvas Canvas to draw on. Type: Canvas
     * @param centerX Middle of its slot, in px. Type: Float
     * @param slotWidth Room it may take, in px. Type: Float
     * @param pieces The rest's lengths. Type: List<StaffScore.Piece>
     * @return Unit
     */
    fun drawRest(canvas: Canvas, centerX: Float, slotWidth: Float, pieces: List<StaffScore.Piece>) {
        val spacing = minOf(halfSpace * PIECE_SPACING, slotWidth * PIECES_SHARE / pieces.size)
        pieces.forEachIndexed { index, piece ->
            val x = centerX + spacing * (index - (pieces.size - 1) / 2f)
            if (piece.startsBar && index > 0) drawBarLine(canvas, x - spacing / 2)
            // A whole rest hangs from the line above the middle one
            val y = yOf(TOP_LINE_STEP / 2f) - if (piece.symbol.value == NoteValue.WHOLE) halfSpace else 0f
            restPainter.draw(canvas, x, y, halfSpace * 2, piece.symbol.value)
            fill.color = quietColor
            if (piece.symbol.isDotted) canvas.drawCircle(x + halfSpace * DOT_OFFSET, yOf(5f), halfSpace * DOT_RADIUS, fill)
            if (piece.symbol.isTriplet) drawTripletMark(canvas, x, yOf(HIGHEST_MARK_STEP), quietColor)
        }
    }

    /**
     * @param canvas Canvas to draw on. Type: Canvas
     * @param x Middle of the heads, in px. Type: Float
     * @param heads Notes to draw, lowest first. Type: List<StaffPitch>
     * @param symbol Their length. Type: NoteSymbol
     * @param color Their colour. Type: Int
     * @param showsAccidentals Whether to write their signs. Type: Boolean
     * @return Unit
     */
    private fun drawHeads(canvas: Canvas, x: Float, heads: List<StaffPitch>, symbol: NoteSymbol, color: Int, showsAccidentals: Boolean) {
        drawLedgerLines(canvas, x, heads)
        val isHollow = symbol.value == NoteValue.WHOLE || symbol.value == NoteValue.HALF
        val paint = if (isHollow) stroke else fill
        text.color = color
        text.textSize = halfSpace * ACCIDENTAL_TEXT_SIZE
        heads.forEachIndexed { index, head ->
            val y = yOf(head.step.toFloat())
            // Notes a step apart would cover each other
            val isPushedAside = index > 0 && head.step - heads[index - 1].step == 1
            val headX = if (isPushedAside) x + halfSpace * HEAD_HALF_WIDTH * 2 else x
            paint.color = color
            stroke.strokeWidth = halfSpace * HOLLOW_STROKE
            canvas.withRotation(HEAD_TILT, headX, y) {
                drawOval(headX - halfSpace * HEAD_HALF_WIDTH, y - halfSpace * HEAD_HALF_HEIGHT, headX + halfSpace * HEAD_HALF_WIDTH, y + halfSpace * HEAD_HALF_HEIGHT, paint)
            }
            fill.color = color
            if (symbol.isDotted) canvas.drawCircle(headX + halfSpace * DOT_OFFSET, if (head.step % 2 == 0) y - halfSpace else y, halfSpace * DOT_RADIUS, fill)
            val accidental = head.accidental.takeIf { showsAccidentals } ?: return@forEachIndexed
            canvas.drawText(accidental.symbol, x - halfSpace * ACCIDENTAL_OFFSET, y - (text.ascent() + text.descent()) / 2, text)
        }
    }

    /**
     * @param canvas Canvas to draw on. Type: Canvas
     * @param x Middle of the heads, in px. Type: Float
     * @param heads Notes drawn there. Type: List<StaffPitch>
     * @return Unit
     */
    private fun drawLedgerLines(canvas: Canvas, x: Float, heads: List<StaffPitch>) {
        stroke.color = quietColor
        stroke.strokeWidth = halfSpace * STEM_WIDTH
        val reach = halfSpace * LEDGER_HALF_WIDTH
        for (step in (heads.first().step..-1).filter { it % 2 == 0 } + (TOP_LINE_STEP + 1..heads.last().step).filter { it % 2 == 0 }) {
            canvas.drawLine(x - reach, yOf(step.toFloat()), x + reach, yOf(step.toFloat()), stroke)
        }
    }

    /**
     * @param canvas Canvas to draw on. Type: Canvas
     * @param x Middle of the heads, in px. Type: Float
     * @param heads Notes the stem joins. Type: List<StaffPitch>
     * @param symbol Length, which decides the flags. Type: NoteSymbol
     * @param color Its colour. Type: Int
     * @return Unit
     */
    private fun drawStem(canvas: Canvas, x: Float, heads: List<StaffPitch>, symbol: NoteSymbol, color: Int) {
        val isUp = heads.first().step + heads.last().step < TOP_LINE_STEP
        val stemX = if (isUp) x + halfSpace * HEAD_HALF_WIDTH * STEM_INSET else x - halfSpace * HEAD_HALF_WIDTH * STEM_INSET
        val from = (if (isUp) heads.first() else heads.last()).step.toFloat()
        val reach = if (heads.size > 1) CHORD_STEM_STEPS else STEM_STEPS
        val to = if (isUp) heads.last().step + reach else heads.first().step - reach
        stroke.color = color
        stroke.strokeWidth = halfSpace * STEM_WIDTH
        canvas.drawLine(stemX, yOf(from), stemX, yOf(to), stroke)
        val flagCount = when (symbol.value) {
            NoteValue.EIGHTH -> 1
            NoteValue.SIXTEENTH -> 2
            else -> 0
        }
        val inward = if (isUp) -1 else 1
        repeat(flagCount) { flag ->
            val tip = to + inward * flag * FLAG_SPACING
            stroke.strokeWidth = halfSpace * FLAG_STROKE
            path.reset()
            path.moveTo(stemX, yOf(tip))
            path.quadTo(stemX + halfSpace * 0.4f, yOf(tip + inward * 1.4f), stemX + halfSpace * 1.5f, yOf(tip + inward * 2.8f))
            canvas.drawPath(path, stroke)
        }
        if (symbol.isTriplet) drawTripletMark(canvas, stemX, yOf(to + if (isUp) 1f else -1f), color)
    }

    /**
     * @param canvas Canvas to draw on. Type: Canvas
     * @param x Middle of the mark, in px. Type: Float
     * @param y Middle of the mark, in px. Type: Float
     * @param color Its colour. Type: Int
     * @return Unit
     */
    private fun drawTripletMark(canvas: Canvas, x: Float, y: Float, color: Int) {
        text.color = color
        text.textSize = halfSpace * TRIPLET_TEXT_SIZE
        canvas.drawText(TRIPLET_MARK, x, y - (text.ascent() + text.descent()) / 2, text)
    }

    /**
     * @param canvas Canvas to draw on. Type: Canvas
     * @param fromX Middle of the first head, in px. Type: Float
     * @param toX Middle of the second head, in px. Type: Float
     * @param heads Notes held over. Type: List<StaffPitch>
     * @param color Its colour. Type: Int
     * @return Unit
     */
    private fun drawTie(canvas: Canvas, fromX: Float, toX: Float, heads: List<StaffPitch>, color: Int) {
        stroke.color = color
        stroke.strokeWidth = halfSpace * STEM_WIDTH
        for (head in heads) {
            val side = if (head.step < TOP_LINE_STEP / 2) -1 else 1
            path.reset()
            path.moveTo(fromX, yOf(head.step + side * 1.4f))
            path.quadTo((fromX + toX) / 2, yOf(head.step + side * 2.8f), toX, yOf(head.step + side * 1.4f))
            canvas.drawPath(path, stroke)
        }
    }

    /** Sizes below are in half spaces. */
    private companion object {
        const val TOP_LINE_STEP = 8
        const val F_LINE_STEP = 6f
        const val HIGHEST_MARK_STEP = 9.5f
        const val TRIPLET_MARK = "3"
        const val LINE_WIDTH = 0.12f
        const val CLEF_WIDTH = 7f
        const val METER_WIDTH = 4f
        const val CLEF_LEFT = 1f
        const val CLEF_CURVE_WIDTH = 3.4f
        const val CLEF_STROKE = 0.55f
        const val CLEF_HEAD_RADIUS = 0.75f
        const val METER_TEXT_SIZE = 5f
        const val DOT_RADIUS = 0.32f
        const val DOT_OFFSET = 2.2f
        const val HEAD_HALF_WIDTH = 1.3f
        const val HEAD_HALF_HEIGHT = 0.9f
        const val HEAD_TILT = -18f
        const val HOLLOW_STROKE = 0.4f
        const val HALO_RADIUS = 2.1f
        const val LEDGER_HALF_WIDTH = 2.1f
        const val STEM_WIDTH = 0.2f
        const val STEM_STEPS = 6f
        const val CHORD_STEM_STEPS = 3f
        const val STEM_INSET = 0.93f
        const val FLAG_STROKE = 0.4f
        const val FLAG_SPACING = 1.7f
        const val ACCIDENTAL_TEXT_SIZE = 4f
        const val ACCIDENTAL_OFFSET = 2.9f
        const val TRIPLET_TEXT_SIZE = 2.4f
        const val PIECE_SPACING = 4.6f
        const val PIECES_SHARE = 0.9f

        /** One very long note doesn't spread the rest of the lesson out. */
        const val MOST_PIECES_WITH_ROOM = 3
    }
}
