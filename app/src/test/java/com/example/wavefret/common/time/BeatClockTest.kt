package com.example.wavefret.common.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BeatClockTest {

    @Test
    fun beatDurationAtSixtyBpmIsOneSecond() {
        assertEquals(1000.0, BeatClock(tempoBpm = 60, startTimeMillis = 0).timeOfBeatMillis(1).toDouble(), 1e-9)
    }

    @Test
    fun beatPositionAtStartIsZero() {
        assertEquals(0.0, BeatClock(tempoBpm = 120, startTimeMillis = 5_000).beatPositionAt(5_000), 1e-9)
    }

    @Test
    fun beatPositionCountsFractionalBeatsSinceStart() {
        val beatClock = BeatClock(tempoBpm = 120, startTimeMillis = 1_000)

        assertEquals(2.5, beatClock.beatPositionAt(2_250), 1e-9)
    }

    @Test
    fun beatPositionBeforeStartIsNegative() {
        val beatClock = BeatClock(tempoBpm = 60, startTimeMillis = 1_000)

        assertEquals(-0.5, beatClock.beatPositionAt(500), 1e-9)
    }

    @Test
    fun timeOfBeatIsTheInverseOfBeatPosition() {
        val beatClock = BeatClock(tempoBpm = 90, startTimeMillis = 200)

        assertEquals(2_867L, beatClock.timeOfBeatMillis(4))
    }

    @Test
    fun nonPositiveTempoIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { BeatClock(tempoBpm = 0, startTimeMillis = 0) }
    }

    @Test
    fun aTempoChangeMovesEveryLaterBeat() {
        val clock = BeatClock(TempoMap(60, listOf(TempoChange(4.0, 120), TempoChange(8.0, 30))), startTimeMillis = 1_000)
        val times = mapOf(-1.0 to 0L, 0.0 to 1_000L, 4.0 to 5_000L, 6.0 to 6_000L, 8.0 to 7_000L, 9.0 to 9_000L)
        for ((beat, millis) in times) {
            assertEquals(millis, clock.timeOfBeatMillis(beat))
            assertEquals(beat, clock.beatPositionAt(millis), 1e-6)
        }
    }

    @Test
    fun aCountInMovesTheChangesButNotTheirSpeed() {
        assertEquals(TempoMap(60, listOf(TempoChange(8.0, 120))), TempoMap(60, listOf(TempoChange(4.0, 120))).after(countInBeats = 4))
    }
}
