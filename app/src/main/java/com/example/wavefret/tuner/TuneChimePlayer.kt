package com.example.wavefret.tuner

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack

/**
 * Plays the tuner's chimes at the media volume, so they are heard even when
 * the phone is on vibrate. Each is synthesised once and replayed.
 *
 * Thin wrapper over AudioTrack, verified on-device.
 */
class TuneChimePlayer {

    private val audioTracks = TuneChime.entries.associateWith(::trackFor)

    /**
     * @param chime Which signal to give. Type: TuneChime
     * @return Unit
     */
    fun play(chime: TuneChime) = audioTracks.getValue(chime).run {
        stop()
        reloadStaticData()
        play()
    }

    /**
     * @return Unit
     */
    fun release() = audioTracks.values.forEach(AudioTrack::release)

    /**
     * @param chime A signal. Type: TuneChime
     * @return A track loaded with it. Type: AudioTrack
     */
    private fun trackFor(chime: TuneChime): AudioTrack {
        val samples = chime.samples()
        return AudioTrack.Builder()
            .setAudioAttributes(ATTRIBUTES)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(TuneChime.SAMPLE_RATE_HZ)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * Short.SIZE_BYTES)
            .build()
            .also { it.write(samples, 0, samples.size) }
    }

    companion object {
        /** Media, not notification: a phone on vibrate mutes the latter. Type: AudioAttributes */
        internal val ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }
}
