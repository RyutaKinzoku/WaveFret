package com.example.wavefret.practice

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Duration.Companion.minutes

/** Every built-in lesson through the listening pipeline, in two halves that run side by side. */
abstract class BuiltInLessonsPlucked(private val half: Int) : PluckedLessons() {

    /** A note inside the overtones of its own octave, left ringing, can't be told apart: that lesson is played muted. */
    private fun ringSeconds(mutedSeconds: Double) = if (lesson.title == "Disco octaves") mutedSeconds else 9.0

    @Test
    fun everyBuiltInLessonCountsEachPluckOnceInTimeWithTheStringsRinging() = runTest(timeout = 5.minutes) {
        for (builtIn in lessons.filterIndexed { index, _ -> index % 2 == half }) {
            lesson = builtIn
            val timeline = LessonTimeline(lesson)
            val beatSeconds = 60.0 / lesson.tempoBpm
            val plucks = List(minOf(10, lesson.noteCount)) { Pluck((1 + timeline.noteStartBeat(it)) * beatSeconds, it, ringSeconds(0.5 * beatSeconds)) }
            assertEachPluckCountsOnce(plucks, isTempo = true, lesson.title)
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    @Test
    fun everyBuiltInLessonCountsEachPluckOnceWhenWaitingWithTheStringsRinging() = runTest(timeout = 5.minutes) {
        for (builtIn in lessons.filterIndexed { index, _ -> index % 2 == half }) {
            lesson = builtIn
            assertEachPluckCountsOnce(List(minOf(10, lesson.noteCount)) { Pluck(0.5 + it * 0.8, it, ringSeconds(0.5)) }, isTempo = false, lesson.title)
        }
        assertEquals("", wrong.joinToString("\n"))
    }
}

class FirstHalfOfLessonsPluckedTest : BuiltInLessonsPlucked(half = 0)

class SecondHalfOfLessonsPluckedTest : BuiltInLessonsPlucked(half = 1)
