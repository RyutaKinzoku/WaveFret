package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** Where the bars fall, which a lesson says itself because its length doesn't show it. */
class LessonBarsTest {

    private fun lesson(noteCount: Int, beatsPerBar: Int?, pickupBeats: Double = 0.0) = Exercise(
        "Waltz", BassTunings.STANDARD, 90, List(noteCount) { TabNote(0, it % 5) },
        rhythm = LessonRhythm.oneBeatPerNote(noteCount).copy(beatsPerBar = beatsPerBar, pickupBeats = pickupBeats)
    )

    @Test
    fun barsAndThePickupAreStored() {
        for (waltz in listOf(lesson(7, 3, 1.0), lesson(6, 3), lesson(6, null))) {
            assertEquals(waltz, TabTextParser(BassTunings.STANDARD).parse(TabTextWriter().write(waltz)))
        }
    }

    @Test
    fun aBarNeedsABeatAndThePickupIsShorterThanOne() {
        assertThrows(IllegalArgumentException::class.java) { LessonRhythm.oneBeatPerNote(1).copy(beatsPerBar = 0) }
        assertThrows(IllegalArgumentException::class.java) { LessonRhythm.oneBeatPerNote(1).copy(beatsPerBar = 3, pickupBeats = 3.0) }
        assertThrows(TabParseException::class.java) { TabTextParser(BassTunings.STANDARD).parse("bar: x\nE0") }
    }

    @Test
    fun aPartKeepsItsPlaceInTheBar() {
        val waltz = lesson(10, 3, pickupBeats = 1.0)

        assertEquals(0.0, waltz.excerpt(1..4).rhythm!!.pickupBeats, 0.0)
        assertEquals(2.0, waltz.excerpt(2..5).rhythm!!.pickupBeats, 0.0)
        assertEquals(1.0, waltz.excerpt(6..8).rhythm!!.pickupBeats, 0.0)
    }

    @Test
    fun everyLessonOfTheAppsOwnEndsOnABarLine() {
        for (lesson in BuiltInExercises(TabTextParser(BassTunings.STANDARD)).all()) {
            val rhythm = lesson.rhythm ?: continue
            val leftOver = (LessonTimeline(lesson).totalBeats - rhythm.pickupBeats).mod(rhythm.beatsPerBar!!.toDouble())
            // The pickup may be made up for by a shorter last bar
            assertEquals(lesson.title, 0.0, if (leftOver == 0.0) 0.0 else leftOver + rhythm.pickupBeats - rhythm.beatsPerBar!!, 1e-9)
        }
    }

    /** A long song is learned in parts that start and end where the music does. */
    @Test
    fun aSongIsCutIntoPartsAtItsBars() {
        val song = lesson(100, 4)

        val parts = SongParts.of(song)

        assertEquals(0, parts.first().first)
        assertEquals(99, parts.last().last)
        assertEquals("nothing is left out", (0..99).toList(), parts.flatten())
        assertEquals(listOf(0..31, 32..63, 64..99), parts)
    }

    @Test
    fun aPartNeverStartsInTheMiddleOfABar() {
        val song = lesson(75, 3, pickupBeats = 1.0)

        assertEquals(emptyList<Int>(), SongParts.of(song).drop(1).map { it.first }.filter { (it - 1) % 3 != 0 })
    }

    @Test
    fun aShortLessonIsOnePart() = assertEquals(listOf(0..39), SongParts.of(lesson(40, 4)))

    @Test
    fun barsCanCountEighths() {
        val rhythm = LessonRhythm.oneBeatPerNote(1).copy(beatsPerBar = 7, beatUnit = 8)

        assertEquals(3.5, rhythm.barBeats!!, 0.0)
        assertEquals("a bar later is on a bar line", 0.0, rhythm.pickupFrom(3.5), 1e-9)
        assertThrows(IllegalArgumentException::class.java) { rhythm.copy(pickupBeats = 3.5) }
        assertThrows(IllegalArgumentException::class.java) { rhythm.copy(beatUnit = 5) }
    }

    @Test
    fun clicksLandOnEveryBarLine() {
        assertEquals("waltz, after its pickup", BarClicks(everyBeats = 1.0, barBeats = 3.0, firstBarBeat = 1.0), BarClicks.of(lesson(6, 3, 1.0)))
        val inSeven = lesson(6, 7).let { it.copy(rhythm = it.rhythm!!.copy(beatUnit = 8)) }
        assertEquals(BarClicks(everyBeats = 0.5, barBeats = 3.5, firstBarBeat = 0.0), BarClicks.of(inSeven))
        assertEquals("unknown bars count in four", BarClicks(1.0, 4.0, 0.0), BarClicks.of(lesson(6, null)))
    }
}
