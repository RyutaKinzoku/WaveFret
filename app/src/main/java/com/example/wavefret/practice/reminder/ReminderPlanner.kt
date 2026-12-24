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
    STREAK
}

/** Decides when the daily reminder comes, whether it is needed, and what it says. */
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
     * @param playedAtMillis When the player has played. Type: List<Long>
     * @param nowMillis The time now. Type: Long
     * @param timeZone The player's time zone. Type: TimeZone
     * @return True if they have not played yet today. Type: Boolean
     */
    fun isNeeded(playedAtMillis: List<Long>, nowMillis: Long, timeZone: TimeZone): Boolean {
        val midnight = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            listOf(Calendar.HOUR_OF_DAY, Calendar.MINUTE, Calendar.SECOND, Calendar.MILLISECOND).forEach { set(it, 0) }
        }.timeInMillis
        return playedAtMillis.none { it >= midnight }
    }

    /**
     * @param day Any number that grows by one each day. Type: Long
     * @param streakDays Days in a row the player has played. Type: Int
     * @return What to say that day, never the same as the day before. Type: ReminderMessage
     */
    fun messageFor(day: Long, streakDays: Int): ReminderMessage {
        val messages = ReminderMessage.entries.filter { it != ReminderMessage.STREAK || streakDays >= SHORTEST_STREAK_WORTH_NAMING }
        return messages[Math.floorMod(day, messages.size.toLong()).toInt()]
    }
}
