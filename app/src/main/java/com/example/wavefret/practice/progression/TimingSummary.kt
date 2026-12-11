package com.example.wavefret.practice.progression

import com.example.wavefret.practice.HitTiming
import com.example.wavefret.practice.TimingJudgement
import kotlin.math.abs

/**
 * How well a tempo-mode run kept time: how many hits were on time, the
 * player's usual offset from the beat (the median, so one slip doesn't
 * skew it) and how steady they were around it. Steadiness doesn't depend
 * on the phone's audio delay, so it is the most trustworthy measure.
 *
 * @property onTimeCount Hits within the on-time window. Type: Int
 * @property hitCount Hits timed. Type: Int
 * @property usualOffsetMillis Median offset from the beat, to the nearest 10 ms; negative when early. Type: Long
 * @property spreadMillis Median distance of each hit from the usual offset, to the nearest 10 ms. Type: Long
 */
data class TimingSummary(
    val onTimeCount: Int,
    val hitCount: Int,
    val usualOffsetMillis: Long,
    val spreadMillis: Long
) {
    /** Whether the player tends to be early, on time or late. Type: TimingJudgement */
    val tendency: TimingJudgement get() = HitTiming(usualOffsetMillis).judgement

    companion object {
        /**
         * @param offsetsMillis Each hit's offset from its beat, in ms. Type: Collection<Long>
         * @return The summary, or null when nothing was hit. Type: TimingSummary?
         */
        fun of(offsetsMillis: Collection<Long>): TimingSummary? {
            if (offsetsMillis.isEmpty()) return null
            val usualOffset = medianOf(offsetsMillis)
            val spread = medianOf(offsetsMillis.map { abs(it - usualOffset) })
            return TimingSummary(
                onTimeCount = offsetsMillis.count { HitTiming(it).judgement == TimingJudgement.ON_TIME },
                hitCount = offsetsMillis.size,
                usualOffsetMillis = HitTiming(usualOffset).roundedOffsetMillis,
                spreadMillis = HitTiming(spread).roundedOffsetMillis
            )
        }

        /**
         * @param values Numbers, at least one. Type: Collection<Long>
         * @return The middle one, the upper of the two middle ones for an even count. Type: Long
         */
        private fun medianOf(values: Collection<Long>): Long = values.sorted()[values.size / 2]
    }
}
