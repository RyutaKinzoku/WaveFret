package com.example.wavefret.common.time

import java.util.TimeZone

/** Numbers the player's own days, so that "another day" means after a midnight where they are. */
object LocalDay {

    private const val MILLIS_PER_DAY = 86_400_000L

    /**
     * @param epochMillis A moment, in epoch milliseconds. Type: Long
     * @param timeZone Where the player is. Type: TimeZone
     * @return Days since 1970 there. Type: Long
     */
    fun of(epochMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long =
        Math.floorDiv(epochMillis + timeZone.getOffset(epochMillis), MILLIS_PER_DAY)
}
