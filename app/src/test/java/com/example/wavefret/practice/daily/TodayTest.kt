package com.example.wavefret.practice.daily

import com.example.wavefret.practice.progression.PracticeStats
import org.junit.Assert.assertEquals
import org.junit.Test

/** Home, the reminder and the widget all say the same about today. */
class TodayTest {

    private val notDone = DailySet(emptySet(), mapOf(DailyPart.WARM_UP to DailyPiece("Open strings", isRiff = false)))
    private val done = DailySet(setOf(DailyPart.WARM_UP, DailyPart.JAM), emptyMap())

    private fun stats(isTodayCounted: Boolean) = PracticeStats(1, 1, 1, isTodayCounted = isTodayCounted)

    @Test
    fun aDayIsOneOfThreeThings() {
        assertEquals(DayState.NOTHING_YET, Today(notDone, stats(isTodayCounted = false), fullDays = 0).state)
        assertEquals(DayState.COUNTED, Today(notDone, stats(isTodayCounted = true), fullDays = 0).state)
        assertEquals(DayState.FULL, Today(done, stats(isTodayCounted = true), fullDays = 1).state)
    }
}
