package com.example.wavefret.common.audio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Only a pluck opens it: something that gets loud at once and then fades. */
class PluckGateTest {

    private val gate = PluckGate()

    private fun noise(amplitude: Double, seed: Int = 7) = SyntheticSignals.whiteNoise(4096, amplitude, seed.toLong())
    private fun note(amplitude: Double) = SyntheticSignals.sine(55.0, 44_100, 4096, amplitude)
    private fun listenToARoom(amplitude: Double, windows: Int = 30) = repeat(windows) { gate.hasSignal(noise(amplitude, seed = it)) }

    @Test
    fun aSoftPluckInAQuietRoomGetsThrough() {
        listenToARoom(0.001)

        assertTrue(gate.hasSignal(note(0.005)))
    }

    @Test
    fun steadyNoiseIsIgnoredFromTheStart() = assertFalse((0..200).any { gate.hasSignal(noise(0.02, seed = it)) })

    @Test
    fun aNoteClearlyAboveTheNoiseGetsThrough() {
        listenToARoom(0.02)

        assertTrue(gate.hasSignal(note(0.1)))
    }

    @Test
    fun aRingingNoteIsHeardUntilItSinksIntoTheNoise() {
        listenToARoom(0.01)
        val heard = List(80) { window -> gate.hasSignal(SyntheticSignals.mix(noise(0.01, window), note(0.1 * Math.pow(0.93, window.toDouble())))) }

        assertTrue("$heard", heard.take(25).all { it })
        assertFalse("$heard", heard.last())
        assertTrue("it closes once", heard.zipWithNext().count { (before, after) -> before != after } == 1)
    }

    @Test
    fun aCarThatComesSlowlyNearerDoesNotOpenIt() {
        listenToARoom(0.002)

        assertFalse((1..60).any { gate.hasSignal(note(0.002 * Math.pow(1.12, it.toDouble()).coerceAtMost(0.3))) })
    }

    @Test
    fun aCarOverAFadingNoteClosesIt() {
        listenToARoom(0.001)
        repeat(10) { gate.hasSignal(note(0.05 * Math.pow(0.8, it.toDouble()))) }

        val carComes = List(40) { gate.hasSignal(note(0.006 * Math.pow(1.1, it.toDouble()))) }
        assertFalse(carComes.last())
    }

    @Test
    fun digitalSilenceIsSilent() = assertFalse((0..9).any { gate.hasSignal(FloatArray(4096)) })
}
