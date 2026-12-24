package com.example.wavefret.practice.jam

import com.example.wavefret.common.audio.PluckedStringSynthesizer
import com.example.wavefret.common.music.NoteMapper
import kotlin.math.pow
import kotlin.random.Random

/**
 * Plays a whole jam without a phone: the band comes out of a loudspeaker, a
 * simulated bassist answers it, and the microphone hears both, late.
 *
 * @property session The jam. Type: JamSession
 * @property sampleRate Samples per second of speaker and microphone. Type: Int
 * @property delaySeconds How late the phone hears everything, which the app isn't told. Type: Double
 * @property bandLoudness Level of the band at the microphone. Type: Double
 * @property bassist Decides what is played for a note: a MIDI number, or null for nothing. Type: (RiffNote, Riff) -> Int?
 */
class SimulatedPhone(
    private val session: JamSession,
    private val sampleRate: Int,
    private val delaySeconds: Double,
    private val bandLoudness: Double,
    private val bassist: (RiffNote, Riff) -> Int?
) {
    private val random = Random(8)
    private val microphone = FloatArray(MOST_SECONDS * sampleRate) { random.nextDouble(-0.001, 0.001).toFloat() }

    /** Every turn the band played, in order. Type: List<Turn> */
    val turns = mutableListOf<Turn>()

    /** @return Seconds the jam lasted. Type: Double */
    fun playToTheEnd(): Double {
        var played = 0
        var heard = 0
        while (true) {
            val startSeconds = played.toDouble() / sampleRate
            val audio = session.nextAudio() ?: return startSeconds
            mixIn(audio.samples, startSeconds + delaySeconds, bandLoudness.toFloat())
            audio.turn?.let { turn ->
                turns += turn
                if (turn.isPlayersTurn) playBass(turn, startSeconds)
            }
            played += audio.samples.size
            // The next piece is asked for while the end of this one is still in the speaker's buffer.
            while (heard + BassListener.SAMPLES_PER_READING < played - BUFFER_SECONDS * sampleRate) {
                heard += BassListener.SAMPLES_PER_READING
                session.hear(microphone.copyOfRange(heard - BassListener.SAMPLES_PER_READING, heard), heard.toDouble() / sampleRate)
            }
        }
    }

    /**
     * @param turn The player's turn. Type: Turn
     * @param startSeconds When it starts. Type: Double
     * @return Unit
     */
    private fun playBass(turn: Turn, startSeconds: Double) = turn.riff.notes.forEach { note ->
        val midi = bassist(note, turn.riff) ?: return@forEach
        val held = turn.pulse.secondsAtStep(note.step + note.lengthSteps) - turn.pulse.secondsAtStep(note.step)
        val pitch = NoteMapper.frequencyOf(midi) * 2.0.pow(random.nextDouble(-10.0, 10.0) / 1_200)
        val pluck = PluckedStringSynthesizer(random.nextLong()).pluck(pitch, (held * random.nextDouble(0.8, 1.0) * sampleRate).toInt(), sampleRate)
        val at = startSeconds + turn.pulse.secondsAtStep(note.step) + random.nextDouble(-0.025, 0.025) + delaySeconds
        mixIn(pluck, at, (BASS_LOUDNESS * random.nextDouble(0.5, 1.0)).toFloat())
    }

    /**
     * @param sound What is heard. Type: FloatArray
     * @param atSeconds When. Type: Double
     * @param level How loud. Type: Float
     * @return Unit
     */
    private fun mixIn(sound: FloatArray, atSeconds: Double, level: Float) {
        val start = (maxOf(0.0, atSeconds) * sampleRate).toInt()
        for (index in 0 until minOf(sound.size, microphone.size - start)) microphone[start + index] += sound[index] * level
    }

    private companion object {
        const val MOST_SECONDS = 420
        const val BUFFER_SECONDS = 0.6
        const val BASS_LOUDNESS = 0.08
    }
}
