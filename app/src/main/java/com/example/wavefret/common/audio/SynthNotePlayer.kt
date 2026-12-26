package com.example.wavefret.common.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/**
 * Plays notes on a synthesized bass through the speaker, each at its start
 * time, with silence between them.
 *
 * Android framework glue (streaming AudioTrack) around the tested
 * [PluckedStringSynthesizer]; verified on-device.
 *
 * @property synthesizer Makes each note's sound. Type: PluckedStringSynthesizer
 */
class SynthNotePlayer(private val synthesizer: PluckedStringSynthesizer = PluckedStringSynthesizer()) {

    /**
     * Plays until the last note ends or the calling coroutine is cancelled,
     * which silences it at once.
     *
     * @param notes Notes in order of their start times. Type: List<SynthNote>
     * @param onNoteStart Called on the main thread with each note's position in [notes] as it starts. Type: (Int) -> Unit
     * @return Unit
     */
    suspend fun play(notes: List<SynthNote>, onNoteStart: (Int) -> Unit = {}) = withContext(Dispatchers.Default) {
        val minimumBufferBytes = AudioTrack.getMinBufferSize(SAMPLE_RATE_HZ, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        val audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE_HZ)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .build()
            )
            .setBufferSizeInBytes(minimumBufferBytes * BUFFER_SIZE_MULTIPLE)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        try {
            audioTrack.play()
            var writtenMillis = 0L
            // The next notes are made while this one plays, so a long note never leaves a gap.
            val sounds = notes.asFlow().withIndex().map { (position, note) ->
                val sampleCount = (note.durationMillis * SAMPLE_RATE_HZ / MILLIS_PER_SECOND).toInt()
                synthesizer.pluckTogether(listOf(note.frequencyHz) + note.chordHz, sampleCount, SAMPLE_RATE_HZ, strokeIndex = position)
            }.buffer(NOTES_MADE_AHEAD)
            sounds.withIndex().collect { (position, samples) ->
                val note = notes[position]
                val restMillis = note.startMillis - writtenMillis
                if (restMillis > 0) writeInChunks(audioTrack, FloatArray((restMillis * SAMPLE_RATE_HZ / MILLIS_PER_SECOND).toInt()))
                writtenMillis = note.startMillis + note.durationMillis
                withContext(Dispatchers.Main) { onNoteStart(position) }
                writeInChunks(audioTrack, samples)
            }
            delay(minimumBufferBytes * BUFFER_SIZE_MULTIPLE / BYTES_PER_SAMPLE * MILLIS_PER_SECOND / SAMPLE_RATE_HZ)
        } finally {
            audioTrack.pause()
            audioTrack.flush()
            audioTrack.release()
        }
    }

    /**
     * Writes samples a little at a time, so stopping takes effect quickly.
     *
     * @param audioTrack Track being played. Type: AudioTrack
     * @param samples Sound to write. Type: FloatArray
     * @return Unit
     */
    private suspend fun writeInChunks(audioTrack: AudioTrack, samples: FloatArray) {
        var written = 0
        while (written < samples.size) {
            coroutineContext.ensureActive()
            val chunkSize = minOf(CHUNK_SAMPLES, samples.size - written)
            val writtenNow = audioTrack.write(samples, written, chunkSize, AudioTrack.WRITE_BLOCKING)
            if (writtenNow <= 0) return
            written += writtenNow
        }
    }

    private companion object {
        const val SAMPLE_RATE_HZ = 44_100
        const val MILLIS_PER_SECOND = 1_000L
        const val BUFFER_SIZE_MULTIPLE = 2
        const val BYTES_PER_SAMPLE = 4
        const val CHUNK_SAMPLES = 2_205
        const val NOTES_MADE_AHEAD = 2
    }
}
