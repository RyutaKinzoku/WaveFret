package com.example.wavefret.practice

import android.content.Context
import android.os.SystemClock
import android.util.AttributeSet
import android.view.MotionEvent
import com.google.android.material.button.MaterialButton

/**
 * A big pad that tells when a finger goes down and when it is lifted, with
 * the time the touch really happened.
 *
 * @param context Screen context. Type: Context
 * @param attributes Layout attributes. Type: AttributeSet?
 */
class TapPadView(context: Context, attributes: AttributeSet?) : MaterialButton(context, attributes) {

    /** Called with the time a press started, in uptime milliseconds. Type: (Long) -> Unit */
    var onPress: (Long) -> Unit = {}

    /** Called with the time the press ended, in uptime milliseconds. Type: (Long) -> Unit */
    var onLift: (Long) -> Unit = {}

    private var isTouched = false

    /**
     * @param event Touch on the pad. Type: MotionEvent
     * @return True, since the pad uses every touch. Type: Boolean
     */
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                isPressed = true
                isTouched = true
                onPress(event.eventTime)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isPressed = false
                onLift(event.eventTime)
                performClick()
                isTouched = false
            }
        }
        return true
    }

    /**
     * A click without a touch, as screen readers and keyboards send, is a quick tap.
     *
     * @return Whether the click was handled. Type: Boolean
     */
    override fun performClick(): Boolean {
        if (!isTouched) {
            val nowMillis = SystemClock.uptimeMillis()
            onPress(nowMillis)
            onLift(nowMillis)
        }
        return super.performClick()
    }
}
