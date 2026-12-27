package com.example.wavefret.practice.chords

import com.example.wavefret.common.audio.PluckedStringSynthesizer
import com.example.wavefret.common.music.NoteMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A chord is judged until it is right, and then the check is over. */
class ChordCheckTest {

    private val fifth = listOf(31, 38)
    private val check = ChordCheck(fifth.map(NoteMapper::frequencyOf))

    /** Results while the strums, given by when and what is played, ring on for a few seconds. */
    private fun play(vararg strums: Pair<Double, List<Int>>, on: ChordCheck = check): List<ChordCheck.Result> {
        val sound = FloatArray(((strums.last().first + 5) * SAMPLE_RATE).toInt()) { if (it % 2 == 0) 0.0003f else -0.0003f }
        strums.forEachIndexed { stroke, (atSeconds, midis) ->
            val start = (atSeconds * SAMPLE_RATE).toInt()
            val end = strums.getOrNull(stroke + 1)?.let { (it.first * SAMPLE_RATE).toInt() } ?: sound.size
            val chord = PluckedStringSynthesizer().pluckTogether(midis.map(NoteMapper::frequencyOf), end - start, SAMPLE_RATE, stroke)
            for (index in chord.indices) sound[start + index] += chord[index] * 0.3f
        }
        return (0..sound.size - WINDOW step HOP).mapNotNull { on.onSound(sound.copyOfRange(it, it + WINDOW), SAMPLE_RATE) }
    }

    @Test
    fun aRingingChordIsRightOnce() {
        val results = play(0.3 to fifth)

        assertEquals(1, results.count { it.isRight })
        assertTrue("nothing is said after it is right", results.last().isRight)
    }

    @Test
    fun onceRightNothingMoreIsSaid() {
        val results = play(0.3 to fifth, 1.5 to fifth, 2.7 to listOf(31))

        assertEquals(1, results.count { it.isRight })
        assertTrue(results.last().isRight)
    }

    @Test
    fun aMissingNoteIsNeverRight() {
        val results = play(0.3 to listOf(31))

        assertTrue(results.isNotEmpty() && results.none { it.isRight })
        assertEquals(listOf(true, false), results.first().heard)
    }

    @Test
    fun puttingItRightCounts() = assertEquals(1, play(0.3 to listOf(31), 1.5 to fifth).count { it.isRight })

    private companion object {
        const val SAMPLE_RATE = 44100
        const val WINDOW = 4096
        const val HOP = 2048
    }

    /** Every string of the bass at once, with the fingers on an A fifth: the others drown it. */
    @Test
    fun aChordThatIsNotThereIsToldInsteadOfSilence() {
        val a = ChordCheck(listOf(33, 40).map(NoteMapper::frequencyOf))
        val results = play(0.3 to listOf(28, 33, 38, 43), on = a)

        assertEquals(listOf(listOf(false, false)), results.map { it.heard })
        assertFalse(results.single().isRight)
    }

    @Test
    fun aFadingChordIsNotCalledAnotherSound() =
        assertTrue(play(0.3 to listOf(31)).none { result -> result.heard.none { it == true } })
}
