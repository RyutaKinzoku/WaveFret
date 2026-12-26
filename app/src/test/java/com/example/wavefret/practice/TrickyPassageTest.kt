package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrickyPassageTest {

    private fun rangeOf(noteCount: Int, vararg missed: Int): IntRange? = TrickyPassage.rangeOf(noteCount, missed.toSet())

    private fun run(noteCount: Int, rhythm: LessonRhythm? = null) = Exercise(
        title = "Song",
        tuning = BassTunings.STANDARD,
        tempoBpm = 80,
        notes = List(noteCount) { TabNote(0, it % 12) },
        noteOnsetsMillis = List(noteCount) { it * 500L },
        rhythm = rhythm
    )

    @Test
    fun nothingIsTrickyWithoutTwoMissesCloseTogether() {
        assertNull("a clean run", rangeOf(20))
        assertNull("one miss may be the app's own mistake", rangeOf(20, 9))
        assertNull("scattered misses mean the speed was wrong", rangeOf(20, 1, 6, 11, 16))
    }

    @Test
    fun missesBelongTogetherWithUpToTwoHitsBetweenThem() {
        assertEquals(5..11, rangeOf(20, 7, 10))
        assertNull(rangeOf(20, 7, 11))
    }

    @Test
    fun itStartsTwoNotesBeforeTheFirstMissAndEndsOneAfterTheLast() {
        assertEquals(6..11, rangeOf(20, 8, 9, 10))
    }

    @Test
    fun theWorstPartIsChosenAndTheEarliestOfTwoAlike() {
        assertEquals(12..17, rangeOf(24, 3, 4, 14, 15, 16))
        assertEquals(1..5, rangeOf(24, 3, 4, 14, 15))
    }

    @Test
    fun itStaysWithinThePieceAndHasAtLeastFourNotes() {
        assertEquals(0..3, rangeOf(12, 0, 1))
        assertEquals(8..11, rangeOf(12, 10, 11))
    }

    @Test
    fun losingYourPlaceLeadsBackToWhereItStarted() {
        assertEquals("the first eight notes, not the aftermath", 3..10, rangeOf(30, *(5..29).toList().toIntArray()))
    }

    @Test
    fun aShortPieceIsRepeatedWhole() {
        assertNull(rangeOf(11, 4, 5, 6))
        assertEquals(2..7, rangeOf(12, 4, 5, 6))
    }

    @Test
    fun thePassageKnowsWhichOfItsNotesWereMissed() {
        val passage = TrickyPassage.of(run(20), missedNoteIndices = setOf(1, 8, 10))!!

        assertEquals(List(6) { TabNote(0, 6 + it) }, passage.lesson.notes)
        assertEquals(setOf(2, 4), passage.missedNoteIndices)
        assertEquals(80, passage.lesson.tempoBpm)
        assertNull("its own tempo sets the timing", passage.lesson.noteOnsetsMillis)
        assertNull(TrickyPassage.of(run(20), setOf(1)))
    }

    @Test
    fun aPassageThatStartsOffTheBeatStaysOffTheBeat() {
        // Seven eighths before the passage: it starts on the "and" of a beat, where the click must not fall.
        val eighths = LessonRhythm(List(20) { 0.5 }, List(20) { 0.0 })
        val passage = TrickyPassage.of(run(20, eighths), setOf(9, 10))!!

        assertEquals(TabNote(0, 7), passage.lesson.notes.first())
        assertEquals(0.5, LessonTimeline(passage.lesson).noteStartBeat(0), 0.0)
        assertEquals(1.0, LessonTimeline(passage.lesson).noteStartBeat(1), 0.0)
    }

    @Test
    fun aPassageAfterTripletsStartsOnTheBeat() {
        val triplets = LessonRhythm(List(20) { 1.0 / 3 }, List(20) { 0.0 })

        assertEquals(0.0, LessonTimeline(TrickyPassage.of(run(20, triplets), setOf(11, 12))!!.lesson).noteStartBeat(0), 0.0)
    }

    @Test
    fun aPassageOnTheBeatStartsAtOnce() {
        val quarters = LessonRhythm(List(20) { 1.0 }, List(20) { 0.0 })

        assertEquals(0.0, LessonTimeline(TrickyPassage.of(run(20, quarters), setOf(9, 10))!!.lesson).noteStartBeat(0), 0.0)
        assertNull(TrickyPassage.of(run(20), setOf(9, 10))!!.lesson.rhythm)
    }
}
