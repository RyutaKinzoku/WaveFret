package com.example.wavefret.practice.jam

import com.example.wavefret.common.audio.AudioRecordPcmSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

/**
 * Lets a screen be started from the bass, as the jam is. Glue around the
 * tested [BassListener] and [TuneUpCheck]; verified on-device.
 */
object OpenEPluck {

    private const val SAMPLE_RATE_HZ = 44_100
    private const val NANOS_PER_SECOND = 1e9

    /** Narrower than in the jam, because here an F or a D sharp may be the player trying the riff. Type: Double */
    const val OUT_OF_TUNE_CENTS = 60.0

    /**
     * Opens the microphone while collected. A string already ringing doesn't
     * count: it first waits for a moment of quiet.
     *
     * @return What each steady pluck showed. Type: Flow<TuneUp>
     */
    fun stream(): Flow<TuneUp> = flow {
        val listener = BassListener(SAMPLE_RATE_HZ)
        val check = TuneUpCheck(needsQuietFirst = true, OUT_OF_TUNE_CENTS)
        AudioRecordPcmSource(SAMPLE_RATE_HZ, BassListener.SAMPLES_PER_READING).audioBufferStream().collect { samples ->
            listener.hear(samples, System.nanoTime() / NANOS_PER_SECOND)
            emit(check.onPitch(listener.pitchHz()))
        }
    }.filter { it != TuneUp.Waiting }.flowOn(Dispatchers.Default)
}
