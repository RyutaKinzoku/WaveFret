package com.example.wavefret.common.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTimestamp
import android.media.AudioTrack
import kotlinx.coroutines.delay

/**
 * Plays music that is still being made, without gaps, and knows which
 * moment of it can be heard right now.
 *
 * Thin wrapper over a streaming AudioTrack around the tested
 * [PlaybackClock]; verified on-device.
 *
 * @property sampleRate Samples per second. Type: Int
 * @param bufferSeconds Music kept waiting in the speaker's buffer. Type: Double
 */
class MusicStream(private val sampleRate: Int, bufferSeconds: Double) : AutoCloseable {

    private val clock = PlaybackClock(sampleRate)
    private val timestamp = AudioTimestamp()

    private var isClosed = false
    private var hasTimestamps = false
    private var writtenSamples = 0L

    private val audioTrack = AudioTrack.Builder()
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
        )
        .setAudioFormat(
            AudioFormat.Builder().setSampleRate(sampleRate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .setEncoding(AudioFormat.ENCODING_PCM_FLOAT).build()
        )
        .setBufferSizeInBytes(
            maxOf(
                AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT),
                (bufferSeconds * sampleRate).toInt() * BYTES_PER_SAMPLE
            )
        )
        .setTransferMode(AudioTrack.MODE_STREAM)
        .build()
        .apply { play() }

    /**
     * Hands over the next piece; returns once all but the buffer has been
     * played, or at once if the stream was closed.
     *
     * @param samples PCM samples in -1..1. Type: FloatArray
     * @return Unit
     */
    suspend fun write(samples: FloatArray) {
        var written = 0
        while (written < samples.size) {
            val count = writeSome(samples, written) ?: return
            written += count
            if (count == 0) delay(BUFFER_FULL_WAIT_MILLIS)
        }
    }

    /**
     * @param samples PCM samples. Type: FloatArray
     * @param from First one not written yet. Type: Int
     * @return How many fitted in the buffer, or null if the stream is closed or broken. Type: Int?
     */
    @Synchronized
    private fun writeSome(samples: FloatArray, from: Int): Int? {
        if (isClosed) return null
        val count = audioTrack.write(samples, from, minOf(CHUNK_SAMPLES, samples.size - from), AudioTrack.WRITE_NON_BLOCKING)
        if (count < 0) return null
        writtenSamples += count
        readClock()
        return count
    }

    /**
     * @param nanos A moment on the system's monotonic clock. Type: Long
     * @return How far into the music the speaker is then, in seconds, or null while it has not started. Type: Double?
     */
    fun secondsAt(nanos: Long): Double? = clock.secondsAt(nanos)

    /**
     * Waits until everything written has been heard.
     *
     * @return Unit
     */
    suspend fun awaitPlayedOut() {
        while (synchronized(this) { !isClosed && audioTrack.playbackHeadPosition < writtenSamples }) delay(PLAYED_OUT_CHECK_MILLIS)
    }

    /** Silences the music at once. */
    @Synchronized
    override fun close() {
        if (isClosed) return
        isClosed = true
        audioTrack.pause()
        audioTrack.flush()
        audioTrack.release()
    }

    /** @return Unit */
    private fun readClock() {
        if (audioTrack.getTimestamp(timestamp) && timestamp.framePosition > 0) {
            hasTimestamps = true
            clock.onReport(timestamp.framePosition, timestamp.nanoTime)
        } else if (!hasTimestamps && audioTrack.playbackHeadPosition > 0) {
            // Less exact, so only until the first real timestamp: switching back and forth would make time jump.
            clock.onReport(audioTrack.playbackHeadPosition.toLong(), System.nanoTime())
        }
    }

    private companion object {
        const val BYTES_PER_SAMPLE = 4
        const val CHUNK_SAMPLES = 2_048
        const val BUFFER_FULL_WAIT_MILLIS = 10L
        const val PLAYED_OUT_CHECK_MILLIS = 50L
    }
}
