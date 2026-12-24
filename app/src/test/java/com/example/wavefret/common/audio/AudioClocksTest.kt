package com.example.wavefret.common.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioClocksTest {

    private val sampleRate = 1_000
    private fun millis(value: Long) = value * 1_000_000

    @Test
    fun thePlaybackClockRunsOnBetweenReports() {
        val clock = PlaybackClock(sampleRate)
        assertNull(clock.secondsAt(millis(5)))

        clock.onReport(framePosition = 2_000, atNanos = millis(10_000))

        assertEquals(2.0, clock.secondsAt(millis(10_000))!!, 1e-9)
        assertEquals(2.25, clock.secondsAt(millis(10_250))!!, 1e-9)
    }

    @Test
    fun aRecordingIsTimedByItsSamplesNotByWhenTheyHappenToArrive() {
        val clock = CaptureClock(sampleRate)
        clock.onSamples(100, arrivalNanos = millis(1_100))

        assertEquals(millis(1_200), clock.onSamples(100, arrivalNanos = millis(1_230)))
        assertEquals(millis(1_300), clock.onSamples(100, arrivalNanos = millis(1_300)))
    }

    @Test
    fun anEarlierArrivalShowsTheFirstOnesWereLate() {
        val clock = CaptureClock(sampleRate)
        clock.onSamples(100, arrivalNanos = millis(1_150))

        assertEquals(millis(1_205), clock.onSamples(100, arrivalNanos = millis(1_205)))
        assertEquals(millis(1_305), clock.onSamples(100, arrivalNanos = millis(1_320)))
    }

    @Test
    fun aGapInTheRecordingStartsTheCountAgain() {
        val clock = CaptureClock(sampleRate)
        clock.onSamples(100, arrivalNanos = millis(1_100))

        assertEquals(millis(3_000), clock.onSamples(100, arrivalNanos = millis(3_000)))
    }
}
