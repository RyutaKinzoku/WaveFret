package com.example.wavefret.common.audio

import com.example.wavefret.common.music.NoteMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Several strings at once: every note must be there, not only the lowest. */
class ChordDetectorTest {

    private val detector = ChordDetector()

    /** The strings plucked together, [spreadSamples] apart, a moment after the attack. */
    private fun soundOf(midis: List<Int>, ringing: Int? = null, spreadSamples: Int = 0): FloatArray {
        val sound = FloatArray(SKIPPED + WINDOW)
        midis.forEachIndexed { index, midi ->
            val note = PluckedStringSynthesizer().pluck(NoteMapper.frequencyOf(midi), sound.size, SAMPLE_RATE, index)
            for (at in index * spreadSamples until sound.size) sound[at] += note[at - index * spreadSamples] * 0.1f
        }
        ringing?.let { midi ->
            val note = PluckedStringSynthesizer().pluck(NoteMapper.frequencyOf(midi), sound.size + SAMPLE_RATE, SAMPLE_RATE)
            for (at in sound.indices) sound[at] += note[at + SAMPLE_RATE] * 0.1f
        }
        return sound.copyOfRange(SKIPPED, sound.size)
    }

    private fun hears(expected: List<Int>, played: List<Int>, ringing: Int? = null, spreadSamples: Int = 0) = detector.hears(
        soundOf(played, ringing, spreadSamples), SAMPLE_RATE, expected.map(NoteMapper::frequencyOf), listOfNotNull(ringing?.let(NoteMapper::frequencyOf))
    )

    private val fifth = listOf(31, 38)
    private val tenth = listOf(31, 47)
    private val minorTenth = listOf(33, 48)
    private val major = listOf(31, 38, 47)

    @Test
    fun chordsAreHeard() {
        for (chord in listOf(fifth, tenth, minorTenth, major)) {
            assertTrue("$chord", hears(chord, chord))
            assertTrue("$chord strummed", hears(chord, chord, spreadSamples = 400))
        }
    }

    @Test
    fun aMissingNoteIsNoticed() {
        assertFalse(hears(fifth, listOf(31)))
        assertFalse(hears(tenth, listOf(31)))
        assertFalse(hears(tenth, listOf(47)))
        assertFalse(hears(major, fifth))
        assertFalse(hears(major, tenth))
    }

    @Test
    fun majorIsNotMinor() {
        assertFalse(hears(tenth, listOf(31, 46)))
        assertFalse(hears(listOf(31, 46), tenth))
    }

    @Test
    fun aChordOverARingingNoteIsHeard() {
        assertTrue(hears(listOf(43, 47), listOf(43, 47), ringing = 31))
        assertTrue(hears(tenth, tenth, ringing = 36))
    }

    /** The upper note of an octave only repeats what the lower one already sounds. */
    @Test
    fun whichNotesAreThereIsToldOneByOne() {
        val octaveChord = listOf(31, 43, 47)
        val heard = detector.heardTones(soundOf(listOf(31, 43)), SAMPLE_RATE, octaveChord.map(NoteMapper::frequencyOf))

        assertEquals(listOf(true, null, false), heard)
    }

    private companion object {
        const val SAMPLE_RATE = 44100
        const val WINDOW = 4096
        const val SKIPPED = 4096
    }
}
