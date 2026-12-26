package com.example.wavefret.common.audio

import org.junit.Assert.assertEquals
import org.junit.Test

class NotePluckDetectorTest {

    private val openAHz = 55.0
    private val openDHz = 73.42

    private fun note(hz: Double, loudness: Double): FloatArray {
        val tone = SyntheticSignals.bassLikeTone(hz, SAMPLE_RATE, SAMPLE_COUNT)
        return FloatArray(SAMPLE_COUNT) { (tone[it] * loudness).toFloat() }
    }

    private fun mixed(first: FloatArray, second: FloatArray) = FloatArray(SAMPLE_COUNT) { first[it] + second[it] }

    private fun plucksOfAIn(vararg windows: FloatArray, isStringRinging: Boolean = false): List<Boolean> {
        val detector = NotePluckDetector()
        return windows.map { detector.startsPluck(it, SAMPLE_RATE, openAHz, isStringRinging) }
    }

    @Test
    fun theFirstSoundAfterSilenceIsAPluck() {
        assertEquals(listOf(false, true), plucksOfAIn(note(openAHz, 0.0), note(openAHz, 0.3)))
    }

    @Test
    fun aRingingOrFadingNoteIsNotPluckedAgain() {
        assertEquals(listOf(true, false, false, false), plucksOfAIn(note(openAHz, 0.3), note(openAHz, 0.3), note(openAHz, 0.2), note(openAHz, 0.1)))
    }

    @Test
    fun pluckingAFadedNoteAgainIsAPluck() {
        assertEquals(listOf(true, false, true), plucksOfAIn(note(openAHz, 0.3), note(openAHz, 0.1), note(openAHz, 0.3)))
    }

    @Test
    fun theNoteIsHeardStartingOverALouderStringThatRingsOn() {
        val ringingD = note(openDHz, 0.4)

        assertEquals(listOf(true, false, true), plucksOfAIn(ringingD, ringingD, mixed(ringingD, note(openAHz, 0.3))))
    }

    @Test
    fun anotherStringStoppingOverARingingNoteIsNotAPluck() {
        val ringingA = note(openAHz, 0.2)
        val both = mixed(ringingA, note(openDHz, 0.4))

        assertEquals(listOf(true, false, false), plucksOfAIn(both, both, ringingA))
    }

    @Test
    fun pressingARingingStringIsNotAPluck() {
        val ringingG = note(49.0, 0.3)

        assertEquals(listOf(true, false, false), plucksOfAIn(ringingG, ringingG, note(openAHz, 0.3), isStringRinging = true))
    }

    @Test
    fun roomNoiseIsNotAPluck() {
        val noise = List(4) { SyntheticSignals.whiteNoise(SAMPLE_COUNT, amplitude = 0.001, seed = it.toLong()) }

        assertEquals(List(4) { false }, plucksOfAIn(*noise.toTypedArray()))
    }

    @Test
    fun theRestOfACountedPluckIsNotANewOne() {
        val detector = NotePluckDetector()
        detector.startsPluck(note(openAHz, 0.1), SAMPLE_RATE, openAHz)
        detector.onNoteCounted()

        val plucks = listOf(0.15, 0.3, 0.3).map { detector.startsPluck(note(openAHz, it), SAMPLE_RATE, openAHz) }

        assertEquals(listOf(false, false, false), plucks)
    }

    private companion object {
        const val SAMPLE_RATE = 44100
        const val SAMPLE_COUNT = 4096
    }
}
