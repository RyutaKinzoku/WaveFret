package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExerciseExcerptTest {

    private val song = Exercise(
        title = "Song",
        tuning = BassTunings.STANDARD,
        tempoBpm = 100,
        notes = List(5) { TabNote(0, it) },
        noteOnsetsMillis = listOf(0L, 500L, 1_000L, 1_500L, 2_000L),
        mediaSource = LessonMediaSource.StoredAudio("abc.mp3"),
        rhythm = LessonRhythm(listOf(1.0, 0.5, 0.5, 1.0, 2.0), listOf(0.0, 1.0, 0.5, 0.25, 0.0), 3.0)
    )

    @Test
    fun aPartKeepsItsNotesAndRhythm() {
        val part = song.excerpt(1..2)

        assertEquals(listOf(TabNote(0, 1), TabNote(0, 2)), part.notes)
        assertEquals(LessonRhythm(listOf(0.5, 0.5), listOf(0.0, 0.5), 0.25), part.rhythm)
    }

    @Test
    fun theEndOfThePartMayBeTheEndOfTheSong() {
        assertEquals(3.0, song.excerpt(3..4).rhythm!!.restBeatsAtEnd, 0.0)
    }

    @Test
    fun aPartStandsOnItsOwnWithoutTheRecording() {
        val part = song.excerpt(1..2)

        assertNull(part.mediaSource)
        assertEquals(listOf(0L, 500L), part.noteOnsetsMillis)
    }

    @Test
    fun aLessonWithoutARhythmStaysWithoutOne() {
        assertNull(song.copy(rhythm = null).excerpt(0..1).rhythm)
    }

    @Test
    fun separateRestsStaySeparateInAPart() {
        val rhythm = LessonRhythm.of(listOf(1.0, 1.0, 1.0), listOf(listOf(), listOf(0.5, 1.0), listOf(0.25, 0.5)), end = listOf(1.0, 2.0))
        val whole = Exercise("Rests", BassTunings.STANDARD, 80, List(3) { TabNote(0, it) }, rhythm = rhythm)

        assertEquals(listOf(listOf(), listOf(0.5, 1.0), listOf(0.25, 0.5)), whole.excerpt(0..1).rhythm!!.rests)
        assertEquals(listOf(listOf(), listOf(1.0, 2.0)), whole.excerpt(2..2).rhythm!!.rests)
    }
}
