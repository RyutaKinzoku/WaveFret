package com.example.wavefret.practice.neck

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.common.music.LatinNoteNames
import com.example.wavefret.practice.StringNamePainter
import com.example.wavefret.practice.TabNote
import com.google.android.material.R as MaterialR
import com.google.android.material.color.MaterialColors

/**
 * What to draw on the neck.
 *
 * @property frets Frets in view, 0 being the open strings. Type: IntRange
 * @property asked Place the question is about, or null if it must be found. Type: TabNote?
 * @property askedString String the question is about, 0 being the lowest. Type: Int
 * @property named Places that show their note. Type: Collection<TabNote>
 */
data class NeckPicture(val frets: IntRange, val asked: TabNote?, val askedString: Int, val named: Collection<TabNote>)

/**
 * Part of the neck, lying as in a tab: the thickest string at the bottom,
 * the frets from left to right. Draws only what it is told; verified in
 * rendered screens.
 */
class NeckView @JvmOverloads constructor(context: Context, attributeSet: AttributeSet? = null) : View(context, attributeSet) {

    private val density = resources.displayMetrics.density
    private val stringNamePainter = StringNamePainter(context)
    private val showsLatin = LatinNoteNames.helpOn(context)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    /** What is drawn. Type: NeckPicture */
    var picture = NeckPicture(0..4, asked = null, askedString = 0, named = emptyList())
        set(value) {
            field = value
            invalidate()
        }

    private val rowHeight: Float get() = (height - NUMBERS_DP * density) / STRINGS
    private val columnWidth: Float get() = (width - (NAMES_DP + EDGE_DP) * density) / picture.frets.count()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawFrets(canvas)
        drawStrings(canvas)
        for (place in picture.named) if (place.fret in picture.frets) drawPlace(canvas, place, NeckPlaces.nameOf(place))
        picture.asked?.let { if (it !in picture.named) drawPlace(canvas, it, UNKNOWN) }
    }

    /**
     * @param fret A fret in view. Type: Int
     * @return Middle of where the finger goes, in px. Type: Float
     */
    private fun xOf(fret: Int): Float = NAMES_DP * density + columnWidth * (fret - picture.frets.first + 0.5f)

    /**
     * @param string A string, 0 being the lowest. Type: Int
     * @return Its height, in px. Type: Float
     */
    private fun yOf(string: Int): Float = rowHeight * (STRINGS - 1 - string + 0.5f)

    /**
     * @param canvas Canvas to draw on. Type: Canvas
     * @return Unit
     */
    private fun drawFrets(canvas: Canvas) {
        text.typeface = Typeface.DEFAULT
        text.textSize = NUMBER_TEXT_DP * density
        text.color = color(MaterialR.attr.colorOnSurfaceVariant)
        for (fret in picture.frets) {
            canvas.drawText(fret.toString(), xOf(fret), height - NUMBER_BOTTOM_DP * density, text)
            val end = xOf(fret) + columnWidth / 2
            // The nut, where the open strings end
            line.strokeWidth = (if (fret == 0) NUT_DP else FRET_DP) * density
            line.color = color(if (fret == 0) MaterialR.attr.colorOnSurfaceVariant else MaterialR.attr.colorOutlineVariant)
            canvas.drawLine(end, yOf(STRINGS - 1), end, yOf(0), line)
        }
    }

    /**
     * @param canvas Canvas to draw on. Type: Canvas
     * @return Unit
     */
    private fun drawStrings(canvas: Canvas) {
        for (string in 0 until STRINGS) {
            val isAsked = string == picture.askedString
            line.color = color(if (isAsked) androidx.appcompat.R.attr.colorPrimary else MaterialR.attr.colorOutline)
            line.strokeWidth = (THINNEST_DP + (STRINGS - 1 - string) * STRING_STEP_DP) * density
            canvas.drawLine(NAMES_DP * density, yOf(string), width - EDGE_DP * density, yOf(string), line)
            text.typeface = Typeface.DEFAULT_BOLD
            text.textSize = STRING_NAME_DP * density
            stringNamePainter.draw(canvas, BassTunings.STANDARD.strings[string].name, NAMES_DP * density / 2, yOf(string), text, isPlucked = if (isAsked) true else null)
        }
    }

    /**
     * @param canvas Canvas to draw on. Type: Canvas
     * @param place Where. Type: TabNote
     * @param name The note's name, or [UNKNOWN]. Type: String
     * @return Unit
     */
    private fun drawPlace(canvas: Canvas, place: TabNote, name: String) {
        val isAsked = place == picture.asked
        val lines = if (showsLatin && name != UNKNOWN) listOf(name, NeckPlaces.latinOf(name)) else listOf(name)
        text.typeface = Typeface.DEFAULT_BOLD
        text.color = color(if (isAsked) MaterialR.attr.colorOnPrimary else MaterialR.attr.colorOnSecondaryContainer)
        fill.color = color(if (isAsked) androidx.appcompat.R.attr.colorPrimary else MaterialR.attr.colorSecondaryContainer)
        val halfHeight = rowHeight * PLACE_SIZE / 2
        val sizes = lines.indices.map { if (it == 0) NAME_DP * density else LATIN_DP * density }
        val widest = lines.indices.maxOf { index -> text.apply { textSize = sizes[index] }.measureText(lines[index]) }
        val halfWidth = maxOf(halfHeight, widest / 2 + PLACE_PADDING_DP * density).coerceAtMost(columnWidth / 2 - density)
        val (x, y) = xOf(place.fret) to yOf(place.stringIndex)
        canvas.drawRoundRect(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight, halfHeight, halfHeight, fill)
        var top = y - sizes.sum() / 2
        lines.forEachIndexed { index, lineText ->
            text.textSize = sizes[index]
            canvas.drawText(lineText, x, top + sizes[index] / 2 - (text.ascent() + text.descent()) / 2, text)
            top += sizes[index]
        }
    }

    /**
     * @param attribute A colour of the theme. Type: Int
     * @return It as an ARGB colour. Type: Int
     */
    private fun color(attribute: Int): Int = MaterialColors.getColor(this, attribute)

    private companion object {
        const val STRINGS = 4
        const val UNKNOWN = "?"
        const val NAMES_DP = 52f
        const val EDGE_DP = 8f
        const val NUMBERS_DP = 28f
        const val NUMBER_BOTTOM_DP = 8f
        const val NUMBER_TEXT_DP = 14f
        const val STRING_NAME_DP = 16f
        const val NUT_DP = 5f
        const val FRET_DP = 2f
        const val THINNEST_DP = 1.5f
        const val STRING_STEP_DP = 1f
        const val NAME_DP = 15f
        const val LATIN_DP = 12f
        const val PLACE_PADDING_DP = 6f

        /** Height of a note's mark, as a share of the space between strings. */
        const val PLACE_SIZE = 0.82f
    }
}
