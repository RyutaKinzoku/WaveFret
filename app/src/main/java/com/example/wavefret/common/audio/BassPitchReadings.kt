package com.example.wavefret.common.audio

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * What a bass is playing into the microphone, for screens that ask for one
 * note at a time: the pitch of each moment, or the sound itself.
 *
 * @param microphone Where the sound comes from. Type: PcmAudioSource
 */
class BassPitchReadings(microphone: PcmAudioSource = AudioRecordPcmSource(samplesPerBufferCount = CAPTURE_SAMPLES)) {

    private val audioSource = SlidingWindowAudioSource(microphone, WINDOW_SAMPLES, HOP_SAMPLES)
    private val pitchDetector = LowPassFilteredPitchDetector(
        lowPassFilter = LowPassFilter(cutoffHz = PITCH_ANALYSIS_CUTOFF_HZ),
        innerPitchDetector = DecimatingPitchDetector(YinPitchDetector())
    )

    /** Samples per second of [sound]. Type: Int */
    val sampleRateHz: Int get() = audioSource.sampleRateHz

    /** @return Each window of sound, or null while no plucked string rings. Type: Flow<FloatArray?> */
    fun sound(): Flow<FloatArray?> = PluckGate().let { gate -> audioSource.audioBufferStream().map { window -> window.takeIf(gate::hasSignal) } }

    /** @return The pitch in each window, in Hz, or null for silence or no clear one. Type: Flow<Double?> */
    fun pitches(): Flow<Double?> = sound().map { window -> window?.let { pitchDetector.detectPitch(it, sampleRateHz) } }

    private companion object {
        const val CAPTURE_SAMPLES = 1024
        const val WINDOW_SAMPLES = 4096
        const val HOP_SAMPLES = 2048
        const val PITCH_ANALYSIS_CUTOFF_HZ = 1000.0
    }
}
