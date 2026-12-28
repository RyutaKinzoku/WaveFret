package com.example.wavefret.practice.reminder

import java.util.Calendar
import java.util.TimeZone

/** What the daily reminder can say. */
enum class ReminderMessage {
    BAND_IS_READY,
    NEVER_PLAYED_RIFF,
    THREE_MINUTES,
    FINGERS_REMEMBER,

    /** Names the streak, so only once there is one. */
    STREAK,

    /** The streak ends tonight; never said on any other day. */
    LAST_CHANCE
}

/** Decides when the daily reminder comes and what it says. */
object ReminderPlanner {

    private const val MINUTES_PER_HOUR = 60
    private const val SHORTEST_STREAK_WORTH_NAMING = 2

    /**
     * @param nowMillis The time now. Type: Long
     * @param minuteOfDay The reminder's time, in minutes after midnight. Type: Int
     * @param timeZone The player's time zone. Type: TimeZone
     * @return The next moment the clock shows that time. Type: Long
     */
    fun nextTimeMillis(nowMillis: Long, minuteOfDay: Int, timeZone: TimeZone): Long {
        val next = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, minuteOfDay / MINUTES_PER_HOUR)
            set(Calendar.MINUTE, minuteOfDay % MINUTES_PER_HOUR)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (next.timeInMillis <= nowMillis) next.add(Calendar.DAY_OF_YEAR, 1)
        return next.timeInMillis
    }

    /**
     * @param day Any number that grows by one each day. Type: Long
     * @param streakDays Days in a row the player has played. Type: Int
     * @param isLastChance Whether the streak ends tonight unless today is played. Type: Boolean
     * @return What to say that day, different from the day before unless the streak is about to end. Type: ReminderMessage
     */
    fun messageFor(day: Long, streakDays: Int, isLastChance: Boolean = false): ReminderMessage {
        val hasStreak = streakDays >= SHORTEST_STREAK_WORTH_NAMING
        if (hasStreak && isLastChance) return ReminderMessage.LAST_CHANCE
        val messages = ReminderMessage.entries.filter { it != ReminderMessage.LAST_CHANCE && (it != ReminderMessage.STREAK || hasStreak) }
        return messages[Math.floorMod(day, messages.size.toLong()).toInt()]
    }
}
