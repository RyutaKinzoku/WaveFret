package com.example.wavefret.common.audio

/**
 * Knows which moment of a stream is coming out of the speaker. The system
 * reports that only now and then, so in between it runs on by itself.
 *
 * @property sampleRate Samples per second of the stream. Type: Int
 */
class PlaybackClock(private val sampleRate: Int) {

    /**
     * @property framePosition Sample that was playing. Type: Long
     * @property atNanos When, on the system's monotonic clock. Type: Long
     */
    private data class Report(val framePosition: Long, val atNanos: Long)

    @Volatile private var latest: Report? = null

    /**
     * @param framePosition Sample coming out of the speaker. Type: Long
     * @param atNanos When, on the system's monotonic clock. Type: Long
     * @return Unit
     */
    fun onReport(framePosition: Long, atNanos: Long) {
        latest = Report(framePosition, atNanos)
    }

    /**
     * @param nanos A moment on the system's monotonic clock. Type: Long
     * @return How far into the stream the speaker is then, in seconds, or null before the first report. Type: Double?
     */
    fun secondsAt(nanos: Long): Double? = latest?.let { it.framePosition.toDouble() / sampleRate + (nanos - it.atNanos) / NANOS_PER_SECOND }

    private companion object {
        const val NANOS_PER_SECOND = 1e9
    }
}
