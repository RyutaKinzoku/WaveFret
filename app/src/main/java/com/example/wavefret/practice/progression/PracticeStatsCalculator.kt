package com.example.wavefret.practice.progression


/**
 * Derives the home screen's progress numbers from practice history. Days
 * are counted in the player's local time zone, passed as a UTC offset so
 * the calculation stays deterministic in tests.
 */
class PracticeStatsCalculator {

    /**
     * @param results Practice history. Type: List<PracticeResult>
     * @param nowMillis Current wall-clock time. Type: Long
     * @param utcOffsetMillis Local time zone's offset from UTC at nowMillis. Type: Int
     * @param countedDays Local day numbers with enough played outside finished runs. Type: Set<Long>
     * @return The headline numbers. Type: PracticeStats
     */
    fun calculate(
        results: List<PracticeResult>,
        nowMillis: Long,
        utcOffsetMillis: Int,
        countedDays: Set<Long> = emptySet()
    ): PracticeStats {
        val today = localDayOf(nowMillis, utcOffsetMillis)
        val practiceDays = results.map { localDayOf(it.completedAtMillis, utcOffsetMillis) }.toSet() + countedDays
        val streakDays = streakEndingAt(today, practiceDays)
        val nextUnplayedDay = if (today in practiceDays) today + 1 else today
        // As it would be on the day after it, before playing
        val isDayOffLeft = streakDays > 0 && streakEndingAt(nextUnplayedDay + 1, practiceDays) > 0
        return PracticeStats(
            totalRuns = results.size,
            runsInLastSevenDays = results.count { today - localDayOf(it.completedAtMillis, utcOffsetMillis) in 0 until DAYS_PER_WEEK },
            currentStreakDays = streakDays,
            daysPlayed = practiceDays.size,
            wasRestDayCovered = today - 1 !in practiceDays && streakDays > (if (today in practiceDays) 1 else 0),
            isTodayCounted = today in practiceDays,
            isDayOffLeft = isDayOffLeft,
            isLastChance = streakDays > 0 && today !in practiceDays && !isDayOffLeft
        )
    }

    /**
     * Counts the days played since the streak began. One missed day a week
     * is forgiven, without counting; the next one ends the streak. It is
     * followed from the first day on, because which day was forgiven
     * depends on the ones before it.
     *
     * @param today Local day number of now; it is not missed until it ends. Type: Long
     * @param practiceDays Local day numbers with at least one run. Type: Set<Long>
     * @return Days played in the streak still going, 0 if none is. Type: Int
     */
    private fun streakEndingAt(today: Long, practiceDays: Set<Long>): Int {
        var streakDays = 0
        var forgivenDay: Long? = null
        for (day in (practiceDays.minOrNull() ?: return 0)..today) {
            val isForgivable = forgivenDay == null || day - forgivenDay >= DAYS_PER_WEEK
            when {
                day in practiceDays -> streakDays++
                day == today || streakDays == 0 -> Unit
                isForgivable -> forgivenDay = day
                else -> {
                    streakDays = 0
                    forgivenDay = null
                }
            }
        }
        return streakDays
    }

    /**
     * @param epochMillis A wall-clock instant. Type: Long
     * @param utcOffsetMillis Local offset from UTC. Type: Int
     * @return Number of the local calendar day containing that instant. Type: Long
     */
    private fun localDayOf(epochMillis: Long, utcOffsetMillis: Int): Long {
        return Math.floorDiv(epochMillis + utcOffsetMillis, MILLIS_PER_DAY)
    }

    private companion object {
        const val MILLIS_PER_DAY = 86_400_000L
        const val DAYS_PER_WEEK = 7
    }
}
