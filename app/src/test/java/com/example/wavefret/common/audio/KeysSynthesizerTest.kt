package com.example.wavefret.common.audio

import com.example.wavefret.common.music.NoteMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class KeysSynthesizerTest {

    private val sampleRate = 44_100
    private val keys = KeysSynthesizer(sampleRate)

    private fun pitchOf(samples: FloatArray) =
        YinPitchDetector().detectPitch(samples.copyOfRange(4_000, 8_096), sampleRate)?.let(NoteMapper::midiNumberOf)

    @Test
    fun everyKeyboardSoundPlaysTheNoteAskedFor() {
        KeysSound.entries.forEach { sound ->
            assertEquals("$sound", 64, pitchOf(keys.note(sound, midiNumber = 64, seconds = 0.5)))
        }
    }

    @Test
    fun aNoteLastsAsLongAsAskedPlusAShortReleaseAndEndsSilent() {
        val note = keys.note(KeysSound.ELECTRIC_PIANO, midiNumber = 60, seconds = 0.25)

        assertTrue("lasted ${note.size}", note.size in sampleRate / 4..sampleRate / 4 + sampleRate / 5)
        assertTrue(abs(note.last()) < 0.001f)
        assertTrue(note.maxOf { abs(it) } <= 1f)
    }

    @Test
    fun thePianoFadesWhileThePadHolds() {
        fun lateToEarly(sound: KeysSound): Double {
            val note = keys.note(sound, midiNumber = 60, seconds = 1.0)
            fun level(from: Int) = (from until from + 4_000).sumOf { note[it].toDouble() * note[it] }
            return level(38_000) / level(8_000)
        }

        assertTrue(lateToEarly(KeysSound.ELECTRIC_PIANO) < 0.5)
        assertTrue(lateToEarly(KeysSound.PAD) > 0.6)
    }
}
