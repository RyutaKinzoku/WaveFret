package com.example.wavefret.practice.accompany

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Following chords as they come: the first note of each change is what matters. */
class FollowRunTest {

    // 60 BPM in 4/4: a count-in bar, then one chord every 4 seconds
    private val run = FollowRun((ChordSymbolParser().parse("C C G Am") as ChordSymbolParser.Parsed.Chords).chords, beatsPerBar = 4, tempoBpm = 60)

    @Test
    fun oneBarIsCountedFirst() {
        assertNull(run.barAt(3.9))
        assertEquals(0, run.barAt(4.0))
        assertEquals(3, run.barAt(19.9))
        assertTrue(run.isOver(20.0))
        assertEquals(3, run.countAt(2.5))
    }

    @Test
    fun aChordThatStaysIsNotAChange() = assertEquals(3, run.changeCount)

    @Test
    fun theRootInAnyOctaveCatchesTheChange() {
        run.onNote(48, 4.1)
        run.onNote(31, 12.9)

        assertEquals(2, run.caughtCount)
        assertEquals(listOf(true, null, true, null), (0..3).map(run::wasCaught))
    }

    @Test
    fun aLittleEarlyIsFineAndLateIsNot() {
        run.onNote(31, 11.8)
        run.onNote(33, 18.5)

        assertEquals(1, run.caughtCount)
        assertEquals(true, run.wasCaught(2))
    }

    @Test
    fun anotherNoteFirstDoesNotSpoilIt() {
        run.onNote(35, 4.1)
        run.onNote(36, 4.9)

        assertEquals(1, run.caughtCount)
    }

    @Test
    fun aRunIsLongEnoughToLearnFrom() {
        val four = (ChordSymbolParser().parse("C G Am F") as ChordSymbolParser.Parsed.Chords).chords
        assertEquals(16, FollowRun.longEnough(four).size)
        assertEquals(40, FollowRun.longEnough(List(10) { four }.flatten()).size)
    }

    @Test
    fun surprisesAreInGuitarKeysAndDiffer() {
        val random = Random(1)
        val surprises = List(20) { GuitarProgressions.surprise(random) }

        assertTrue(surprises.toSet().size > 10)
        assertEquals("G D Em C", GuitarProgressions.ALL.first().inKey(GuitarProgressions.KEYS.first()).joinToString(" ") { it.name(false) })
        assertNotEquals(surprises[0], surprises[1])
    }

    @Test
    fun minorProgressionsAreInMinorKeys() {
        val minor = GuitarProgressions.ALL.first { it.isMinor }

        assertTrue(GuitarProgressions.keysFor(minor).all { it.isMinor })
        assertEquals("Am G F E", GuitarProgressions.ALL.first { it.degrees == listOf(0 to ChordKind.MINOR, 10 to ChordKind.MAJOR, 8 to ChordKind.MAJOR, 7 to ChordKind.MAJOR) }
            .inKey(GuitarProgressions.Key(9, isMinor = true)).joinToString(" ") { it.name(false) })
    }
}
