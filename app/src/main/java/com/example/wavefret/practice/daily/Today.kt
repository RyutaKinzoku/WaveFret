package com.example.wavefret.practice.daily

import com.example.wavefret.practice.progression.PracticeStats

/** How far a day is. A day that counts keeps the streak, however little it was; a full day is more, never a condition. */
enum class DayState { NOTHING_YET, COUNTED, FULL }

/**
 * Today at a glance, the same for Home, the reminder and the widget.
 *
 * @property set The day's practice. Type: DailySet
 * @property stats The streak and the other numbers. Type: PracticeStats
 * @property fullDays Days on which every part was done, today included. Type: Int
 */
data class Today(val set: DailySet, val stats: PracticeStats, val fullDays: Int) {

    /** Type: DayState */
    val state: DayState
        get() = when {
            set.isDone -> DayState.FULL
            stats.isTodayCounted -> DayState.COUNTED
            else -> DayState.NOTHING_YET
        }
}
