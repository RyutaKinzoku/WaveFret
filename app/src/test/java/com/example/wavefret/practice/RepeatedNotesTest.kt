package com.example.wavefret.practice

import com.example.wavefret.common.audio.RoughBass
import com.example.wavefret.common.music.NoteMapper
import java.util.Random
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The same note twice in a row, and an open string an octave above the note
 * before it, on a bass unlike the app's own: each pluck counts, and a note
 * left out does not.
 */
class RepeatedNotesTest : PluckedLessons() {

    private val secondsOfPairs = listOf(1, 7, 13, 20)
    private val openGAfterLowG = 14

    /** The whole lesson as a person plays it: never quite on time, a finger touching a ringing string just before it plucks it again. */
    private fun played(bass: Long, areStringsLeftRinging: Boolean, leftOut: Int? = null): List<FloatArray> {
        val random = Random(bass)
        val plucks = wholeLesson().filter { it.noteIndex != leftOut }
        val sound = FloatArray(((plucks.last().atSeconds + 2.5) * SAMPLE_RATE).toInt()) { (random.nextGaussian() * 0.0005).toFloat() }
        plucks.forEachIndexed { index, pluck ->
            val note = lesson.notes[pluck.noteIndex]
            val at = pluck.atSeconds + random.nextGaussian() * 0.02
            val later = plucks.drop(index + 1)
            val untilSameString = later.firstOrNull { lesson.notes[it.noteIndex].stringIndex == note.stringIndex }?.let { it.atSeconds - TOUCH_SECONDS - at } ?: LONGEST_RING_SECONDS
            val untilNext = later.firstOrNull()?.let { it.atSeconds - at } ?: LONGEST_RING_SECONDS
            val held = minOf(LONGEST_RING_SECONDS, untilSameString, if (areStringsLeftRinging) LONGEST_RING_SECONDS else untilNext)
            val string = RoughBass.play(listOf(NoteMapper.midiNumberOf(note.expectedFrequencyHz(lesson.tuning))!!), held, bass * 100 + pluck.noteIndex)
            val start = (at * SAMPLE_RATE).toInt()
            for (sample in string.indices) if (start + sample < sound.size) sound[start + sample] += string[sample] * minOf(1f, (string.size - sample) / STOP_SAMPLES)
        }
        return sound.toList().chunked(1024).filter { it.size == 1024 }.map { it.toFloatArray() }
    }

    private suspend fun missed(bass: Long, areStringsLeftRinging: Boolean, leftOut: Int? = null): Set<Int> =
        listenTo(played(bass, areStringsLeftRinging, leftOut), isTempo = true).last().missedNoteIndices

    @Test
    fun theSecondOfTwoQuickNotesCounts() = runTest(timeout = 5.minutes) {
        lesson = lessons.first { it.title == "Happy Birthday" }
        val missed = BASSES.flatMap { bass -> listOf(true, false).flatMap { missed(bass, it) } }

        assertEquals("the open G after the low one: $missed", 0, missed.count { it == openGAfterLowG })
        assertTrue("seconds of pairs: $missed", missed.count { it in secondsOfPairs } <= 1)
        assertTrue("of ${BASSES.count() * 2 * lesson.noteCount} notes: $missed", missed.size <= BASSES.count())
    }

    /** A tab that waits stops at the first note it doesn't hear, so whoever plays on is stuck there. */
    @Test
    fun aTabThatWaitsHearsQuickPairsToo() = runTest(timeout = 5.minutes) {
        lesson = lessons.first { it.title == "Happy Birthday" }
        val stuckAt = BASSES.flatMap { bass -> listOf(true, false).map { listenTo(played(bass, it), isTempo = false).last().hitCount } }

        assertTrue("$stuckAt", stuckAt.none { it in secondsOfPairs || it == openGAfterLowG })
    }

    @Test
    fun aNoteLeftOutDoesNotCount() = runTest(timeout = 5.minutes) {
        lesson = lessons.first { it.title == "Happy Birthday" }
        val counted = (secondsOfPairs + openGAfterLowG).flatMap { leftOut ->
            listOf(1L, 2L).flatMap { bass -> listOf(true, false).filter { leftOut !in missed(bass, it, leftOut) }.map { "$leftOut on bass $bass, ringing $it" } }
        }

        assertEquals("", counted.joinToString("\n"))
    }

    private companion object {
        val BASSES = 1L..4L
        const val TOUCH_SECONDS = 0.03
        const val LONGEST_RING_SECONDS = 3.0
        const val STOP_SAMPLES = 400f
    }
}
