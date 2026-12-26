package com.example.wavefret.practice

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable

/**
 * One written note or rest as an icon. Fonts draw these symbols too
 * unevenly from phone to phone, so it is painted like those on the staff.
 *
 * @param context Themed context the colours come from. Type: Context
 * @property symbol Length to show. Type: NoteSymbol
 * @property isRest Whether to show the rest of that length instead of the note. Type: Boolean
 */
internal class NoteSymbolDrawable(context: Context, private val symbol: NoteSymbol, private val isRest: Boolean) : Drawable() {

    private val staffPainter = StaffPainter(context)
    private val piece = listOf(StaffScore.Piece(symbol, startsBar = false))

    override fun draw(canvas: Canvas) {
        val halfSpace = bounds.height() / HALF_SPACES_HIGH
        val x = bounds.exactCenterX() - if (symbol.isDotted) halfSpace else 0f
        val width = bounds.width().toFloat()
        staffPainter.sizeTo(halfSpace, bounds.exactCenterY())
        if (isRest) {
            staffPainter.drawRestLine(canvas, x, symbol.value)
            staffPainter.drawRest(canvas, x, width, piece)
        } else {
            staffPainter.drawNote(canvas, x, width, listOf(StaffPitch(if (symbol.value == NoteValue.WHOLE) MIDDLE_STEP else LOW_STEP, null)), piece, hasRhythm = true, TabNoteStatus.UPCOMING)
        }
    }

    /** @param alpha Ignored: the icon is always opaque. Type: Int */
    override fun setAlpha(alpha: Int) = Unit

    /** @param colorFilter Ignored: the colours come from the theme. Type: ColorFilter? */
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    private companion object {
        /** Room for a note with its stem. */
        const val HALF_SPACES_HIGH = 10f
        const val LOW_STEP = 1
        const val MIDDLE_STEP = 4
    }
}
