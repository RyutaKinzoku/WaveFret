package com.example.wavefret.common.audio

/**
 * Works out when microphone samples were really recorded. They arrive in
 * pieces that can be late but never early, so the least delayed piece shows
 * when the recording began, and counting samples does the rest.
 *
 * @property sampleRate Samples per second of the microphone. Type: Int
 */
class CaptureClock(private val sampleRate: Int) {

    private var samples = 0L
    private var startNanos = Long.MAX_VALUE

    /**
     * @param count Samples in the piece that just arrived. Type: Int
     * @param arrivalNanos When it arrived, on the system's monotonic clock. Type: Long
     * @return When its last sample was recorded, on the same clock. Type: Long
     */
    fun onSamples(count: Int, arrivalNanos: Long): Long {
        samples += count
        val lengthNanos = samples * NANOS_PER_SECOND / sampleRate
        val impliedStart = arrivalNanos - lengthNanos
        // Far later than expected means samples were lost, not that this piece was slow.
        if (impliedStart < startNanos || impliedStart > startNanos + LONGEST_LATENESS_NANOS) startNanos = impliedStart
        return startNanos + lengthNanos
    }

    private companion object {
        const val NANOS_PER_SECOND = 1_000_000_000L
        const val LONGEST_LATENESS_NANOS = 500_000_000L
    }
}
