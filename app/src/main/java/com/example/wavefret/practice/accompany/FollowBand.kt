package com.example.wavefret.practice.accompany

import com.example.wavefret.common.audio.AcousticGuitarSynthesizer
import com.example.wavefret.common.audio.BiquadFilter
import com.example.wavefret.common.audio.DrumSound
import com.example.wavefret.common.audio.DrumSynthesizer
import kotlin.math.abs

/**
 * What the player follows, one bar at a time: a count, and a guitarist
 * strumming the chords. Through the speaker the guitar loses its lows, so
 * that the microphone can tell it from the bass.
 *
 * @property run The chords and their speed. Type: FollowRun
 * @property isOnSpeaker Whether the microphone can hear it. Type: Boolean
 * @property sampleRate Samples per second. Type: Int
 */
class FollowBand(private val run: FollowRun, private val isOnSpeaker: Boolean, private val sampleRate: Int) {

    private val drums = DrumSynthesizer(sampleRate)
    private val guitar = AcousticGuitarSynthesizer(sampleRate)

    /** Beats of a bar on which the guitar is strummed. */
    private val strumBeats = if (run.beatsPerBar % 2 == 0) listOf(0, run.beatsPerBar / 2) else (0 until run.beatsPerBar).toList()

    /** Every chord's strum, made before the first bar sounds so that none is ever late. */
    private val strums: Map<ChordSymbol, FloatArray> by lazy { run.chords.distinct().associateWith(::strumOf) }
    private val beatSeconds = 60.0 / run.tempoBpm

    /** Where each bar starts, in samples, so that rounding never adds up. */
    private fun startOfBar(bar: Int): Int = (bar * run.beatsPerBar * beatSeconds * sampleRate).toInt()

    /**
     * @param bar Bar to make, 0 being the count-in. Type: Int
     * @return Its sound. Type: FloatArray
     */
    fun bar(bar: Int): FloatArray {
        val strums = strums
        val sound = FloatArray(startOfBar(bar + 1) - startOfBar(bar))
        val chord = run.chords.getOrNull(bar - 1)
        for (beat in 0 until run.beatsPerBar) {
            val start = (beat * beatSeconds * sampleRate).toInt()
            val isCount = chord == null || beat == 0
            add(sound, start, drums.hit(if (isCount) DrumSound.RIM else DrumSound.CLOSED_HAT), if (beat == 0) ACCENT_LEVEL else BEAT_LEVEL)
            if (chord != null && beat in strumBeats) add(sound, start, strums.getValue(chord), if (beat == 0) STRUM_LEVEL else SOFT_STRUM_LEVEL)
        }
        return sound
    }

    /**
     * @param chord A chord. Type: ChordSymbol
     * @return It strummed once, ringing until the next strum. Type: FloatArray
     */
    private fun strumOf(chord: ChordSymbol): FloatArray {
        val ringing = guitar.strum(
            AcousticGuitarSynthesizer.shapeOf(chord.rootPitchClass, chord.kind.semitones),
            beatSeconds * run.beatsPerBar / strumBeats.size
        )
        if (!isOnSpeaker) return ringing
        // The strings of a chord repeat together at its low root, so even faint lows read as a bass: cut twice as steeply
        val cut = (1..2).fold(ringing) { sound, _ -> BiquadFilter.highPass(SPEAKER_LOW_CUT_HZ, sampleRate).process(sound) }
        val peak = cut.maxOf { abs(it) }
        return FloatArray(cut.size) { cut[it] / peak }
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
        const val ACCENT_LEVEL = 0.6f
        const val BEAT_LEVEL = 0.3f
        const val STRUM_LEVEL = 0.38f
        const val SOFT_STRUM_LEVEL = 0.26f
        const val SPEAKER_LOW_CUT_HZ = 650.0
    }
}
