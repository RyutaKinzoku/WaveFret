package com.example.wavefret.practice

import org.junit.Assert.assertEquals
import org.junit.Test

class HitTimingTest {

    @Test
    fun withinSixtyMillisecondsOfTheBeatIsOnTime() {
        assertEquals(TimingJudgement.ON_TIME, HitTiming(-60).judgement)
        assertEquals(TimingJudgement.ON_TIME, HitTiming(60).judgement)
    }

    @Test
    fun beforeThatIsEarlyAndAfterItIsLate() {
        assertEquals(TimingJudgement.EARLY, HitTiming(-61).judgement)
        assertEquals(TimingJudgement.LATE, HitTiming(61).judgement)
    }

    @Test
    fun theOffsetIsShownToTheNearestTenMilliseconds() {
        assertEquals(80L, HitTiming(84).roundedOffsetMillis)
        assertEquals(-90L, HitTiming(-86).roundedOffsetMillis)
    }
}
