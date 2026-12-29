package com.example.wavefret.practice

import com.example.wavefret.common.audio.MaleVoice
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Only a plucked string counts: not the player's voice, and not a string that rings along by itself. */
class VoiceNoiseTest : PluckedLessons() {

    private fun happyBirthday() = lessons.first { it.title == "Happy Birthday" }
    private fun inPieces(sound: FloatArray) = sound.toList().chunked(1024).filter { it.size == 1024 }.map { it.toFloatArray() }

    /** Before, a tab that waits went on one to four notes. Only a voice on the very note that is due can still count: the open G. */
    @Test
    fun aVoiceAlonePlaysAlmostNothing() = runTest {
        lesson = happyBirthday()
        val tune = lesson.notes.map { it.expectedFrequencyHz(lesson.tuning) }
        val counted = (1L..4L).flatMap { seed ->
            listOf(null, tune).flatMap { tuneHz ->
                val voice = inPieces(MaleVoice.sound(VOICE_SECONDS, loudness = 0.03, seed, tuneHz))
                listOf(true, false).map { isTempo -> listenTo(voice, isTempo).last().let { if (isTempo) it.hitOffsetsMillis.keys.toList() else List(it.hitCount) { note -> note } } }
            }
        }
        assertTrue("$counted", counted.all { it.isEmpty() || it == listOf(14) } && counted.sumOf { it.size } <= 4)
    }

    /** G on the E string makes the open G string ring along, and that is the next note of the song. */
    @Test
    fun aStringThatRingsAlongIsNotPlayed() = runTest {
        lesson = happyBirthday()
        val openG = 14
        val plucks = wholeLesson().filter { it.noteIndex < openG }.map { Pluck(it.atSeconds, it.noteIndex, heldSeconds = 0.3) }
        val ringsAlong = Pluck(plucks.last().atSeconds, openG, heldSeconds = 2.0, loudness = 0.2)

        assertEquals((0 until openG).toSet(), play(plucks + ringsAlong, isTempo = true).last().hitOffsetsMillis.keys)
    }

    private companion object {
        const val VOICE_SECONDS = 15
    }
}
