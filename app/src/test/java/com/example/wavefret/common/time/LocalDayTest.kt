package com.example.wavefret.common.time

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.TimeZone

class LocalDayTest {

    @Test
    fun aNewDayBeginsAtThePlayersMidnight() {
        val costaRica = TimeZone.getTimeZone("GMT-6")
        val sixInTheMorningUtc = 6 * 3_600_000L

        assertEquals(0L, LocalDay.of(sixInTheMorningUtc, costaRica))
        assertEquals(-1L, LocalDay.of(sixInTheMorningUtc - 1, costaRica))
    }
}
