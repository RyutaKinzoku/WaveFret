package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import org.junit.Assert.assertEquals
import org.junit.Test

class TabTextWriterTest {

    private val exercise = Exercise(
        title = "Round trip",
        tuning = BassTunings.STANDARD,
        tempoBpm = 95,
        notes = listOf(TabNote(0, 3), TabNote(1, 0), TabNote(2, 12), TabNote(3, 5))
    )

    @Test
    fun writesTitleTempoAndNotes() {
        val tabText = TabTextWriter(notesPerLine = 8).write(exercise)

        assertEquals("title: Round trip\ntempo: 95\nE3 A0 D12 G5\n", tabText)
    }

    @Test
    fun wrapsNotesOntoSeveralLines() {
        val tabText = TabTextWriter(notesPerLine = 2).write(exercise)

        assertEquals("title: Round trip\ntempo: 95\nE3 A0\nD12 G5\n", tabText)
    }

    @Test
    fun writtenTextParsesBackToTheSameExercise() {
        val tabText = TabTextWriter().write(exercise)

        assertEquals(exercise, TabTextParser(BassTunings.STANDARD).parse(tabText))
    }

    @Test
    fun timedExerciseRoundTripsWithItsTimings() {
        val timedExercise = exercise.copy(noteOnsetsMillis = listOf(0L, 500L, 1_000L, 1_500L))

        assertEquals(timedExercise, TabTextParser(BassTunings.STANDARD).parse(TabTextWriter().write(timedExercise)))
    }

    @Test
    fun mediaSourceRoundTrips() {
        val lessonWithRecording = exercise.copy(
            noteOnsetsMillis = listOf(0L, 500L, 1_000L, 1_500L),
            mediaSource = LessonMediaSource.StoredAudio("1700000000000.mp3")
        )

        assertEquals(lessonWithRecording, TabTextParser(BassTunings.STANDARD).parse(TabTextWriter().write(lessonWithRecording)))
    }

    @Test
    fun writesNoteLengthsAndRestsInBeats() {
        val groove = exercise.copy(
            notes = exercise.notes.take(2),
            rhythm = LessonRhythm(noteBeats = listOf(0.5, 1.0), restBeatsBefore = listOf(0.0, 1.5), restBeatsAtEnd = 0.25)
        )

        val tabText = TabTextWriter(notesPerLine = 8).write(groove)

        assertEquals("title: Round trip\ntempo: 95\nE3 A0\nbeats: 0.5 1\nrests: 0 1.5 0.25\n", tabText)
    }

    @Test
    fun aGuessedRhythmIsRememberedAsAGuess() {
        val guessed = exercise.copy(rhythm = LessonRhythm.oneBeatPerNote(exercise.noteCount).copy(isGuess = true))

        assertEquals(guessed, TabTextParser(BassTunings.STANDARD).parse(TabTextWriter().write(guessed)))
    }

    @Test
    fun barsRoundTrip() = listOf(4 to 4, 3 to 4, 6 to 8, 7 to 8, 2 to 2).forEach { (beats, unit) ->
        val lesson = exercise.copy(rhythm = LessonRhythm.oneBeatPerNote(exercise.noteCount).copy(beatsPerBar = beats, beatUnit = unit, pickupBeats = 0.5))

        assertEquals(lesson, TabTextParser(BassTunings.STANDARD).parse(TabTextWriter().write(lesson)))
    }
}
