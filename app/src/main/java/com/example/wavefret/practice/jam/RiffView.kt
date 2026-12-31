package com.example.wavefret.practice.jam

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.annotation.AttrRes
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.withTranslation
import com.example.wavefret.R
import com.example.wavefret.common.music.LatinNoteNames
import com.example.wavefret.practice.StringNamePainter
import com.example.wavefret.practice.TabNote
import com.google.android.material.color.MaterialColors
import kotlin.math.floor

/**
 * Shows a whole riff at once as two rows of tab (side by side when the
 * phone is on its side), big enough to read with the phone on a stand. Nothing scrolls, so the riff keeps its shape in the
 * eye; only a line moves through it. Played notes light up and burst,
 * missed ones just fade. While the player is counted in, the first note is
 * lit so their finger can find it.
 *
 * Paints only; what to show comes from [JamFrame]. Verified in rendered
 * screens and on-device.
 */
class RiffView @JvmOverloads constructor(context: Context, attributeSet: AttributeSet? = null) : View(context, attributeSet) {

    private val density = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }

    private val stringNamePainter = StringNamePainter(context)
    private val showsLatin = LatinNoteNames.helpOn(context)
    private var frame: JamFrame? = null
    private var burstStarts = LongArray(0)

    /**
     * @param newFrame What to show. Type: JamFrame
     * @param nowMillis The time, for the bursts. Type: Long
     * @return Unit
     */
    fun show(newFrame: JamFrame, nowMillis: Long) {
        val isSameTurn = frame?.turn === newFrame.turn
        if (!isSameTurn) {
            burstStarts = LongArray(newFrame.notes.size)
            contentDescription = LatinNoteNames.inText(context, resources.getString(R.string.jam_riff_description, newFrame.turn.riff.name))
        }
        newFrame.notes.forEachIndexed { index, outcome -> if (outcome == true && burstStarts[index] == 0L) burstStarts[index] = nowMillis }
        frame = newFrame
        drawnAtMillis = nowMillis
        invalidate()
    }

    private var drawnAtMillis = 0L

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val shown = frame ?: return
        val isSideBySide = width > height * SIDE_BY_SIDE_RATIO
        val rowWidth = if (isSideBySide) width / ROWS.toFloat() else width.toFloat()
        val rowHeight = if (isSideBySide) height.toFloat() else height / ROWS.toFloat()
        val stringGap = minOf(MOST_STRING_GAP_DP * density, rowHeight / (STRINGS + 0.7f))
        text.textSize = STRING_NAME_DP * density
        val gutter = maxOf(GUTTER_DP * density, STRING_NAMES.maxOf { stringNamePainter.widthOf(it, text) } + GUTTER_PADDING_DP * density)
        val stepWidth = (rowWidth - gutter) / Riff.STEPS_PER_ROW
        val radius = minOf(stepWidth * 0.5f, stringGap * 0.5f)
        val noteNow = shown.turn.riff.notes.indices.find { isNow(shown, it) }?.takeUnless { shown.turn.hidesPlaces }?.let { shown.turn.riff.notes[it].tabNote }
        for (row in 0 until ROWS) {
            canvas.withTranslation(if (isSideBySide) rowWidth * row else 0f, if (isSideBySide) 0f else rowHeight * row) {
                val top = (rowHeight - stringGap * (STRINGS - 1)) / 2
                drawStrings(canvas, top, stringGap, gutter, rowWidth, noteNow)
                drawPlayhead(canvas, shown, row, top - stringGap / 2, stringGap * STRINGS, gutter, stepWidth)
                shown.turn.riff.notes.forEachIndexed { index, note ->
                    if (note.step / Riff.STEPS_PER_ROW == row) {
                        val x = gutter + (note.step % Riff.STEPS_PER_ROW + 0.5f) * stepWidth
                        // A called note sits between the strings, so it doesn't give its place away
                        val y = top + (if (shown.turn.hidesPlaces) (STRINGS - 1) / 2f else (STRINGS - 1 - note.tabNote.stringIndex).toFloat()) * stringGap
                        drawNote(canvas, shown, index, x, y, radius, stepWidth)
                    }
                }
            }
        }
    }

    /**
     * @param canvas Canvas. Type: Canvas
     * @param top Height of the highest string. Type: Float
     * @param stringGap Distance between strings. Type: Float
     * @param gutter Room for the strings' names. Type: Float
     * @param right Where the strings end. Type: Float
     * @param noteNow The note to play now, or null when there is none or its place is a secret. Type: TabNote?
     * @return Unit
     */
    private fun drawStrings(canvas: Canvas, top: Float, stringGap: Float, gutter: Float, right: Float, noteNow: TabNote?) {
        text.textSize = STRING_NAME_DP * density
        line.color = ColorUtils.setAlphaComponent(colorOf(com.google.android.material.R.attr.colorOutline), STRING_ALPHA)
        STRING_NAMES.forEachIndexed { index, name ->
            val y = top + index * stringGap
            line.strokeWidth = (1f + index * 0.7f) * density
            canvas.drawLine(gutter, y, right, y, line)
            stringNamePainter.draw(canvas, name, gutter / 2, y, text, noteNow?.usesString(STRINGS - 1 - index))
        }
    }

    /**
     * @param canvas Canvas. Type: Canvas
     * @param shown What is happening. Type: JamFrame
     * @param row Row being drawn. Type: Int
     * @param top Top of the row. Type: Float
     * @param rowHeight Height of the row. Type: Float
     * @param gutter Room for the strings' names. Type: Float
     * @param stepWidth Width of a half beat. Type: Float
     * @return Unit
     */
    private fun drawPlayhead(canvas: Canvas, shown: JamFrame, row: Int, top: Float, rowHeight: Float, gutter: Float, stepWidth: Float) {
        val stepInRow = shown.step - row * Riff.STEPS_PER_ROW
        if (stepInRow < -0.5 || stepInRow >= Riff.STEPS_PER_ROW - 0.5) return
        val x = gutter + (stepInRow + 0.5).toFloat() * stepWidth
        line.color = colorOf(androidx.appcompat.R.attr.colorPrimary)
        line.strokeWidth = PLAYHEAD_DP * density
        canvas.drawLine(x, top, x, top + rowHeight, line)
    }

    /**
     * @param shown What is happening. Type: JamFrame
     * @param index Which note. Type: Int
     * @return Whether it sounds now, or is the first one while the player is counted in. Type: Boolean
     */
    private fun isNow(shown: JamFrame, index: Int): Boolean {
        val note = shown.turn.riff.notes[index]
        return (shown.turn.phase == TurnPhase.GET_READY && index == 0) || (shown.step >= note.step - 0.1 && shown.step < note.step + note.lengthSteps)
    }

    /**
     * @param canvas Canvas. Type: Canvas
     * @param shown What is happening. Type: JamFrame
     * @param index Which note. Type: Int
     * @param x Its center. Type: Float
     * @param y Its string. Type: Float
     * @param radius Its size. Type: Float
     * @param stepWidth Width of a half beat. Type: Float
     * @return Unit
     */
    private fun drawNote(canvas: Canvas, shown: JamFrame, index: Int, x: Float, y: Float, radius: Float, stepWidth: Float) {
        val note = shown.turn.riff.notes[index]
        val (background, foreground) = when {
            shown.notes[index] == true -> com.google.android.material.R.attr.colorSecondary to com.google.android.material.R.attr.colorOnSecondary
            shown.notes[index] == false -> com.google.android.material.R.attr.colorOutlineVariant to com.google.android.material.R.attr.colorOnSurfaceVariant
            isNow(shown, index) -> androidx.appcompat.R.attr.colorPrimary to com.google.android.material.R.attr.colorOnPrimary
            else -> com.google.android.material.R.attr.colorSurfaceContainerHighest to com.google.android.material.R.attr.colorOnSurface
        }
        drawBurst(canvas, index, x, y, radius)
        fill.color = colorOf(background)
        val tail = (note.lengthSteps - 1) * stepWidth
        if (tail > 0) {
            fill.alpha = TAIL_ALPHA
            canvas.drawRoundRect(x, y - radius * 0.45f, x + tail + radius * 0.6f, y + radius * 0.45f, radius, radius, fill)
        }
        fill.color = colorOf(background)
        canvas.drawCircle(x, y, radius, fill)
        text.color = colorOf(foreground)
        if (shown.turn.hidesPlaces && showsLatin) {
            text.textSize = radius * CALLED_LETTER_SIZE
            canvas.drawText(note.letter, x, y + radius * 0.1f, text)
            text.textSize = radius * CALLED_LATIN_SIZE
            canvas.drawText(LatinNoteNames.of(note.letter), x, y + radius * 0.7f, text)
            return
        }
        text.textSize = radius * 1.35f
        canvas.drawText(if (shown.turn.hidesPlaces) note.letter else note.tabNote.fret.toString(), x, y - (text.ascent() + text.descent()) / 2, text)
    }

    /**
     * @param canvas Canvas. Type: Canvas
     * @param index Which note. Type: Int
     * @param x Its center. Type: Float
     * @param y Its string. Type: Float
     * @param radius Its size. Type: Float
     * @return Unit
     */
    private fun drawBurst(canvas: Canvas, index: Int, x: Float, y: Float, radius: Float) {
        val start = burstStarts.getOrElse(index) { 0L }
        val progress = (drawnAtMillis - start) / BURST_MILLIS
        if (start == 0L || progress >= 1f) return
        line.color = ColorUtils.setAlphaComponent(colorOf(com.google.android.material.R.attr.colorSecondary), floor(255 * (1 - progress)).toInt())
        line.strokeWidth = BURST_DP * density * (1 - progress)
        canvas.drawCircle(x, y, radius * (1 + progress), line)
    }

    /**
     * @param attribute Theme colour role. Type: Int
     * @return The colour. Type: Int
     */
    private fun colorOf(@AttrRes attribute: Int): Int = MaterialColors.getColor(this, attribute)

    private companion object {
        const val ROWS = 2
        const val SIDE_BY_SIDE_RATIO = 1.6f
        const val STRINGS = 4
        val STRING_NAMES = listOf("G", "D", "A", "E")
        const val GUTTER_DP = 26f
        const val GUTTER_PADDING_DP = 12f

        /** Sizes of a called note's two names, as shares of its circle's radius. */
        const val CALLED_LETTER_SIZE = 0.95f
        const val CALLED_LATIN_SIZE = 0.65f
        const val STRING_NAME_DP = 15f
        const val MOST_STRING_GAP_DP = 46f
        const val PLAYHEAD_DP = 4f
        const val BURST_DP = 6f
        const val BURST_MILLIS = 320f
        const val TAIL_ALPHA = 150
        const val STRING_ALPHA = 170
    }
}
