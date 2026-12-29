package com.example.wavefret.practice

import kotlin.math.abs
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Each pluck counts once, whatever else is ringing, and at the time it was played. */
class PluckCountingTest : PluckedLessons() {

    @Test
    fun notesPlayedOnTheBeatAreMeasuredOnTheBeat() = runTest {
        for (title in listOf("Habanera", "Happy Birthday", "Walking through fourths")) {
            lesson = lessons.first { it.title == title }
            val offsets = play(wholeLesson(), isTempo = true).last().hitOffsetsMillis.values.sorted()

            assertEquals(title, lesson.noteCount, offsets.size)
            assertTrue("$title: $offsets", abs(offsets[offsets.size / 2]) <= 20 && offsets.all { abs(it) <= 60 })
        }
    }

    @Test
    fun aBusyPhoneDoesNotMakeThePlayerLate() = runTest {
        val whenIdle = play(wholeLesson(), isTempo = true).last().hitOffsetsMillis
        stallMillis = { reading -> if (reading % 5 == 0) 0L else 40L * (reading % 5) }

        val whenBusy = play(wholeLesson(), isTempo = true).last().hitOffsetsMillis
        assertEquals(whenIdle.keys, whenBusy.keys)
        assertTrue("$whenIdle, then $whenBusy", whenIdle.all { (note, offset) -> abs(offset - whenBusy.getValue(note)) <= 1 })
    }

    /** Before, short notes played with the click were missed: their time was up before the phone had heard them. */
    @Test
    fun notesPlayedWithAClickThatComesOutLateAllCountOnceTheDelayIsKnown() = runTest {
        clickDelayMillis = 120

        val progress = play(wholeLesson(lateSeconds = 0.12), isTempo = true).last()

        assertEquals(16, progress.hitCount)
        assertEquals(0, progress.missCount)
    }

    @Test
    fun everyPluckCountsOnceHoweverLongTheStringsRing() = runTest {
        val inTime = listOf(0.6, 1.5, 1.8, 2.4, 3.0, 3.9, 4.2, 4.8)
        val slowly = List(8) { 0.5 + it }
        for (heldSeconds in listOf(0.25, 0.5, 0.8, 9.0)) for (loudness in listOf(1.0, 0.6)) for (count in listOf(3, 4, 8)) {
            fun plucks(at: List<Double>) = List(count) { Pluck(at[it], it, heldSeconds, if (it % 2 == 0) loudness else 1.0) }
            val situation = "held $heldSeconds, loudness $loudness"
            assertEachPluckCountsOnce(plucks(inTime), isTempo = true, "tempo, $situation")
            assertEachPluckCountsOnce(plucks(inTime), isTempo = false, "wait in time, $situation")
            assertEachPluckCountsOnce(plucks(slowly), isTempo = false, "wait slowly, $situation")
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    @Test
    fun aRingingNoteLeftAloneWhenTheOneOverItStopsDoesNotCount() = runTest {
        for (stopsAfter in listOf(0.2, 0.4, 0.8)) {
            val plucks = listOf(Pluck(0.5, 0, 9.0), Pluck(1.5, 1, 9.0), Pluck(2.5, 2, stopsAfter))
            assertEachPluckCountsOnce(plucks, isTempo = false, "F stops after $stopsAfter")
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    @Test
    fun frettingTheNextNoteWithoutPluckingItDoesNotCount() = runTest {
        val dThenA = listOf(Pluck(0.5, 0, 9.0), Pluck(1.5, 1, 9.0))
        // Pressing a ringing string turns what is left of it, about an eighth after two seconds, into the new note
        val pressed = Pluck(2.5, 2, 9.0, loudness = 0.12)

        assertEquals(2, hitTimes(dThenA + pressed, isTempo = false).size)
    }

    @Test
    fun aBassSlightlyOutOfTuneIsHeardThroughAPhoneMicrophone() = runTest {
        val inTime = listOf(0.6, 1.5, 1.8, 2.4, 3.0, 3.9, 4.2, 4.8)
        for (cents in listOf(-20.0, -5.0, 5.0, 20.0)) for (lowCutHz in listOf(100.0, 200.0)) for (loudness in listOf(1.0, 0.6)) {
            centsOff = cents
            microphoneLowCutHz = lowCutHz
            val plucks = inTime.mapIndexed { index, at -> Pluck(at, index, 9.0, if (index % 2 == 0) loudness else 1.0) }
            for (isTempo in listOf(true, false)) assertEachPluckCountsOnce(plucks, isTempo, "$cents cents off, no lows under $lowCutHz, loudness $loudness, tempo $isTempo")
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    /** Its lowest notes reach a phone mostly as overtones, which must not be taken for a higher note or a voice. */
    @Test
    fun aWholeSongOfLowNotesIsHeardThroughAPhoneMicrophone() = runTest {
        lesson = lessons.first { it.title == "Happy Birthday" }
        for (lowCutHz in listOf(100.0, 200.0)) for (cents in listOf(-20.0, 20.0)) {
            microphoneLowCutHz = lowCutHz
            centsOff = cents
            val progress = play(wholeLesson(), isTempo = true).last()
            assertTrue("$cents cents off, no lows under $lowCutHz: missed ${progress.missedNoteIndices}", progress.missCount <= 1)
        }
    }

    @Test
    fun aWrongNoteDoesNotLetTheRightOneStillRingingCount() = runTest {
        val dAF = listOf(Pluck(0.5, 0, 9.0), Pluck(1.5, 1, 9.0), Pluck(2.5, 2, 9.0))
        val wrongNotes = listOf(TabNote(2, 0), TabNote(2, 2), TabNote(1, 0), TabNote(0, 0))
        for (wrongNote in wrongNotes) {
            val hits = hitTimes(dAF + Pluck(3.5, 3, 0.4, playedInstead = wrongNote), isTempo = false)
            assertEquals("After $wrongNote", 3, hits.size)
        }
    }
}
