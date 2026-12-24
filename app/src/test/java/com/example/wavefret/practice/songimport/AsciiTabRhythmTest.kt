package com.example.wavefret.practice.songimport

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.LessonRhythm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rhythm read from ASCII tabs written the many ways people write them. */
class AsciiTabRhythmTest {

    private val parser = AsciiTabParser(BassTunings.STANDARD)

    private fun tab(vararg lowLines: String, above: String? = null, below: String? = null): String {
        val lineLength = lowLines.last().length
        val empty = lowLines.last().map { if (it == '|') '|' else '-' }.joinToString("")
        val lines = List(4 - lowLines.size) { empty } + lowLines
        return listOfNotNull(above, *lines.mapIndexed { index, line -> "GDAE"[index] + line.padEnd(lineLength, '-') }.toTypedArray(), below).joinToString("\n")
    }

    private fun rhythmOf(tabText: String): LessonRhythm = parser.parse(tabText).rhythm!!

    @Test
    fun theSpacingInsideABarGivesTheBeats() {
        val rhythm = rhythmOf(tab("|0---0-0---0-3---|"))

        assertEquals(listOf(1.0, 0.5, 1.0, 0.5, 1.0), rhythm.noteBeats)
        assertTrue("spacing is only a guess", rhythm.isGuess)
    }

    @Test
    fun aDashAfterTheBarLineIsPaddingNotTime() {
        assertEquals(listOf(1.0, 0.5, 1.0, 0.5, 1.0), rhythmOf(tab("|-0---0-0---0-3---|")).noteBeats)
    }

    @Test
    fun aTabMayBeTightOrWide() {
        assertEquals(listOf(1.0, 1.0, 1.0, 1.0), rhythmOf(tab("|0-0-3-3-|")).noteBeats)
        assertEquals(listOf(1.0, 0.5, 0.5, 2.0), rhythmOf(tab("|0-------0---3---5---------------|")).noteBeats)
    }

    @Test
    fun barsOfDifferentWidthsLastTheSame() {
        val rhythm = rhythmOf(tab("|0---3---|0-0-0-0-3-3-3-3-|"))

        assertEquals(listOf(2.0, 2.0) + List(8) { 0.5 }, rhythm.noteBeats)
    }

    @Test
    fun aLongEmptyStretchIsSilence() {
        val rhythm = rhythmOf(tab("|0---------------|0---0-----------|"))

        assertEquals(listOf(2.0, 1.0, 2.0), rhythm.noteBeats)
        assertEquals(listOf(0.0, 2.0, 0.0), rhythm.restBeatsBefore)
        assertEquals(1.0, rhythm.restBeatsAtEnd, 0.0)
    }

    @Test
    fun aDeadNoteStopsTheOneBeforeIt() {
        val rhythm = rhythmOf(tab("|0---x---3---x---|"))

        assertEquals(listOf(1.0, 1.0), rhythm.noteBeats)
        assertEquals(listOf(0.0, 1.0), rhythm.restBeatsBefore)
    }

    @Test
    fun severalSystemsFollowOnFromEachOther() {
        val twoSystems = tab("|0---0---0---0---|") + "\n\nChorus\n" + tab("|3-3-3-3-3-3-3-3-|")

        assertEquals(List(4) { 1.0 } + List(8) { 0.5 }, rhythmOf(twoSystems).noteBeats)
    }

    @Test
    fun crampedNotesStillFillTheirBar() {
        val rhythm = rhythmOf(tab("|0-3-5-3-5-|0---0---0---0---|"))

        assertEquals(4.0, rhythm.noteBeats.take(5).sum() + rhythm.restBeatsBefore.take(6).sum(), 1e-9)
    }

    @Test
    fun lettersAboveTheTabAreTheRhythmItself() {
        val rhythm = rhythmOf(tab("|-0-0-3-5-|", above = "  Q E E H"))

        assertEquals(listOf(1.0, 0.5, 0.5, 2.0), rhythm.noteBeats)
        assertFalse(rhythm.isGuess)
    }

    @Test
    fun aLetterWithNothingUnderItIsARestAndADotMakesItLonger() {
        val rhythm = rhythmOf(tab("|-0----3--5-|", above = "  Q. E Q  Q"))

        assertEquals(listOf(1.5, 1.0, 1.0), rhythm.noteBeats)
        assertEquals(listOf(0.0, 0.5, 0.0), rhythm.restBeatsBefore)
    }

    @Test
    fun aCountUnderTheTabIsTheRhythmToo() {
        val rhythm = rhythmOf(tab("|-0-----3-0-----5---|", below = "  1 + 2 + 3 + 4 + "))

        assertEquals(listOf(1.5, 0.5, 1.5, 0.5), rhythm.noteBeats)
        assertFalse(rhythm.isGuess)
    }

    @Test
    fun ordinaryWordsAboveATabAreNotARhythm() {
        assertTrue(rhythmOf(tab("|0---0---0---0---|", above = "  The west queen")).isGuess)
    }

    @Test
    fun withoutBarLinesNothingIsPretended() {
        assertNull(parser.parse(tab("-0--0----3-5---0--")).rhythm)
    }

    @Test
    fun aChordCountsOnceAsItsLowestNote() {
        val parsed = parser.parse(tab("|2-------2-------|", "|0-------0-------|"))

        assertEquals(2, parsed.notes.size)
        assertEquals(listOf(2.0, 2.0), parsed.rhythm!!.noteBeats)
    }

    @Test
    fun aPastedTabBecomesALessonWithItsRhythm() {
        val importer = SongImporter(parser, com.example.wavefret.practice.TabTextParser(BassTunings.STANDARD))

        val lesson = importer.import(tab("|0---0-0---0-3---|"), title = "Mine", tempoBpm = 90)

        assertEquals(listOf(1.0, 0.5, 1.0, 0.5, 1.0), lesson.rhythm!!.noteBeats)
    }

    @Test
    fun aWaltzHasThreeBeatsInABar() {
        val rhythm = rhythmOf("Time signature: 3/4\n" + tab("|0---3---5---|"))

        assertEquals(listOf(1.0, 1.0, 1.0), rhythm.noteBeats)
    }

    @Test
    fun oneEndlessBarIsNotABar() {
        assertNull(parser.parse(tab("|" + "0--".repeat(20) + "|")).rhythm)
    }

    @Test
    fun repeatSignsAreNotTime() {
        val rhythm = rhythmOf(tab("||:0---0-0---0-3---:||"))

        assertEquals(listOf(1.0, 0.5, 1.0, 0.5, 1.0), rhythm.noteBeats)
    }

    @Test
    fun cuttingATabOutOfAPageKeepsItsRhythmLines() {
        val lettered = tab("|-0-0-3-5-|", above = "  Q E E H")
        val counted = tab("|-0-----3-0-----5---|", below = "  1 + 2 + 3 + 4 + ")

        val cut = parser.extractTab("Menu\nLogin\n\n$lettered\n\n$counted\nComments (3)")!!

        assertEquals("$lettered\n\n$counted", cut)
    }

    @Test
    fun aTabReadFromAPictureHasNoRhythmToOffer() {
        val written = AsciiTabWriter(BassTunings.STANDARD).write(listOf(List(4) { listOf(com.example.wavefret.practice.TabNote(0, it)) }))

        assertNull(parser.parse(written).rhythm)
    }
}
