package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A few bars round and round at an exact tempo. Each note's fret is its place in the song. */
class BarLoopTest {

    private fun song(noteCount: Int, rhythm: LessonRhythm? = LessonRhythm.oneBeatPerNote(noteCount).copy(beatsPerBar = 4), notations: Map<Int, Notation> = emptyMap()) =
        Exercise("Song", BassTunings.STANDARD, 100, List(noteCount) { TabNote(0, it, notation = notations[it] ?: Notation()) }, rhythm = rhythm)

    private fun loop(song: Exercise, first: Int, last: Int, tempoBpm: Int = 137) = BarLoop.of(song, first, last, tempoBpm)

    @Test
    fun theBarsGoRoundInTimeAtTheTempoAsked() {
        val lesson = requireNotNull(loop(song(16), 2, 3)).lesson

        assertEquals(137, lesson.tempoBpm)
        assertEquals(List(BarLoop.ROUNDS) { (4..11).toList() }.flatten(), lesson.notes.map { it.fret })
        assertEquals("no gap between rounds", 8.0, LessonTimeline(lesson).noteStartBeat(8), 1e-6)
    }

    @Test
    fun restsAtTheEdgesOfTheBarsAreKept() {
        // Bar 1 starts with a rest and ends with one: rest, note, note, rest
        val rhythm = LessonRhythm(List(4) { 1.0 }, listOf(1.0, 0.0, 2.0, 0.0), restBeatsAtEnd = 1.0, beatsPerBar = 4)
        val timeline = LessonTimeline(requireNotNull(loop(song(4, rhythm), 1, 1)).lesson)

        assertEquals(listOf(1.0, 2.0, 5.0, 6.0), (0..3).map { timeline.noteStartBeat(it) })
    }

    @Test
    fun oneTempoIsKeptThroughoutAndRepeatSignsDoNothing() {
        val marked = song(8, notations = mapOf(0 to Notation(startsRepeat = true), 4 to Notation(tempoBpm = 60), 7 to Notation(repeatTimes = 3)))
        val lesson = requireNotNull(loop(marked, 1, 2)).lesson

        assertEquals(emptyList<Any>(), lesson.tempoMap.changes)
        assertEquals(8 * BarLoop.ROUNDS, PlayedOrder(lesson).lesson.noteCount)
    }

    @Test
    fun aPickupBelongsToTheFirstBar() {
        val rhythm = LessonRhythm.oneBeatPerNote(9).copy(beatsPerBar = 4, pickupBeats = 1.0)
        assertEquals(2, BarLoop.unitsIn(song(9, rhythm)))
        assertEquals((1..4).toList(), requireNotNull(loop(song(9, rhythm), 1, 1)).lesson.notes.take(4).map { it.fret })
    }

    @Test
    fun aSongWithoutBarsIsCutByItsNotes() {
        val recording = song(6, rhythm = null).copy(noteOnsetsMillis = listOf(1000, 1600, 2200, 2800, 3400, 4000))
        val lesson = requireNotNull(loop(recording, 2, 4, tempoBpm = 200)).lesson

        assertEquals(6, BarLoop.unitsIn(recording))
        assertEquals(listOf(1, 2, 3), lesson.notes.map { it.fret })
        assertEquals("twice as fast", listOf(0L, 300L, 600L), lesson.noteOnsetsMillis)
    }

    @Test
    fun thereIsNothingToLoopOutsideTheSongOrInEmptyBars() {
        assertNull(loop(song(8), 0, 1))
        assertNull(loop(song(8), 2, 1))
        assertNull(loop(song(8), 1, 3))
        assertNull(loop(song(8), 1, 2, tempoBpm = 5))
        assertNull("a bar of silence", loop(song(2, LessonRhythm(listOf(4.0, 4.0), listOf(0.0, 4.0), beatsPerBar = 4)), 2, 2))
    }
}
