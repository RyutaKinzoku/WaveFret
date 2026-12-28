package com.example.wavefret.common.audio

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.chords.ChordShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt
import kotlin.math.log2

/** Notes are told apart without knowing which to expect, on basses it was not tuned with. */
class ChordEarTest {

    private val ear = ChordEar()
    private val openMidis = BassTunings.STANDARD.strings.map { (69 + 12 * log2(it.frequencyHz / 440)).roundToInt() }

    private fun heard(midis: List<Int>, seed: Long): List<Int> {
        val sound = RoughBass.play(midis, 0.95, seed)
        return ear.notesIn(sound.copyOfRange(sound.size - LISTENED, sound.size), RoughBass.SAMPLE_RATE)
    }

    private fun namesOf(midis: List<Int>) = midis.map { it % 12 }.toSet()

    @Test
    fun everyShapeOnEveryRootIsNearlyAlwaysHeard() {
        val chords = ChordShape.entries.flatMap { shape -> (0..11).map { root -> shape.on(root).allTones.map { openMidis[it.stringIndex] + it.fret } } }
        val wrong = chords.indices.toList().parallelStream().flatMap { index ->
            (0L until 3).map { chords[index] to heard(chords[index], 90_000 + index * 10L + it) }.stream()
        }.filter { (played, found) -> namesOf(found) != namesOf(played) || found.first() != played.first() }.toList()

        assertTrue("${wrong.size} of ${chords.size * 3}: $wrong", wrong.size <= chords.size * 3 * 0.07)
    }

    @Test
    fun aSingleNoteIsNoChord() {
        val wrong = (28..55).toList().parallelStream().map { it to heard(listOf(it), 70_000L + it) }.filter { (midi, found) -> found.size != 1 || (found.single() - midi) % 12 != 0 }.toList()
        assertTrue("$wrong", wrong.size <= 2)
    }

    @Test
    fun silenceHasNoNotes() = assertEquals(emptyList<Int>(), ear.notesIn(FloatArray(LISTENED), RoughBass.SAMPLE_RATE))

    private companion object {
        const val LISTENED = 33_075
    }
}
