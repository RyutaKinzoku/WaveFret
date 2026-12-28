package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Repeat signs and tempos belong to a bar, whichever of its notes was tapped. */
class BarSignsTest {

    private fun song(extra: String = "") = TabTextParser(BassTunings.STANDARD).parse(
        "tempo: 80\nE1 E2 E3 E4 E5 E6 E7 E8 E9\nbeats: 1 1 1 1 2 2 1 1 2\nrests: 0 0 0 0 0 0 0 0 0 0\nbar: 4\n$extra"
    )

    @Test
    fun theSignsOfABarShowOnAnyOfItsNotes() {
        val editor = LessonEditor(song("mark: 5 repeat-start tempo=90\nmark: 6 repeat-end=3 slap"))

        for (index in 4..5) {
            val shown = editor.notationAt(index)
            assertTrue(shown.startsRepeat)
            assertEquals(90, shown.tempoBpm)
            assertEquals(3, shown.repeatTimes)
        }
        assertEquals(emptySet<NoteMark>(), editor.notationAt(4).marks)
        assertFalse(editor.notationAt(3).startsRepeat)
    }

    @Test
    fun changingABarFromOneNoteChangesItOnce() {
        val editor = LessonEditor(song("mark: 5 repeat-start tempo=90\nmark: 6 repeat-end=3 slap"))
        val changed = editor.setNotation(5, editor.notationAt(5).copy(tempoBpm = null, repeatTimes = 2, lyric = "la")).lesson

        assertEquals(Notation(startsRepeat = true, repeatTimes = 2), changed.notes[4].notation)
        assertEquals(Notation(marks = setOf(NoteMark.SLAP), lyric = "la"), changed.notes[5].notation)
    }

    @Test
    fun repeatSignsStandAtTheEdgesOfTheirBars() {
        val lesson = song("mark: 6 repeat-start\nmark: 7 repeat-end=2\nmark: 9 repeat-end=3")

        assertEquals(
            listOf(RepeatSign(4, 0, isStart = true), RepeatSign(9, 0, isStart = false, times = 3)),
            RepeatSign.allIn(lesson.copy(notes = lesson.notes.map { if (it.fret == 7) it.copy(notation = Notation()) else it }))
        )
        // Notes 7 to 9 are one bar, which has only one end
        assertEquals(3, RepeatSign.allIn(lesson).last().times)
    }

    @Test
    fun aRepeatCanEndInsideALongNote() {
        val lesson = TabTextParser(BassTunings.STANDARD).parse("tempo: 80\nE1 E2 E3\nbeats: 2 4 2\nrests: 0 0 0 0\nbar: 4\nmark: 1 repeat-end=2")

        assertEquals(listOf(RepeatSign(1, 1, isStart = false, times = 2)), RepeatSign.allIn(lesson))
    }

    @Test
    fun aRecordingHasNoBarsToMark() {
        val recorded = song("mark: 5 repeat-start").copy(rhythm = null, noteOnsetsMillis = List(9) { it * 500L })

        assertEquals(emptyList<RepeatSign>(), RepeatSign.allIn(recorded))
        assertNull(BarLines(recorded).barOf(0))
    }
}
