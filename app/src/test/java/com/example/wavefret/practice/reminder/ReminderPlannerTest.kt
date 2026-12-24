package com.example.wavefret.practice.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ReminderPlannerTest {

    private val costaRica = TimeZone.getTimeZone("America/Costa_Rica")
    private val madrid = TimeZone.getTimeZone("Europe/Madrid")
    private val halfPastNine = 21 * 60 + 30

    private fun at(zone: TimeZone, month: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance(zone).apply { clear(); set(2026, month - 1, day, hour, minute) }.timeInMillis

    @Test
    fun theReminderIsLaterTodayIfItsTimeHasNotPassed() {
        assertEquals(at(costaRica, 12, 24, 21, 30), ReminderPlanner.nextTimeMillis(at(costaRica, 12, 24, 8, 0), halfPastNine, costaRica))
    }

    @Test
    fun otherwiseItIsTomorrowEvenOnTheExactMinute() {
        val now = at(costaRica, 12, 31, 21, 30)

        val next = ReminderPlanner.nextTimeMillis(now, halfPastNine, costaRica)

        assertEquals(now + 24 * 3_600_000L, next)
    }

    @Test
    fun theClockChangingOvernightDoesNotMoveIt() {
        assertEquals(at(madrid, 3, 29, 21, 30), ReminderPlanner.nextTimeMillis(at(madrid, 3, 28, 22, 0), halfPastNine, madrid))
    }

    @Test
    fun nobodyIsRemindedToDoWhatTheyAlreadyDidToday() {
        val now = at(costaRica, 12, 24, 21, 30)

        assertFalse(ReminderPlanner.isNeeded(playedAtMillis = listOf(at(costaRica, 12, 24, 0, 5)), nowMillis = now, timeZone = costaRica))
        assertTrue(ReminderPlanner.isNeeded(playedAtMillis = listOf(at(costaRica, 12, 23, 23, 55)), nowMillis = now, timeZone = costaRica))
        assertTrue(ReminderPlanner.isNeeded(emptyList(), now, costaRica))
    }

    @Test
    fun theWordsChangeFromDayToDay() {
        val week = (0L until 7L).map { ReminderPlanner.messageFor(day = it, streakDays = 0) }

        assertTrue(week.zipWithNext().all { (today, tomorrow) -> today != tomorrow })
        assertTrue(week.distinct().size >= 4)
    }

    @Test
    fun aStreakIsOnlyMentionedOnceThereIsOne() {
        assertTrue((0L until 20L).none { ReminderPlanner.messageFor(it, streakDays = 1) == ReminderMessage.STREAK })
        assertTrue((0L until 20L).any { ReminderPlanner.messageFor(it, streakDays = 4) == ReminderMessage.STREAK })
    }
}
