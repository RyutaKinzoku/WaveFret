package com.example.wavefret.common.audio

import com.example.wavefret.practice.chords.ChordShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/** Beside a street a chord may go unnamed, but it should hardly ever get a wrong name. Heard through the real gate. */
class ChordInStreetTest {

    private val openMidis = listOf(28, 33, 38, 43)
    private val chords = ChordShape.entries.flatMap { shape -> listOf(0, 4, 7, 9).map { root -> shape.on(root).allTones.map { openMidis[it.stringIndex] + it.fret } } }

    private fun told(sound: FloatArray): List<List<Int>> {
        val gate = PluckGate()
        val listener = ChordListener(RoughBass.SAMPLE_RATE)
        return (0..sound.size - 4096 step 2048).mapNotNull { from -> listener.onSound(sound.copyOfRange(from, from + 4096).takeIf(gate::hasSignal)) }
    }

    /** What is told of each chord, played after a second of only the street. */
    private fun toldOfChords(loudness: Double): List<Pair<List<Int>, List<List<Int>>>> = chords.indices.toList().parallelStream().map { index ->
        val random = Random(index.toLong())
        val sound = FloatArray(RoughBass.SAMPLE_RATE) { (random.nextGaussian() * 0.0006).toFloat() } + RoughBass.play(chords[index], 1.9, 3_000L + index)
        val street = StreetSounds.traffic(3, loudness, 200 + index)
        chords[index] to told(FloatArray(minOf(sound.size, street.size)) { sound[it] + street[it] })
    }.toList()

    private fun isRight(played: List<Int>, told: List<Int>) = told.map { it % 12 }.toSet() == played.map { it % 12 }.toSet() && told.first() == played.first()

    @Test
    fun trafficAloneIsNoChord() {
        val names = (1..4).toList().parallelStream().map { told(StreetSounds.traffic(30, 0.03, it)).filter(List<Int>::isNotEmpty) }.toList()
        assertEquals(List(4) { emptyList<List<Int>>() }, names)
    }

    @Test
    fun aChordInAQuietRoomIsNamed() {
        val results = toldOfChords(0.0)
        assertTrue("$results", results.count { (played, told) -> told.any { it.isNotEmpty() && isRight(played, it) } } >= 28)
    }

    @Test
    fun aChordBesideTrafficIsRarelyNamedWrong() {
        val wrong = toldOfChords(0.02).filter { (played, told) -> told.any { it.isNotEmpty() && !isRight(played, it) } }
        assertTrue("${wrong.size} of ${chords.size}: $wrong", wrong.size <= 4)
    }

    /** Nothing at all would look as if it had stopped listening. */
    @Test
    fun aChordItCannotTellIsAdmitted() {
        val silent = toldOfChords(0.02).filter { (_, told) -> told.isEmpty() }
        assertTrue("$silent", silent.size <= 6)
    }
}
