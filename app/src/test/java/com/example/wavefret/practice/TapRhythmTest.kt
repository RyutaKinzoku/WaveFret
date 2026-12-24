package com.example.wavefret.practice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToLong
import kotlin.random.Random

class TapRhythmTest {

    /** Taps a rhythm like a person: up to 20 ms off, lifting a little early. */
    private fun tapped(tempoBpm: Int, noteBeats: List<Double>, restBeatsBefore: List<Double>, unsteadyMillis: Double = 20.0): TapRhythm {
        val random = Random(tempoBpm)
        val beatMillis = 60_000.0 / tempoBpm
        val tap = TapRhythm(noteBeats.size)
        var beat = 0.0
        fun millisAt(beats: Double) = (5_000 + beats * beatMillis + random.nextDouble(-unsteadyMillis, unsteadyMillis)).roundToLong()
        noteBeats.forEachIndexed { index, beats ->
            beat += restBeatsBefore[index]
            tap.press(millisAt(beat))
            beat += beats
            tap.release(millisAt(beat - beats * 0.1))
        }
        return tap
    }

    @Test
    fun holdingAndLiftingGivesNotesAndSilences() {
        val notes = listOf(0.5, 0.5, 1.0, 0.5, 1.0)
        val rests = listOf(0.0, 0.5, 0.5, 0.0, 1.0)

        val result = tapped(tempoBpm = 96, noteBeats = notes, restBeatsBefore = rests).result()

        assertEquals(notes, result.rhythm.noteBeats)
        assertEquals(rests, result.rhythm.restBeatsBefore)
        assertFalse(result.rhythm.isGuess)
        assertTrue("tempo ${result.tempoBpm}", result.tempoBpm in 93..99)
    }

    @Test
    fun itWorksAtManySpeeds() = listOf(66, 84, 110, 128).forEach { tempo ->
        val notes = listOf(1.0, 0.5, 0.5, 1.0, 1.0, 0.5, 0.5, 2.0)

        val result = tapped(tempo, notes, List(8) { 0.0 }, unsteadyMillis = 15.0).result()

        val scale = result.rhythm.noteBeats.first()
        assertEquals("at $tempo", notes.dropLast(1), result.rhythm.noteBeats.dropLast(1).map { it / scale })
    }

    @Test
    fun eachPressPlaysTheNextNoteUntilTheyAreAllDone() {
        val tap = TapRhythm(noteCount = 2)

        assertEquals(0, tap.press(0))
        tap.release(300)
        assertFalse(tap.isComplete)
        assertEquals(1, tap.press(500))
        tap.release(900)
        assertTrue(tap.isComplete)
        assertNull(tap.press(1_000))
    }

    @Test
    fun aNewPressEndsANoteStillHeld() {
        val tap = TapRhythm(noteCount = 3)
        tap.press(0)
        tap.press(500)
        tap.press(1_000)
        tap.release(1_500)

        assertEquals(listOf(0.0, 0.0, 0.0), tap.result().rhythm.restBeatsBefore)
    }

    @Test
    fun quickTapsWithoutHoldingRingUntilTheNext() {
        val tap = TapRhythm(noteCount = 4)
        listOf(0L, 600L, 900L, 1_200L).forEach { pressMillis ->
            tap.press(pressMillis)
            tap.release(pressMillis + 70)
        }

        val rhythm = tap.result().rhythm

        assertEquals(listOf(0.0, 0.0, 0.0, 0.0), rhythm.restBeatsBefore)
        assertEquals(rhythm.noteBeats[0], rhythm.noteBeats[1] * 2, 0.0)
    }

    @Test
    fun tappingCanStopBeforeTheLastNote() {
        val tap = TapRhythm(noteCount = 40)
        tap.press(0)
        tap.release(600)
        tap.press(600)
        tap.release(1_200)

        assertEquals(2, tap.tappedCount)
        assertEquals(2, tap.result().rhythm.noteBeats.size)
    }

    @Test
    fun aLaterPhraseKeepsTheTempoOfTheLesson() {
        val halfNotes = tapped(tempoBpm = 120, noteBeats = List(4) { 2.0 }, restBeatsBefore = List(4) { 0.0 })

        val result = halfNotes.result(lessonTempoBpm = 118)

        assertEquals(List(4) { 2.0 }, result.rhythm.noteBeats)
        assertTrue("tempo ${result.tempoBpm}", result.tempoBpm in 112..128)
    }
}
