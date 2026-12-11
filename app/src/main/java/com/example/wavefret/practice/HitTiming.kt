package com.example.wavefret.practice

import kotlin.math.roundToLong

/**
 * How far from its beat a note was played in tempo mode. Readings arrive
 * about every 46 ms, so anything within [ON_TIME_WINDOW_MILLIS] of the
 * beat counts as on time and offsets are shown to the nearest 10 ms.
 *
 * @property offsetMillis Milliseconds after the beat; negative when early. Type: Long
 */
data class HitTiming(val offsetMillis: Long) {

    /** Early, on time or late. Type: TimingJudgement */
    val judgement: TimingJudgement get() = when {
        offsetMillis < -ON_TIME_WINDOW_MILLIS -> TimingJudgement.EARLY
        offsetMillis > ON_TIME_WINDOW_MILLIS -> TimingJudgement.LATE
        else -> TimingJudgement.ON_TIME
    }

    /** The offset to the nearest 10 ms, as shown to the player. Type: Long */
    val roundedOffsetMillis: Long get() = (offsetMillis / DISPLAY_STEP_MILLIS.toDouble()).roundToLong() * DISPLAY_STEP_MILLIS

    companion object {
        /** Largest offset either side of the beat that is still on time, in ms. Type: Long */
        const val ON_TIME_WINDOW_MILLIS = 60L

        private const val DISPLAY_STEP_MILLIS = 10L
    }
}
