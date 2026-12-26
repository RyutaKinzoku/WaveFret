package com.example.wavefret.practice.reading

import com.example.wavefret.common.music.NoteMapper
import com.example.wavefret.practice.TabNote
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Test

/** A string that is out of tune must not be taken for a wrong note, nor a wrong note for a bad string. */
class StringTuningWatchTest {

    private val openA = TabNote(1, 0)
    private val cOnA = TabNote(1, 3)

    private fun hz(midi: Int, cents: Int) = NoteMapper.frequencyOf(midi) * 2.0.pow(cents / 1_200.0)

    private fun StringTuningWatch.hear(note: TabNote, midi: Int, cents: Int = 0): StringTuning =
        (0 until 5).map { onPitch(note, hz(midi, cents)) }.last()

    @Test
    fun anOpenStringALittleOutIsTheStringsFault() {
        assertEquals(StringTuning.TOO_LOW, StringTuningWatch().hear(openA, 33, -45))
        assertEquals(StringTuning.TOO_HIGH, StringTuningWatch().hear(openA, 33, 60))
    }

    @Test
    fun nothingPlaysLowerThanTheOpenESoThatStringIsLow() {
        assertEquals(StringTuning.TOO_LOW, StringTuningWatch().hear(TabNote(0, 0), 28, -160))
    }

    @Test
    fun notesInTuneAndOtherNotesAreJudgedAsUsual() {
        val watch = StringTuningWatch()

        assertEquals("in tune", StringTuning.FINE, watch.hear(openA, 33, 15))
        assertEquals("the fret next to it", StringTuning.FINE, watch.hear(openA, 34))
        assertEquals("another string", StringTuning.FINE, watch.hear(openA, 38, 10))
        assertEquals("the right fret", StringTuning.FINE, watch.hear(cOnA, 36, -20))
    }

    @Test
    fun aFrettedNoteThatIsOffAsksForTheOpenStringFirst() {
        val watch = StringTuningWatch()

        assertEquals("pressing hard bends a string too", StringTuning.CHECK_OPEN_STRING, watch.hear(cOnA, 36, -60))
        assertEquals(StringTuning.TOO_LOW, watch.hear(cOnA, 33, -60))
        assertEquals("still ringing, so not an answer", StringTuning.TOO_LOW, watch.hear(cOnA, 33, -60))
        watch.onPitch(cOnA, null)
        assertEquals("after that it is a wrong note like any other", StringTuning.FINE, watch.hear(cOnA, 33))
    }

    @Test
    fun ifTheOpenStringIsFineItWasTheFret() {
        val watch = StringTuningWatch()
        watch.hear(cOnA, 36, -60)

        assertEquals(StringTuning.OPEN_STRING_IS_FINE, watch.hear(cOnA, 33, 5))
        assertEquals("and it isn't asked again", StringTuning.FINE, watch.hear(cOnA, 36, -60))
    }

    @Test
    fun aPitchStillMovingSaysNothing() {
        val watch = StringTuningWatch()

        assertEquals(List(4) { StringTuning.WAIT }, listOf(-50, 20, -60, 40).map { watch.onPitch(openA, hz(33, it)) }.map { if (it == StringTuning.FINE) StringTuning.WAIT else it })
    }
}
