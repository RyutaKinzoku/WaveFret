package com.example.wavefret.practice

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.google.android.material.color.MaterialColors

/**
 * Paints the symbols of written silence, on a tab, a staff or a button.
 *
 * @param context Themed context the colour comes from. Type: Context
 */
internal class RestPainter(context: Context) {

    private val restPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant, 0)
        strokeWidth = REST_STROKE_WIDTH_DP * context.resources.displayMetrics.density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val restPath = Path()

    /**
     * @param canvas Canvas to draw on. Type: Canvas
     * @param x Centre of the symbol, in px. Type: Float
     * @param y Middle of the staff, in px. Type: Float
     * @param unit Distance between two lines, in px. Type: Float
     * @param value Length to draw. Type: NoteValue
     * @return Unit
     */
    fun draw(canvas: Canvas, x: Float, y: Float, unit: Float, value: NoteValue) {
        val half = unit * HALF
        restPath.reset()
        when (value) {
            NoteValue.WHOLE -> {
                restPaint.style = Paint.Style.FILL
                canvas.drawRect(x - half * BLOCK_HALF_WIDTH, y - half, x + half * BLOCK_HALF_WIDTH, y - half * BLOCK_HEIGHT_FRACTION, restPaint)
            }
            NoteValue.HALF -> {
                restPaint.style = Paint.Style.FILL
                canvas.drawRect(x - half * BLOCK_HALF_WIDTH, y - half * BLOCK_HEIGHT_FRACTION, x + half * BLOCK_HALF_WIDTH, y, restPaint)
            }
            NoteValue.QUARTER -> {
                restPaint.style = Paint.Style.STROKE
                restPath.moveTo(x - half * QUARTER_ZIG, y - unit)
                restPath.lineTo(x + half * QUARTER_ZIG, y - half)
                restPath.lineTo(x - half * QUARTER_ZIG, y)
                restPath.lineTo(x + half * QUARTER_ZIG, y + half)
                restPath.quadTo(x - half, y + half, x, y + unit)
                canvas.drawPath(restPath, restPaint)
            }
            NoteValue.EIGHTH, NoteValue.SIXTEENTH -> {
                val flagCount = if (value == NoteValue.EIGHTH) 1 else 2
                restPaint.style = Paint.Style.STROKE
                restPath.moveTo(x + half * FLAG_REACH, y - half)
                restPath.lineTo(x - half * STEM_LEAN, y + unit)
                canvas.drawPath(restPath, restPaint)
                restPaint.style = Paint.Style.FILL
                repeat(flagCount) { flag ->
                    val flagY = y - half + flag * half
                    canvas.drawCircle(x - half * FLAG_REACH + flag * half * STEM_LEAN, flagY, half * DOT_RADIUS, restPaint)
                }
            }
        }
    }

    private companion object {
        const val REST_STROKE_WIDTH_DP = 2.5f
        const val HALF = 0.5f
        const val BLOCK_HALF_WIDTH = 0.8f
        const val BLOCK_HEIGHT_FRACTION = 0.45f
        const val QUARTER_ZIG = 0.45f
        const val FLAG_REACH = 0.6f
        const val STEM_LEAN = 0.3f
        const val DOT_RADIUS = 0.32f
    }
}
