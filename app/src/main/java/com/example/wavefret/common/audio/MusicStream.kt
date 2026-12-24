package com.example.wavefret.common.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTimestamp
import android.media.AudioTrack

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

    @Volatile private var isClosed = false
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
    fun write(samples: FloatArray) {
        var written = 0
        while (written < samples.size && !isClosed) {
            val count = audioTrack.write(samples, written, minOf(CHUNK_SAMPLES, samples.size - written), AudioTrack.WRITE_BLOCKING)
            if (count <= 0) return
            written += count
            writtenSamples += count
            readClock()
        }
    }

    /**
     * @param nanos A moment on the system's monotonic clock. Type: Long
     * @return How far into the music the speaker is then, in seconds, or null while it has not started. Type: Double?
     */
    fun secondsAt(nanos: Long): Double? = clock.secondsAt(nanos)

    /** @return True once everything written has been heard. Type: Boolean */
    fun hasPlayedOut(): Boolean = (secondsAt(System.nanoTime()) ?: 0.0) * sampleRate >= writtenSamples

    /** Silences the music at once. */
    override fun close() {
        isClosed = true
        audioTrack.pause()
        audioTrack.flush()
        audioTrack.release()
    }

    /** @return Unit */
    private fun readClock() {
        if (audioTrack.getTimestamp(timestamp) && timestamp.framePosition > 0) clock.onReport(timestamp.framePosition, timestamp.nanoTime)
        else if (audioTrack.playbackHeadPosition > 0) clock.onReport(audioTrack.playbackHeadPosition.toLong(), System.nanoTime())
    }

    private companion object {
        const val BYTES_PER_SAMPLE = 4
        const val CHUNK_SAMPLES = 2_048
    }
}
