package com.example.wavefret.common.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.annotation.VisibleForTesting

/**
 * Plays the chimes at the media volume, so they are heard even when
 * the phone is on vibrate. Each is synthesised once and replayed.
 *
 * Thin wrapper over AudioTrack, verified on-device.
 */
class ChimePlayer {

    private val audioTracks = Chime.entries.associateWith(::trackFor)

    /**
     * @param chime Which signal to give. Type: Chime
     * @return Unit
     */
    fun play(chime: Chime) {
        onPlay(chime)
        audioTracks.getValue(chime).run {
            // A phone with no free audio output stays silent rather than failing
            if (state != AudioTrack.STATE_INITIALIZED) return
            stop()
            reloadStaticData()
            play()
        }
    }

    /**
     * @return Unit
     */
    fun release() = audioTracks.values.forEach(AudioTrack::release)

    /**
     * @param chime A signal. Type: Chime
     * @return A track loaded with it. Type: AudioTrack
     */
    private fun trackFor(chime: Chime): AudioTrack {
        val samples = chime.samples()
        return AudioTrack.Builder()
            .setAudioAttributes(ATTRIBUTES)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(Chime.SAMPLE_RATE_HZ)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * Short.SIZE_BYTES)
            .build()
            .also { it.write(samples, 0, samples.size) }
    }

    companion object {
        /** Told of every chime; for tests. Type: (Chime) -> Unit */
        @VisibleForTesting
        internal var onPlay: (Chime) -> Unit = {}

        /** Media, not notification: a phone on vibrate mutes the latter. Type: AudioAttributes */
        internal val ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }
}
