package com.example.wavefret.practice

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF

/** Paints how a note is reached without a pluck: a line for a slide, an arc for a hammer-on or pull-off, with its usual letters. */
internal class ArrivalPainter {

    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val path = Path()

    /**
     * Where a mark goes, in px.
     *
     * @property fromX Beside the note before. Type: Float
     * @property fromY Its height. Type: Float
     * @property toX Beside the note reached. Type: Float
     * @property toY Its height. Type: Float
     */
    data class Span(val fromX: Float, val fromY: Float, val toX: Float, val toY: Float)

    /**
     * @param canvas Canvas to draw on. Type: Canvas
     * @param arrival How the note is reached. Type: Arrival
     * @param isUp Whether it is higher than the one before. Type: Boolean
     * @param span Where. Type: Span
     * @param unit Half the distance between two staff lines, or as much on a tab, in px. Type: Float
     * @param color Its colour. Type: Int
     * @param letters Middle of the letters, in px, or null to leave them out. Type: PointF?
     * @return Unit
     */
    fun draw(canvas: Canvas, arrival: Arrival, isUp: Boolean, span: Span, unit: Float, color: Int, letters: PointF?) {
        stroke.color = color
        stroke.strokeWidth = unit * STROKE
        if (arrival == Arrival.SLIDE) canvas.drawLine(span.fromX, span.fromY, span.toX, span.toY, stroke)
        else {
            path.reset()
            path.moveTo(span.fromX, span.fromY)
            path.quadTo((span.fromX + span.toX) / 2, minOf(span.fromY, span.toY) - unit * ARC_HEIGHT, span.toX, span.toY)
            canvas.drawPath(path, stroke)
        }
        if (letters == null) return
        text.color = color
        text.textSize = unit * TEXT_SIZE
        canvas.drawText(lettersOf(arrival, isUp), letters.x, letters.y - (text.ascent() + text.descent()) / 2, text)
    }

    /**
     * @param arrival How the note is reached. Type: Arrival
     * @param isUp Whether it is higher than the one before. Type: Boolean
     * @return What a tab prints for it everywhere. Type: String
     */
    private fun lettersOf(arrival: Arrival, isUp: Boolean): String = if (arrival == Arrival.SLIDE) "sl." else if (isUp) "h" else "p"

    private companion object {
        const val STROKE = 0.35f
        const val ARC_HEIGHT = 2.6f
        const val TEXT_SIZE = 3f
    }
}
