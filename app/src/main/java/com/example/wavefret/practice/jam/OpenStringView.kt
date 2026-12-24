package com.example.wavefret.practice.jam

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import com.google.android.material.color.MaterialColors
import kotlin.math.PI
import kotlin.math.sin

/**
 * The four strings, with the thickest one trembling: which string to pluck,
 * without words. Shares no logic with anything; verified in rendered screens.
 */
class OpenStringView @JvmOverloads constructor(context: Context, attributeSet: AttributeSet? = null) : View(context, attributeSet) {

    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val path = Path()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val gap = height / STRINGS.toFloat()
        for (string in 0 until STRINGS) {
            val isLowE = string == STRINGS - 1
            val y = gap * (string + 0.5f)
            val attribute = if (isLowE) androidx.appcompat.R.attr.colorPrimary else com.google.android.material.R.attr.colorOutlineVariant
            paint.color = MaterialColors.getColor(this, attribute)
            paint.strokeWidth = (THINNEST_DP + string * STEP_DP) * density
            val swing = if (isLowE) SWING_DP * density * sin(drawingTime / TREMBLE_MILLIS).toFloat() else 0f
            path.reset()
            for (point in 0..POINTS) {
                val share = point / POINTS.toFloat()
                val height = y + swing * sin(PI * share).toFloat()
                if (point == 0) path.moveTo(0f, height) else path.lineTo(width * share, height)
            }
            canvas.drawPath(path, paint)
        }
        if (isShown) postInvalidateOnAnimation()
    }

    private companion object {
        const val STRINGS = 4
        const val POINTS = 24
        const val THINNEST_DP = 1.5f
        const val STEP_DP = 1.5f
        const val SWING_DP = 7f
        const val TREMBLE_MILLIS = 45.0
    }
}
