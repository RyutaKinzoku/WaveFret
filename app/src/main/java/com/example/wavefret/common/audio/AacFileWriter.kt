package com.example.wavefret.common.audio

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * Writes sound as an .m4a file, which phones and chat apps play and which
 * is about a tenth the size of the sound itself. The sound is taken piece by
 * piece, so a long song never has to fit in memory.
 *
 * Android framework glue (MediaCodec and MediaMuxer); every phone has an AAC encoder.
 *
 * @property sampleRate Samples per second of the sound. Type: Int
 */
class AacFileWriter(private val sampleRate: Int) {

    /**
     * Stops at once if the calling coroutine is cancelled, and then leaves no file.
     *
     * @param sounds Mono samples in -1..1, one piece after another; values outside are clipped. Type: Flow<FloatArray>
     * @param file Where to. Type: File
     * @return Unit
     * @throws IOException If the phone can't write or encode it.
     */
    @Throws(IOException::class)
    suspend fun write(sounds: Flow<FloatArray>, file: File) {
        var isWritten = false
        try {
            val encoding = Encoding(sampleRate, file)
            try {
                sounds.collect { samples -> encoding.add(samples) }
                encoding.finish()
                isWritten = true
            } finally {
                encoding.release()
            }
        } catch (brokenEncoder: IllegalStateException) {
            // A cancelled coroutine is one of these too, and must stay one
            currentCoroutineContext().ensureActive()
            throw IOException("The sound could not be encoded", brokenEncoder)
        } finally {
            if (!isWritten) file.delete()
        }
    }

    /**
     * One file being written.
     *
     * @param sampleRate Samples per second. Type: Int
     * @param file Where to. Type: File
     */
    private class Encoding(private val sampleRate: Int, file: File) {

        private val muxer = MediaMuxer(file.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        private val encoder = try {
            MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        } catch (noEncoder: IOException) {
            muxer.release()
            throw noEncoder
        }
        private val encoded = MediaCodec.BufferInfo()
        private var track = NO_TRACK
        private var samplesAdded = 0L

        init {
            val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 1).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, BITS_PER_SECOND)
            }
            try {
                encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                encoder.start()
            } catch (refused: IllegalStateException) {
                release()
                throw refused
            }
        }

        /**
         * @param samples The next piece of sound. Type: FloatArray
         * @return Unit
         */
        suspend fun add(samples: FloatArray) {
            var added = 0
            while (added < samples.size) added += addSome(samples, added)
        }

        /** Writes what the encoder still holds and closes the file. */
        suspend fun finish() {
            addSome(FloatArray(0), 0)
            while (!writeEncoded(WAIT_MICROS)) currentCoroutineContext().ensureActive()
            muxer.stop()
        }

        /** Lets go of the phone's encoder. */
        fun release() {
            encoder.release()
            muxer.release()
        }

        /**
         * @param samples Sound; none at all ends the file. Type: FloatArray
         * @param from First sample to add. Type: Int
         * @return How many were added. Type: Int
         */
        private suspend fun addSome(samples: FloatArray, from: Int): Int {
            while (true) {
                currentCoroutineContext().ensureActive()
                val index = encoder.dequeueInputBuffer(WAIT_MICROS)
                if (index < 0) {
                    // It takes no more until what is ready has been taken away
                    writeEncoded(WAIT_MICROS)
                    continue
                }
                val buffer = requireNotNull(encoder.getInputBuffer(index)).order(ByteOrder.nativeOrder())
                buffer.clear()
                val count = minOf(samples.size - from, buffer.remaining() / BYTES_PER_SAMPLE)
                for (at in from until from + count) buffer.putShort((samples[at].coerceIn(-1f, 1f) * Short.MAX_VALUE).roundToInt().toShort())
                val flags = if (samples.isEmpty()) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0
                encoder.queueInputBuffer(index, 0, count * BYTES_PER_SAMPLE, samplesAdded * MICROS_PER_SECOND / sampleRate, flags)
                samplesAdded += count
                if (samples.isNotEmpty()) writeEncoded(NO_WAIT)
                return count
            }
        }

        /**
         * @param waitMicros How long to wait for more; waiting after every piece would take longer than the encoding. Type: Long
         * @return True once the encoder has nothing more to give, ever. Type: Boolean
         */
        private fun writeEncoded(waitMicros: Long): Boolean {
            while (true) {
                val index = encoder.dequeueOutputBuffer(encoded, waitMicros)
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    track = muxer.addTrack(encoder.outputFormat)
                    muxer.start()
                } else if (index >= 0) {
                    writePiece(requireNotNull(encoder.getOutputBuffer(index)))
                    encoder.releaseOutputBuffer(index, false)
                    if (encoded.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return true
                } else {
                    return false
                }
            }
        }

        /**
         * @param buffer What the encoder made, as [encoded] says. Type: ByteBuffer
         * @return Unit
         */
        private fun writePiece(buffer: ByteBuffer) {
            // How to decode it is already in the track's format
            val isSound = encoded.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0
            if (isSound && encoded.size > 0) muxer.writeSampleData(track, buffer, encoded)
        }
    }

    private companion object {
        const val NO_TRACK = -1
        const val BITS_PER_SECOND = 128_000
        const val BYTES_PER_SAMPLE = 2
        const val NO_WAIT = 0L
        const val WAIT_MICROS = 5_000L
        const val MICROS_PER_SECOND = 1_000_000L
    }
}
