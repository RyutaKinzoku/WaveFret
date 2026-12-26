package com.example.wavefret.practice.accompany

import com.example.wavefret.common.audio.DrumSound
import com.example.wavefret.common.audio.DrumSynthesizer
import com.example.wavefret.common.audio.KeysSound
import com.example.wavefret.common.audio.KeysSynthesizer

/**
 * What the player follows, one bar at a time: a count, and with headphones
 * the chords as well. Through the speaker the microphone would hear the
 * chords' own roots and take them for the bass, so there it only counts.
 *
 * @property run The chords and their speed. Type: FollowRun
 * @property playsChords Whether to play the chords too. Type: Boolean
 * @property sampleRate Samples per second. Type: Int
 */
class FollowBand(private val run: FollowRun, private val playsChords: Boolean, private val sampleRate: Int) {

    private val drums = DrumSynthesizer(sampleRate)
    private val keys = KeysSynthesizer(sampleRate)
    private val beatSeconds = 60.0 / run.tempoBpm

    /** Where each bar starts, in samples, so that rounding never adds up. */
    private fun startOfBar(bar: Int): Int = (bar * run.beatsPerBar * beatSeconds * sampleRate).toInt()

    /**
     * @param bar Bar to make, 0 being the count-in. Type: Int
     * @return Its sound. Type: FloatArray
     */
    fun bar(bar: Int): FloatArray {
        val sound = FloatArray(startOfBar(bar + 1) - startOfBar(bar))
        val chord = run.chords.getOrNull(bar - 1)
        for (beat in 0 until run.beatsPerBar) {
            val start = (beat * beatSeconds * sampleRate).toInt()
            val isCount = chord == null || beat == 0
            add(sound, start, drums.hit(if (isCount) DrumSound.RIM else DrumSound.CLOSED_HAT), if (beat == 0) ACCENT_LEVEL else BEAT_LEVEL)
            if (chord == null || !playsChords) continue
            for (semitones in chord.kind.semitones) {
                val midi = LOWEST_CHORD_MIDI + (chord.rootPitchClass + semitones - LOWEST_CHORD_MIDI).mod(PITCH_CLASSES)
                add(sound, start, keys.note(KeysSound.ELECTRIC_PIANO, midi, beatSeconds * HELD_SHARE), CHORD_LEVEL)
            }
        }
        return sound
    }

    /**
     * @param sound Bar being made. Type: FloatArray
     * @param start Sample to begin at. Type: Int
     * @param part Sound to add, cut at the end of the bar. Type: FloatArray
     * @param level How loud. Type: Float
     * @return Unit
     */
    private fun add(sound: FloatArray, start: Int, part: FloatArray, level: Float) {
        for (index in 0 until minOf(part.size, sound.size - start)) sound[start + index] += part[index] * level
    }

    private companion object {
        const val PITCH_CLASSES = 12
        const val LOWEST_CHORD_MIDI = 55
        const val HELD_SHARE = 0.7
        const val ACCENT_LEVEL = 0.6f
        const val BEAT_LEVEL = 0.3f
        const val CHORD_LEVEL = 0.12f
    }
}
