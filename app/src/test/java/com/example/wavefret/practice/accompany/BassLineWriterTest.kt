package com.example.wavefret.practice.accompany

import com.example.wavefret.practice.LessonTimeline
import com.example.wavefret.practice.TabTextParser
import com.example.wavefret.practice.TabTextWriter
import com.example.wavefret.common.music.BassTunings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A bass part for any chords, so that no song is out of reach. */
class BassLineWriterTest {

    private val writer = BassLineWriter()

    private fun chords(text: String) = (ChordSymbolParser().parse(text) as ChordSymbolParser.Parsed.Chords).chords

    private fun midis(text: String, style: BassLineStyle, beatsPerBar: Int = 4) =
        writer.write("Line", chords(text), style, beatsPerBar, 80).notes.map { listOf(28, 33, 38, 43)[it.stringIndex] + it.fret }

    @Test
    fun rootsAreTheLowestOnesOfEachChord() = assertEquals(listOf(36, 36, 31, 31, 33), midis("C G Am", BassLineStyle.ROOTS))

    @Test
    fun fifthsStayNear() {
        assertEquals("G up to D, C down to G", listOf(31, 38, 36, 31, 31), midis("G C G", BassLineStyle.ROOT_AND_FIFTH))
        assertEquals("a waltz answers twice", listOf(31, 38, 38, 36), midis("G C", BassLineStyle.ROOT_AND_FIFTH, beatsPerBar = 3))
    }

    @Test
    fun aDiminishedChordHasItsOwnFifth() = assertEquals(listOf(35, 29, 36), midis("Bdim C", BassLineStyle.ROOT_AND_FIFTH))

    /** Root, third, fifth, and a half step into the next chord. */
    @Test
    fun walkingLeadsIntoTheNextChord() = assertEquals(listOf(33, 36, 40, 37, 38), midis("Am D", BassLineStyle.WALKING))

    @Test
    fun everyLineFillsItsBarsAndCanBeSaved() {
        for (style in BassLineStyle.entries) for (beatsPerBar in listOf(3, 4)) for (text in listOf("C G Am F", "E E/G# A B7 E", "F#m7b5 B♭ E♭ A♭")) {
            val lesson = writer.write("Line", chords(text), style, beatsPerBar, 80)
            assertEquals("$style $beatsPerBar $text", chords(text).size * beatsPerBar.toDouble(), LessonTimeline(lesson).totalBeats, 0.0)
            assertEquals(lesson, TabTextParser(BassTunings.STANDARD).parse(TabTextWriter().write(lesson)))
            assertTrue(lesson.notes.all { it.fret <= 7 })
        }
    }
}
