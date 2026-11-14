package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonTimelineTest {

    private val threeNotes = listOf(TabNote(0, 0), TabNote(0, 3), TabNote(0, 5))

    private fun lesson(rhythm: LessonRhythm?) =
        Exercise(title = "Groove", tuning = BassTunings.STANDARD, tempoBpm = 80, notes = threeNotes, rhythm = rhythm)

    /** A quarter, a quarter rest, two eighths and an eighth rest to end. */
    private val grooveRhythm = LessonRhythm(
        noteBeats = listOf(1.0, 0.5, 0.5),
        restBeatsBefore = listOf(0.0, 1.0, 0.0),
        restBeatsAtEnd = 0.5
    )

    @Test
    fun withoutARhythmEachNoteTakesOneBeatAndOneSlot() {
        val timeline = LessonTimeline(lesson(rhythm = null))

        assertEquals(listOf(0.0, 1.0, 2.0), (0..2).map(timeline::noteStartBeat))
        assertEquals(2.0, timeline.slotOfNote(2), 0.0)
        assertEquals(1.5, timeline.notePositionAtBeat(1.5), 0.0)
        assertTrue(timeline.rests.isEmpty())
    }

    @Test
    fun restsDelayTheNotesAfterThem() {
        val timeline = LessonTimeline(lesson(grooveRhythm))

        assertEquals(listOf(0.0, 2.0, 2.5), (0..2).map(timeline::noteStartBeat))
        assertEquals(3.5, timeline.totalBeats, 0.0)
    }

    @Test
    fun everyRestGetsItsOwnSlotOnTheStaffSpelledInStandardValues() {
        val timeline = LessonTimeline(lesson(grooveRhythm))

        assertEquals(listOf(0.0, 2.0, 3.0), (0..2).map(timeline::slotOfNote))
        assertEquals(listOf(1, 4), timeline.rests.map { it.slot })
        assertEquals(listOf(listOf(NoteValue.QUARTER), listOf(NoteValue.EIGHTH)), timeline.rests.map { it.spelling })
    }

    @Test
    fun theStaffScrollsThroughARestWhileItsBeatsPass() {
        val timeline = LessonTimeline(lesson(grooveRhythm))

        val notePosition = timeline.notePositionAtBeat(1.0)

        assertEquals(0.5, notePosition, 1e-9)
        assertEquals(1.0, timeline.slotAtNotePosition(notePosition), 1e-9)
    }

    @Test
    fun theCountInScrollsOneSlotPerBeatBeforeTheFirstNote() {
        val startingWithARest = LessonRhythm(noteBeats = listOf(1.0, 1.0, 1.0), restBeatsBefore = listOf(1.0, 0.0, 0.0))
        val timeline = LessonTimeline(lesson(startingWithARest))

        assertEquals(1.0, timeline.noteStartBeat(0), 0.0)
        assertEquals(-3.0, timeline.notePositionAtBeat(-2.0), 1e-9)
        assertEquals(0.0, timeline.slotAtNotePosition(-1.0), 1e-9)
    }
}
