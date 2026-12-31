package com.example.wavefret.practice

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import com.example.wavefret.common.music.LatinNoteNames
import com.google.android.material.R as MaterialR
import com.google.android.material.color.MaterialColors

/**
 * Paints the strings' names beside a tab. For the note to play now, a
 * string to pluck has its name in a disc and one to keep quiet has a cross,
 * as in a chord diagram.
 *
 * @param context Themed context the colours come from. Type: Context
 */
internal class StringNamePainter(context: Context) {

    private val density = context.resources.displayMetrics.density
    private val nameColor = MaterialColors.getColor(context, MaterialR.attr.colorOnSurfaceVariant, 0)
    private val pluckedColor = MaterialColors.getColor(context, MaterialR.attr.colorOnPrimary, 0)
    private val disc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary, 0) }
    private val showsLatin = LatinNoteNames.helpOn(context)
    private val latinText = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = nameColor }
    private val cross = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = nameColor
        style = Paint.Style.STROKE
        strokeWidth = CROSS_STROKE_DP * density
        strokeCap = Paint.Cap.ROUND
    }

    /**
     * @param name The string's name. Type: String
     * @param text Size and style of the name. Type: Paint
     * @return Room it takes, Do-Re-Mi included, in px. Type: Float
     */
    fun widthOf(name: String, text: Paint): Float = text.measureText(name) + latinWidthOf(name, text)

    /**
     * @param name The string's name. Type: String
     * @param text Size and style of the name. Type: Paint
     * @return Room its Do-Re-Mi name adds, or 0 where it is no help. Type: Float
     */
    private fun latinWidthOf(name: String, text: Paint): Float {
        if (!showsLatin) return 0f
        latinText.textSize = text.textSize * LATIN_SIZE
        return latinText.measureText(LatinNoteNames.of(name)) + text.textSize * LATIN_GAP
    }

    /**
     * @param canvas Canvas to draw on. Type: Canvas
     * @param name The string's name. Type: String
     * @param middleX Middle of all it takes, in px. Type: Float
     * @param y Height of the string, in px. Type: Float
     * @param text Size and style of the name; its colour is set here. Type: Paint
     * @param isPlucked Whether the string is plucked now, or null when nothing is. Type: Boolean?
     * @return Unit
     */
    fun draw(canvas: Canvas, name: String, middleX: Float, y: Float, text: Paint, isPlucked: Boolean?) {
        val latinWidth = latinWidthOf(name, text)
        val x = middleX - latinWidth / 2
        if (showsLatin) {
            val latinX = x + text.measureText(name) / 2 + text.textSize * LATIN_GAP
            canvas.drawText(LatinNoteNames.of(name), latinX, y - (latinText.ascent() + latinText.descent()) / 2, latinText)
        }
        if (isPlucked == true) canvas.drawCircle(x, y, minOf(middleX, text.textSize * DISC_SIZE), disc)
        text.color = if (isPlucked == true) pluckedColor else nameColor
        canvas.drawText(name, x, y - (text.ascent() + text.descent()) / 2, text)
        if (isPlucked != false) return
        val crossX = x + text.measureText(name) / 2 + latinWidth + CROSS_GAP_DP * density
        val crossY = y + text.textSize / 2
        val arm = CROSS_ARM_DP * density
        canvas.drawLine(crossX - arm, crossY - arm, crossX + arm, crossY + arm, cross)
        canvas.drawLine(crossX - arm, crossY + arm, crossX + arm, crossY - arm, cross)
    }

    private companion object {
        /** Size of the Do-Re-Mi name, as a share of the letter's. */
        const val LATIN_SIZE = 0.75f

        /** Space before it, as a share of the letter's size: the disc around the letter needs it. */
        const val LATIN_GAP = 0.6f

        /** Radius of the disc, as a share of the text size. */
        const val DISC_SIZE = 0.8f
        const val CROSS_GAP_DP = 3.5f
        const val CROSS_ARM_DP = 2.5f
        const val CROSS_STROKE_DP = 1.5f
    }
}
