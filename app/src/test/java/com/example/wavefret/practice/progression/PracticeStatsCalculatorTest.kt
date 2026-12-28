package com.example.wavefret.practice.progression

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeStatsCalculatorTest {

    private val calculator = PracticeStatsCalculator()

    private fun runOnDay(day: Int, title: String = "A", mode: PracticeMode = PracticeMode.WAIT, score: Int = 50) =
        PracticeResult(title, mode, score, hitCount = 1, missCount = 1, completedAtMillis = day * DAY_MILLIS + HOUR_MILLIS)

    private fun statsAtDay(day: Int, results: List<PracticeResult>) =
        calculator.calculate(results, nowMillis = day * DAY_MILLIS + 20 * HOUR_MILLIS, utcOffsetMillis = 0)

    @Test
    fun withNoHistoryThePlayerIsNew() {
        val stats = statsAtDay(10, emptyList())

        assertTrue(stats.isNewPlayer)
        assertEquals(0, stats.currentStreakDays)
        assertEquals(0, stats.totalRuns)
    }

    @Test
    fun countsEveryRun() {
        val results = listOf(runOnDay(1), runOnDay(2, "B", PracticeMode.TEMPO, 95), runOnDay(3, "B", PracticeMode.TEMPO, 92))
        val stats = statsAtDay(3, results)

        assertFalse(stats.isNewPlayer)
        assertEquals(3, stats.totalRuns)
    }

    @Test
    fun streakCountsConsecutiveDaysEndingToday() {
        val stats = statsAtDay(10, listOf(runOnDay(7), runOnDay(8), runOnDay(9), runOnDay(10), runOnDay(10)))

        assertEquals(4, stats.currentStreakDays)
    }

    @Test
    fun streakIsKeptIfThePlayerPractisedYesterdayButNotYetToday() {
        val stats = statsAtDay(10, listOf(runOnDay(8), runOnDay(9)))

        assertEquals(2, stats.currentStreakDays)
    }

    private fun statsAfterPlaying(vararg days: Int, today: Int) = statsAtDay(today, days.map { runOnDay(it) })

    @Test
    fun oneMissedDayIsForgivenButNotCounted() {
        val stats = statsAfterPlaying(5, 6, 8, today = 8)

        assertEquals(3, stats.currentStreakDays)
        assertTrue(stats.wasRestDayCovered)
    }

    @Test
    fun yesterdayMissedIsForgivenBeforePlayingToday() {
        val stats = statsAfterPlaying(5, 6, 8, today = 10)

        assertEquals("two missed days in one week", 0, stats.currentStreakDays)
        assertEquals(2, statsAfterPlaying(5, 6, today = 8).currentStreakDays)
    }

    @Test
    fun twoMissedDaysInARowEndTheStreak() {
        assertEquals(1, statsAfterPlaying(1, 2, 3, 6, today = 6).currentStreakDays)
    }

    @Test
    fun aSecondMissedDayIsForgivenOnlyAWeekAfterTheFirst() {
        // Day 3 is missed both times; then day 9 (six days later) or day 10 (seven days later)
        assertEquals(1, statsAfterPlaying(1, 2, 4, 5, 6, 7, 8, 10, today = 10).currentStreakDays)
        assertEquals(9, statsAfterPlaying(1, 2, 4, 5, 6, 7, 8, 9, 11, today = 11).currentStreakDays)
    }

    @Test
    fun aNewStreakStartsWithItsRestDayUnused() {
        assertEquals(2, statsAfterPlaying(1, 4, 6, today = 6).currentStreakDays)
    }

    @Test
    fun todayIsNotMissedUntilItEnds() {
        assertEquals(3, statsAfterPlaying(5, 7, 8, today = 9).currentStreakDays)
        assertFalse(statsAfterPlaying(5, 7, 8, today = 9).wasRestDayCovered)
    }

    /** Skills and runs stopped early leave no run, but the day was played. */
    @Test
    fun daysWithEnoughNotesCountLikeDaysWithARun() {
        fun stats(vararg counted: Long) =
            calculator.calculate(listOf(runOnDay(8), runOnDay(10)), nowMillis = 11 * DAY_MILLIS, utcOffsetMillis = 0, countedDays = counted.toSet())

        assertEquals(3, stats(9).currentStreakDays)
        assertEquals(3, stats(9).daysPlayed)
        assertEquals("the runs are still two", 2, stats(9).totalRuns)
        assertFalse(stats(9).isTodayCounted)
        assertTrue(stats(9, 11).isTodayCounted)
        assertFalse("someone who only trained their ear is not new", calculator.calculate(emptyList(), 11 * DAY_MILLIS, 0, setOf(11)).isNewPlayer)
    }

    @Test
    fun todayIsTheLastChanceOnlyWhenMissingItEndsTheStreak() {
        assertFalse("a missed day would be forgiven", statsAfterPlaying(8, 9, today = 10).isLastChance)
        assertTrue("the rest day is spent", statsAfterPlaying(7, 9, today = 10).isLastChance)
        assertTrue("yesterday was the rest day", statsAfterPlaying(7, 8, today = 10).isLastChance)
        assertFalse("already played", statsAfterPlaying(7, 8, 10, today = 10).isLastChance)
        assertFalse("the rest day is a week old", statsAfterPlaying(1, 2, 4, 5, 6, 7, 8, 9, today = 10).isLastChance)
        assertFalse("no streak to lose", statsAfterPlaying(1, today = 10).isLastChance)
    }

    @Test
    fun theDayOffIsLeftUntilADayIsMissed() {
        assertTrue(statsAfterPlaying(8, 9, today = 10).isDayOffLeft)
        assertTrue("tomorrow can be missed", statsAfterPlaying(8, 9, 10, today = 10).isDayOffLeft)
        assertFalse(statsAfterPlaying(7, 9, 10, today = 10).isDayOffLeft)
        assertFalse("yesterday used it", statsAfterPlaying(7, 8, today = 10).isDayOffLeft)
        assertTrue("used a week ago, it is back", statsAfterPlaying(1, 2, 4, 5, 6, 7, 8, 9, 10, today = 10).isDayOffLeft)
        assertFalse("no streak, no day off", statsAfterPlaying(1, today = 10).isDayOffLeft)
    }

    @Test
    fun daysPlayedAreNeverLost() {
        assertEquals(4, statsAfterPlaying(1, 2, 3, 40, today = 60).daysPlayed)
    }

    @Test
    fun forgivingNeverMakesAStreakShorter() {
        val random = kotlin.random.Random(5)
        repeat(300) {
            val days = (1..40).filter { random.nextInt(4) != 0 }
            val strict = generateSequence(if (40 in days) 40 else 39) { it - 1 }.takeWhile { it in days }.count()
            assertTrue("$days", statsAfterPlaying(*days.toIntArray(), today = 40).currentStreakDays >= strict)
        }
    }

    @Test
    fun runsThisWeekCountsTheLastSevenDaysIncludingToday() {
        val stats = statsAtDay(10, listOf(runOnDay(3), runOnDay(4), runOnDay(9), runOnDay(10)))

        assertEquals(3, stats.runsInLastSevenDays)
    }

    @Test
    fun daysFollowTheLocalTimeZone() {
        // 23:00 UTC on day 9 is already day 10 at UTC+2
        val lateResult = PracticeResult("A", PracticeMode.WAIT, 50, 1, 1, completedAtMillis = 9 * DAY_MILLIS + 23 * HOUR_MILLIS)
        val stats = calculator.calculate(
            listOf(lateResult), nowMillis = 10 * DAY_MILLIS + 12 * HOUR_MILLIS, utcOffsetMillis = (2 * HOUR_MILLIS).toInt()
        )

        assertEquals(1, stats.currentStreakDays)
    }

    private companion object {
        const val HOUR_MILLIS = 3_600_000L
        const val DAY_MILLIS = 24 * HOUR_MILLIS
    }
}
