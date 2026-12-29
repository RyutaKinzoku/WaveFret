package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The tab moves as steadily as the click: a tab that rushes through short notes makes the song seem to speed up. */
class EvenScrollTest {

    private fun layoutOf(timeline: LessonTimeline, roomBefore: Map<Int, Float> = emptyMap()) = TabStaffLayout(
        noteSpacingPx = NARROWEST, playheadXPx = 100f, topPaddingPx = 0f, stringSpacingPx = 10f, roomBeforeSlotPx = roomBefore,
        slotWidthsPx = TabStaffLayout.slotWidthsInTime(timeline.events.map { it.beats }, USUAL) { NARROWEST },
        beforeStartPx = TabStaffLayout.beatWidth(timeline.events.map { it.beats }, USUAL) { NARROWEST }
    )

    @Test
    fun everyBeatOfEveryLessonIsAsLong() {
        for (lesson in BuiltInExercises(TabTextParser(BassTunings.STANDARD)).all()) {
            val timeline = LessonTimeline(lesson)
            val layout = layoutOf(timeline)
            val moved = List((timeline.totalBeats * 4).toInt() + 8) { quarter ->
                -layout.slotCenterXPx(0.0, timeline.slotAtNotePosition(timeline.notePositionAtBeat(quarter / 4.0 - 2)))
            }
            val steps = moved.zipWithNext { before, after -> after - before }
            assertTrue("${lesson.title}: ${steps.min()} to ${steps.max()}", steps.max() - steps.min() < 0.1f)
        }
    }

    @Test
    fun notesOfOneLengthAreAsFarApartAsBefore() {
        assertEquals(List(4) { USUAL }, TabStaffLayout.slotWidthsInTime(List(4) { 1.0 }, USUAL) { NARROWEST })
        assertEquals(List(4) { USUAL }, TabStaffLayout.slotWidthsInTime(List(4) { 4.0 }, USUAL) { NARROWEST })
    }

    @Test
    fun shortNotesDoNotTouch() {
        val widths = TabStaffLayout.slotWidthsInTime(listOf(1.0, 1.0, 1.0, 0.25, 0.25, 2.0), USUAL) { NARROWEST }

        assertEquals(NARROWEST, widths.min(), 0.01f)
        assertEquals("in proportion", 8 * NARROWEST, widths.max(), 0.01f)
    }

    /** Else a single very short note in an imported song would push all others off the screen. */
    @Test
    fun oneTinyNoteDoesNotStretchTheWholeSong() {
        val widths = TabStaffLayout.slotWidthsInTime(listOf(1.0, 1.0, 1.0, 0.01), USUAL) { NARROWEST }

        assertTrue("$widths", widths.max() <= 4 * NARROWEST)
    }

    @Test
    fun aNewKeyTakesTheRoomALongNoteLeaves() {
        val timeline = LessonTimeline(Exercise("Song", BassTunings.STANDARD, 90, List(3) { TabNote(0, it) }, rhythm = LessonRhythm(listOf(2.0, 0.5, 0.5), List(3) { 0.0 })))
        val without = layoutOf(timeline)
        val withKey = layoutOf(timeline, mapOf(1 to 60f))

        assertEquals(without.slotCenterXPx(1.0, 0.0), withKey.slotCenterXPx(1.0, 0.0), 0.01f)
        assertTrue("but gets more where there is too little", abs(layoutOf(timeline, mapOf(2 to 60f)).slotCenterXPx(2.0, 1.0) - 100f - NARROWEST - 60f) < 0.01f)
    }

    private companion object {
        const val USUAL = 72f
        const val NARROWEST = 36f
    }
}
