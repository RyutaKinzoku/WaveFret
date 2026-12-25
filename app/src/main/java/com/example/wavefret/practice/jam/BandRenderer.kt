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
 * Turns the band's parts into sound, piece by piece. Each piece is
 * exactly as long as its beats and whatever still rings carries over into the next,
 * so the pieces join into music that never stops or drifts.
 *
 * On the phone's own speaker the low end is taken out: that speaker can't
 * play it anyway, and it is where the microphone listens for the player.
 * The band's bassist, who only plays while the player listens, gets
 * overtones instead, from which the ear fills in the note.
 *
 * @property sampleRate Samples per second. Type: Int
 * @param isOnSpeaker True when the band plays through the phone's speaker, false for headphones. Type: Boolean
 */
class BandRenderer(private val sampleRate: Int, private val isOnSpeaker: Boolean) {

    private val drums = DrumSynthesizer(sampleRate)
    private val keys = KeysSynthesizer(sampleRate)
    private val bass = PluckedStringSynthesizer()
    private val lowCut = if (isOnSpeaker) BiquadFilter.highPass(SPEAKER_LOW_CUT_HZ, sampleRate) else null
    private val speakerBass = if (isOnSpeaker) SpeakerBass(sampleRate) else null
    private val keysNotes = HashMap<Triple<KeysSound, Int, Int>, FloatArray>()
    private var bandRinging = FloatArray(0)
    private var bassRinging = FloatArray(0)

    /**
     * @param parts The band's parts. Type: List<BandPart>
     * @param pulse Tempo and swing. Type: Pulse
     * @param steps How long the piece is, in half beats. Type: Int
     * @return That piece's sound as PCM samples in -1..1. Type: FloatArray
     */
    fun render(parts: List<BandPart>, pulse: Pulse, steps: Int = Riff.STEPS): FloatArray {
        val pieceSamples = (pulse.secondsAtStep(steps) * sampleRate).roundToInt()
        val (bassParts, bandParts) = parts.partition { it is BandPart.Bass }
        val bandMix = mix(bandParts, pulse, bandRinging, pieceSamples)
        val bassMix = mix(bassParts, pulse, bassRinging, pieceSamples)
        bandRinging = bandMix.copyOfRange(pieceSamples, bandMix.size)
        bassRinging = bassMix.copyOfRange(pieceSamples, bassMix.size)
        if (lowCut == null || speakerBass == null) return FloatArray(pieceSamples) { tanh(bandMix[it] + bassMix[it]) }
        // Limited before the low cut: limiting afterwards would put low tones back in.
        val band = lowCut.process(FloatArray(pieceSamples) { tanh(bandMix[it]) })
        val voicedBass = speakerBass.voice(bassMix.copyOf(pieceSamples))
        return FloatArray(pieceSamples) { (band[it] * SPEAKER_BAND_LEVEL + voicedBass[it]).coerceIn(-1f, 1f) }
    }

    /**
     * @param parts Parts to play together. Type: List<BandPart>
     * @param pulse Tempo and swing. Type: Pulse
     * @param ringing What still rings from the piece before. Type: FloatArray
     * @param pieceSamples Length of the piece. Type: Int
     * @return Them mixed, with room at the end for what rings on. Type: FloatArray
     */
    private fun mix(parts: List<BandPart>, pulse: Pulse, ringing: FloatArray, pieceSamples: Int): FloatArray {
        val mix = ringing.copyOf(pieceSamples + (LONGEST_TAIL_SECONDS * sampleRate).toInt())
        parts.forEach { part ->
            val (sound, level) = soundOf(part, pulse)
            val start = (pulse.secondsAtSlot(part.slot) * sampleRate).roundToInt()
            for (index in 0 until minOf(sound.size, mix.size - start)) mix[start + index] += sound[index] * level
        }
        return mix
    }

    /**
     * @param part One of the band's sounds. Type: BandPart
     * @param pulse Tempo and swing. Type: Pulse
     * @return Its samples and how loud to mix them. Type: Pair<FloatArray, Float>
     */
    private fun soundOf(part: BandPart, pulse: Pulse): Pair<FloatArray, Float> = when (part) {
        is BandPart.Drum -> drums.hit(part.sound) to part.level * (if (isOnSpeaker) SPEAKER_DRUM_BOOST else 1f)
        is BandPart.Keys -> {
            val seconds = part.lengthSlots * pulse.beatSeconds / Pulse.SLOTS_PER_BEAT
            keysNotes.getOrPut(Triple(part.sound, part.midiNumber, (seconds * MILLIS_PER_SECOND).roundToInt())) {
                keys.note(part.sound, part.midiNumber, seconds)
            } to part.level
        }
        is BandPart.Bass -> {
            val seconds = part.note.lengthSteps * pulse.beatSeconds / Riff.STEPS_PER_BEAT * HELD_SHARE
            val sampleCount = (seconds * sampleRate).toInt()
            bass.pluck(NoteMapper.frequencyOf(part.note.midiNumber), sampleCount, sampleRate, strokeIndex = part.slot) to BASS_LEVEL
        }
    }

    private companion object {
        const val SPEAKER_LOW_CUT_HZ = 500.0
        const val SPEAKER_BAND_LEVEL = 0.75f

        /** The low cut takes most of the drums with it, and they carry the beat. */
        const val SPEAKER_DRUM_BOOST = 2.2f
        const val LONGEST_TAIL_SECONDS = 2.0
        const val MILLIS_PER_SECOND = 1_000
        const val BASS_LEVEL = 0.75f

        /** A bassist lets go just before the next note, which is what makes a line groove. */
        const val HELD_SHARE = 0.92
    }
}
