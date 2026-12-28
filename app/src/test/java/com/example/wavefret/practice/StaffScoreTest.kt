package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.StaffPitch.Accidental
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lessons written as bass-clef notes: right line, right sign, right length. */
class StaffScoreTest {

    private fun lesson(vararg notes: TabNote, rhythm: LessonRhythm? = null) = Exercise("Song", BassTunings.STANDARD, 80, notes.toList(), rhythm = rhythm)

    private fun score(beats: List<Double>, beatsPerBar: Int? = 4, pickupBeats: Double = 0.0, rests: List<Double> = beats.map { 0.0 }, isGuess: Boolean = false) =
        StaffScore(lesson(*Array(beats.size) { TabNote(0, 0) }, rhythm = LessonRhythm(beats, rests, 0.0, isGuess, beatsPerBar, pickupBeats)))

    /** Bass is written an octave above where it sounds; the bottom line is step 0 and each line or space one more. */
    @Test
    fun theOpenStringsAreWhereABassPlayerReadsThem() {
        val steps = StaffScore(lesson(TabNote(0, 0), TabNote(1, 0), TabNote(2, 0), TabNote(3, 0))).heads.map { it.single().step }

        assertEquals("first line below, bottom space, middle line, top space", listOf(-2, 1, 4, 7), steps)
    }

    @Test
    fun sharpsAndFlatsFollowTheRestOfTheLesson() {
        // G major has an F sharp; F major has a B flat
        val inG = StaffScore(lesson(TabNote(0, 3), TabNote(1, 0), TabNote(1, 2), TabNote(2, 4), TabNote(3, 0)))
        val inF = StaffScore(lesson(TabNote(0, 1), TabNote(1, 0), TabNote(1, 1), TabNote(1, 3), TabNote(2, 3)))

        assertEquals(Accidental.SHARP, inG.heads[3].single().accidental)
        assertEquals(Accidental.FLAT, inF.heads[2].single().accidental)
        assertNull(inF.heads[0].single().accidental)
    }

    @Test
    fun aNoteTakesItsSignBackAfterASharp() {
        val heads = StaffScore(lesson(TabNote(0, 3), TabNote(1, 0), TabNote(1, 2), TabNote(0, 2), TabNote(0, 1), TabNote(0, 1))).shownHeads.drop(3).map { it.single().accidental }

        assertEquals(listOf(Accidental.SHARP, Accidental.NATURAL, null), heads)
    }

    @Test
    fun aStepOnTheStaffIsTheSameNoteBothWays() {
        for (midi in 28..63) for (prefersFlats in listOf(true, false)) {
            val pitch = StaffPitch.of(midi, prefersFlats)
            assertEquals(midi, StaffPitch.midiAt(pitch.step, pitch.accidental))
        }
    }

    @Test
    fun lengthsAreWrittenWithDotsAndTies() {
        fun written(beats: Double) = score(listOf(beats), beatsPerBar = null).pieces[0].map { (it.symbol.value.beats) to it.symbol.isDotted }

        assertEquals(listOf(1.0 to true), written(1.5))
        assertEquals(listOf(2.0 to true), written(3.0))
        assertEquals(listOf(2.0 to false, 0.5 to false), written(2.5))
        assertTrue(score(listOf(1.0 / 3), beatsPerBar = null).pieces[0].single().symbol.isTriplet)
    }

    @Test
    fun barLinesFallWhereTheBarsDo() {
        assertEquals(listOf(false, false, false, false, true), score(List(5) { 1.0 }).startsBar)
        assertEquals("after the pickup", listOf(false, true, false, false, true), score(List(5) { 1.0 }, beatsPerBar = 3, pickupBeats = 1.0).startsBar)
    }

    @Test
    fun aNoteOverABarLineIsTiedAcrossIt() {
        val pieces = score(listOf(3.0, 2.0)).pieces[1]

        assertEquals(listOf(1.0, 1.0), pieces.map { it.symbol.beats })
        assertEquals(listOf(false, true), pieces.map { it.startsBar })
    }

    @Test
    fun restsAreCutAtBarLinesToo() {
        val score = score(listOf(3.0, 1.0), rests = listOf(0.0, 2.0))

        assertEquals("a slot each for note, rest and note", 3, score.pieces.size)
        assertEquals(listOf(false, true), score.pieces[1].map { it.startsBar })
    }

    /** A rhythm that was never told is not written as if it had been. */
    @Test
    fun anUnknownRhythmHasNoLengthsOrBars() {
        assertFalse(score(listOf(1.0, 1.0), isGuess = true).hasRhythm)
        val recorded = lesson(TabNote(0, 0), TabNote(0, 1)).copy(noteOnsetsMillis = listOf(0L, 300L))
        assertFalse(StaffScore(recorded).hasRhythm)
        assertTrue("played one note per beat, so written that way", StaffScore(lesson(TabNote(0, 0))).hasRhythm)
    }

    @Test
    fun aChordIsWrittenAsOneStackOfNotes() {
        val heads = StaffScore(lesson(TabNote(0, 3, chordTones = listOf(TabNote(3, 4))))).heads.single()

        assertEquals(listOf(0, 9), heads.map { it.step })
    }

    @Test
    fun everythingInTheLessonFitsOnTheStaff() {
        val high = StaffScore(lesson(TabNote(3, 20)))

        assertTrue(high.highestStep >= high.heads.single().single().step)
        assertTrue("the staff itself always shows", StaffScore(lesson(TabNote(2, 0))).lowestStep <= 0)
    }

    @Test
    fun aBarOfSixEighthsEndsAfterThreeQuarters() {
        val rhythm = LessonRhythm(List(6) { 1.0 }, List(6) { 0.0 }, 0.0, beatsPerBar = 6, beatUnit = 8)
        val score = StaffScore(lesson(*Array(6) { TabNote(0, 0) }, rhythm = rhythm))

        assertEquals(listOf(false, false, false, true, false, false), score.startsBar)
        assertEquals(6 to 8, score.beatsPerBar to score.beatUnit)
    }

    /** Readers count beats, so a note that starts between two is written up to the next one first. */
    @Test
    fun aTiedNoteOffTheBeatIsWrittenUpToTheBeatFirst() {
        fun written(rest: Double, beats: Double, beatsPerBar: Int = 4) = score(listOf(beats), beatsPerBar, rests = listOf(rest)).pieces.last().map { it.symbol.beats }

        assertEquals(listOf(0.5, 3.0), written(rest = 0.5, beats = 3.5))
        assertEquals("on the beat, longest first", listOf(2.0, 0.5), written(rest = 1.0, beats = 2.5))
        assertEquals("one symbol is enough", listOf(1.0), written(rest = 0.5, beats = 1.0))
        assertEquals("the rest of the bar, then the next one", listOf(0.5, 3.0, 0.5), written(rest = 0.5, beats = 4.0))
    }
}
