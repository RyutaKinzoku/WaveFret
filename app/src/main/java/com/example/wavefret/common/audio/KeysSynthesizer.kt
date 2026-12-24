package com.example.wavefret.common.audio

import com.example.wavefret.common.music.NoteMapper
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * Makes keyboard notes from sine waves: an electric piano whose tone
 * mellows as it rings, a held pad, and a small bell.
 *
 * @property sampleRate Samples per second. Type: Int
 */
class KeysSynthesizer(private val sampleRate: Int) {

    /**
     * @param sound Keyboard sound. Type: KeysSound
     * @param midiNumber Pitch as a MIDI note number. Type: Int
     * @param seconds How long the key is held; a short release follows. Type: Double
     * @return The note as PCM samples in -1..1. Type: FloatArray
     */
    fun note(sound: KeysSound, midiNumber: Int, seconds: Double): FloatArray {
        val angularFrequency = 2 * PI * NoteMapper.frequencyOf(midiNumber)
        val heldSamples = (seconds * sampleRate).toInt()
        val releaseSamples = (RELEASE_SECONDS * sampleRate).toInt()
        return FloatArray(heldSamples + releaseSamples) { index ->
            val time = index.toDouble() / sampleRate
            val release = if (index < heldSamples) 1.0 else (1.0 - (index - heldSamples + 1).toDouble() / releaseSamples).pow(2)
            (waveAt(sound, angularFrequency, time) * release * minOf(1.0, time / attackSecondsOf(sound))).toFloat()
        }
    }

    /**
     * @param sound Keyboard sound. Type: KeysSound
     * @param angularFrequency Pitch in radians per second. Type: Double
     * @param time Seconds since the key was struck. Type: Double
     * @return The wave at that moment, before attack and release. Type: Double
     */
    private fun waveAt(sound: KeysSound, angularFrequency: Double, time: Double): Double {
        val phase = angularFrequency * time
        return when (sound) {
            KeysSound.ELECTRIC_PIANO -> {
                val brightness = 1.3 * exp(-time / 0.22)
                (0.85 * sin(phase + brightness * sin(phase)) + 0.1 * sin(7 * phase) * exp(-time / 0.04)) * exp(-time / 0.65)
            }
            KeysSound.PAD -> 0.55 * PAD_VOICES.sumOf { (detune, level) ->
                val voicePhase = phase * detune
                level * (sin(voicePhase) + 0.4 * sin(2 * voicePhase) + 0.15 * sin(3 * voicePhase))
            }
            KeysSound.BELL -> (0.7 * sin(phase) + 0.2 * sin(4 * phase) * exp(-time / 0.08)) * exp(-time / 0.35)
        }
    }

    /**
     * @param sound Keyboard sound. Type: KeysSound
     * @return How long it takes to swell in, in seconds. Type: Double
     */
    private fun attackSecondsOf(sound: KeysSound): Double = if (sound == KeysSound.PAD) 0.12 else 0.003

    private companion object {
        const val RELEASE_SECONDS = 0.09

        /** Three nearly equal pitches with their levels: the slight drift between them sounds warm. */
        val PAD_VOICES = listOf(1.0 to 0.7, 1.0006 to 0.2, 0.9994 to 0.2)
    }
}
