package com.example.wavefret.practice.jam

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import com.example.wavefret.R
import com.google.android.material.color.MaterialColors
import kotlin.math.exp

/**
 * Shows how big the band has become: one bar per player, bouncing on the
 * beat, with the empty places still to be won.
 *
 * Paints only; verified in rendered screens and on-device.
 */
class BandView @JvmOverloads constructor(context: Context, attributeSet: AttributeSet? = null) : View(context, attributeSet) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var layers = -1
    private var step = 0.0

    /**
     * @param frame What is happening. Type: JamFrame
     * @return Unit
     */
    fun show(frame: JamFrame) {
        if (layers != frame.turn.cue.layers) {
            layers = frame.turn.cue.layers
            contentDescription = resources.getString(R.string.jam_band_description, layers + 1, PLAYERS)
        }
        step = frame.step
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val barWidth = width / (PLAYERS * 1.5f - 0.5f)
        for (player in 0 until PLAYERS) {
            val isPlaying = player <= layers
            // Neighbours answer each other: one bounces on the beat, the next between beats.
            val sinceBounce = (step + player % Riff.STEPS_PER_BEAT).mod(Riff.STEPS_PER_BEAT.toDouble())
            val share = if (isPlaying) RESTING_SHARE + (1 - RESTING_SHARE) * exp(-BOUNCE_FADE * sinceBounce).toFloat() else EMPTY_SHARE
            val attribute = if (isPlaying) androidx.appcompat.R.attr.colorPrimary else com.google.android.material.R.attr.colorOutlineVariant
            paint.color = MaterialColors.getColor(this, attribute)
            val left = player * barWidth * 1.5f
            canvas.drawRoundRect(left, height * (1 - share), left + barWidth, height.toFloat(), barWidth / 3, barWidth / 3, paint)
        }
    }

    private companion object {
        /** The rhythm section and every layer that can join it. */
        const val PLAYERS = BandCue.FULL_BAND + 1
        const val RESTING_SHARE = 0.4f
        const val EMPTY_SHARE = 0.12f
        const val BOUNCE_FADE = 1.6
    }
}
