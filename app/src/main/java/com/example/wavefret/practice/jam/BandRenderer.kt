package com.example.wavefret.practice.jam

import com.example.wavefret.common.audio.BiquadFilter
import com.example.wavefret.common.audio.DrumSynthesizer
import com.example.wavefret.common.audio.KeysSound
import com.example.wavefret.common.audio.KeysSynthesizer
import com.example.wavefret.common.audio.PluckedStringSynthesizer
import com.example.wavefret.common.music.NoteMapper
import kotlin.math.roundToInt
import kotlin.math.tanh

/**
 * Turns the band's parts into sound, one riff at a time. Each piece is
 * exactly a riff long and whatever still rings carries over into the next,
 * so the pieces join into music that never stops or drifts.
 *
 * On the phone's own speaker the low end is taken out: that speaker can't
 * play it anyway, and it is where the microphone listens for the player.
 *
 * @property sampleRate Samples per second. Type: Int
 * @param isOnSpeaker True when the band plays through the phone's speaker, false for headphones. Type: Boolean
 */
class BandRenderer(private val sampleRate: Int, isOnSpeaker: Boolean) {

    private val drums = DrumSynthesizer(sampleRate)
    private val keys = KeysSynthesizer(sampleRate)
    private val bass = PluckedStringSynthesizer()
    private val lowCut = if (isOnSpeaker) BiquadFilter.highPass(SPEAKER_LOW_CUT_HZ, sampleRate) else null
    private val keysNotes = HashMap<Triple<KeysSound, Int, Int>, FloatArray>()
    private var stillRinging = FloatArray(0)

    /**
     * @param parts The band's parts for one riff. Type: List<BandPart>
     * @param pulse Tempo and swing. Type: Pulse
     * @return That riff's sound as PCM samples in -1..1. Type: FloatArray
     */
    fun render(parts: List<BandPart>, pulse: Pulse): FloatArray {
        val riffSamples = (pulse.riffSeconds * sampleRate).roundToInt()
        val mix = stillRinging.copyOf(riffSamples + (LONGEST_TAIL_SECONDS * sampleRate).toInt())
        parts.forEach { part ->
            val (sound, level) = soundOf(part, pulse)
            val start = (pulse.secondsAtSlot(part.slot) * sampleRate).roundToInt()
            for (index in 0 until minOf(sound.size, mix.size - start)) mix[start + index] += sound[index] * level
        }
        stillRinging = mix.copyOfRange(riffSamples, mix.size)
        // Limited before the low cut: limiting afterwards would put low tones back in.
        val limited = FloatArray(riffSamples) { index -> tanh(mix[index]) }
        val audible = lowCut?.process(limited) ?: limited
        return FloatArray(riffSamples) { index -> audible[index].coerceIn(-1f, 1f) }
    }

    /**
     * @param part One of the band's sounds. Type: BandPart
     * @param pulse Tempo and swing. Type: Pulse
     * @return Its samples and how loud to mix them. Type: Pair<FloatArray, Float>
     */
    private fun soundOf(part: BandPart, pulse: Pulse): Pair<FloatArray, Float> = when (part) {
        is BandPart.Drum -> drums.hit(part.sound) to part.level
        is BandPart.Keys -> {
            val seconds = part.lengthSlots * pulse.beatSeconds / Pulse.SLOTS_PER_BEAT
            keysNotes.getOrPut(Triple(part.sound, part.midiNumber, (seconds * MILLIS_PER_SECOND).roundToInt())) {
                keys.note(part.sound, part.midiNumber, seconds)
            } to part.level
        }
        is BandPart.Bass -> {
            val seconds = part.note.lengthSteps * pulse.beatSeconds / Riff.STEPS_PER_BEAT * HELD_SHARE
            bass.pluck(NoteMapper.frequencyOf(part.note.midiNumber), (seconds * sampleRate).toInt(), sampleRate) to BASS_LEVEL
        }
    }

    private companion object {
        const val SPEAKER_LOW_CUT_HZ = 500.0
        const val LONGEST_TAIL_SECONDS = 2.0
        const val MILLIS_PER_SECOND = 1_000
        const val BASS_LEVEL = 0.75f

        /** A bassist lets go just before the next note, which is what makes a line groove. */
        const val HELD_SHARE = 0.92
    }
}
