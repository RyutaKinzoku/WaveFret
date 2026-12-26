package com.example.wavefret.practice.jam

import com.example.wavefret.common.audio.PluckedStringSynthesizer
import com.example.wavefret.common.music.NoteMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BassListenerTest {

    private val sampleRate = 44_100
    private val lowE = 28
    private val lowA = 33

    /** Two seconds of a quiet room with notes plucked at the given times; a new pluck stops the one before. */
    private fun room(vararg plucks: Pair<Double, Int>): FloatArray {
        val random = Random(1)
        val sound = FloatArray(2 * sampleRate) { random.nextDouble(-0.001, 0.001).toFloat() }
        plucks.forEachIndexed { pluckIndex, (seconds, midi) ->
            val start = (seconds * sampleRate).toInt()
            val ringSeconds = plucks.getOrNull(pluckIndex + 1)?.let { it.first - seconds } ?: 0.5
            PluckedStringSynthesizer().pluck(NoteMapper.frequencyOf(midi), (ringSeconds * sampleRate).toInt(), sampleRate)
                .forEachIndexed { index, sample -> if (start + index < sound.size) sound[start + index] += sample * 0.1f }
        }
        return sound
    }

    /** Feeds the sound up to a moment, in microphone-sized pieces. */
    private fun listenerAt(seconds: Double, sound: FloatArray) = BassListener(sampleRate).apply {
        var end = BassListener.SAMPLES_PER_READING
        while (end <= seconds * sampleRate) {
            hear(sound.copyOfRange(end - BassListener.SAMPLES_PER_READING, end), end.toDouble() / sampleRate)
            end += BassListener.SAMPLES_PER_READING
        }
    }

    @Test
    fun theNoteBeingPlayedIsHeardAndItsNeighboursAreNot() {
        val listener = listenerAt(1.2, room(1.0 to lowA))

        assertTrue(listener.isSounding(lowA))
        listOf(-2, -1, 1, 2, 5).forEach { assertFalse("$it semitones away", listener.isSounding(lowA + it)) }
    }

    @Test
    fun theLowestStringIsHeardToo() {
        assertTrue(listenerAt(1.2, room(1.0 to lowE)).isSounding(lowE))
    }

    /** A phone hears little of a low E itself and a lot of its overtones; the note call must not take it for a high B. */
    @Test
    fun aThinSoundingLowNoteIsStillFoundWhenItIsCalled() = (28..36).forEach { midi ->
        val hz = NoteMapper.frequencyOf(midi)
        val start = sampleRate
        val sound = room()
        for (index in start until sound.size) {
            val seconds = (index - start).toDouble() / sampleRate
            val wave = listOf(1 to 0.05, 2 to 0.3, 3 to 1.0, 4 to 0.4, 5 to 0.2).sumOf { (overtone, share) -> share * kotlin.math.sin(2 * Math.PI * hz * overtone * seconds) }
            sound[index] += (0.05 * wave * kotlin.math.exp(-seconds)).toFloat()
        }
        val call = riffOf(RiffNote(0, 2, com.example.wavefret.practice.TabNote(0, midi - 28))).copy(isNoteCall = true)
        val judge = RiffJudge(call, Pulse(60, 0.5), startSeconds = 1.0)
        val listener = listenerAt(1.15, sound)

        assertTrue("$midi heard as itself", listener.isSounding(midi))
        assertEquals("$midi, as a called note", 1, judge.judge(listener).count { it.isHit })
    }

    @Test
    fun aQuietRoomIsNotANote() {
        val listener = listenerAt(1.2, room())

        (28..50).forEach { assertFalse("$it", listener.isSounding(it)) }
    }

    @Test
    fun aPluckIsPlacedInTimeWithinAFewHundredthsOfASecond() {
        listOf(lowE, lowA, 43).forEach { midi ->
            val pluck = listenerAt(1.25, room(1.0 to midi)).pluckBetween(0.85, 1.15)

            assertEquals("$midi", 1.0, pluck!!.seconds, 0.025)
            assertTrue(pluck.rise > 3)
        }
    }

    @Test
    fun pluckingARingingStringAgainIsANewPluck() {
        val pluck = listenerAt(1.45, room(1.0 to lowA, 1.3 to lowA)).pluckBetween(1.15, 1.4)

        assertEquals(1.3, pluck!!.seconds, 0.03)
    }

    @Test
    fun timesNoLongerRememberedHoldNoPluck() {
        assertNull(listenerAt(0.5, room()).pluckBetween(-3.0, -2.5))
    }

    @Test
    fun anyNoteCanBeNamedByItsPitch() {
        val pitch = listenerAt(1.2, room(1.0 to lowE)).pitchHz()

        assertEquals(41.2, pitch!!, 0.5)
        assertNull(listenerAt(0.9, room()).pitchHz())
    }

    @Test
    fun theBandsOwnBassDoesNotDrownOutASoftPlayer() {
        val listener = BassListener(sampleRate)
        fun hearNotes(level: Float, fromSeconds: Int, isPlayersTurn: Boolean) {
            val sound = room(0.0 to lowE, 0.5 to lowA, 1.0 to lowE, 1.7 to lowA).map { it * level }.toFloatArray()
            sound.toList().chunked(BassListener.SAMPLES_PER_READING).filter { it.size == BassListener.SAMPLES_PER_READING }.forEachIndexed { index, samples ->
                listener.hear(samples.toFloatArray(), fromSeconds + (index + 1.0) * BassListener.SAMPLES_PER_READING / sampleRate, isPlayersTurn)
            }
        }
        repeat(4) { hearNotes(level = 6f, fromSeconds = it * 2, isPlayersTurn = false) }

        hearNotes(level = 0.4f, fromSeconds = 8, isPlayersTurn = true)

        assertTrue(listener.isSounding(lowA))
    }
}
