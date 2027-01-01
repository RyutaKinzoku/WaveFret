package com.example.wavefret.practice.reading

import com.example.wavefret.common.music.NoteMapper
import com.example.wavefret.practice.TabNote
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Test

/** One note asked at a time, answered on the bass. */
class NoteQuestionListenerTest {

    private val played = mutableListOf<Int>()
    private val strings = mutableListOf<StringTuning>()
    private val listener = NoteQuestionListener(CoroutineScope(Dispatchers.Unconfined), { played += it }, { strings += it })

    private fun hear(midi: Int?, cents: Double = 0.0) = repeat(6) {
        listener.onPitch(midi?.let { NoteMapper.frequencyOf(it) * Math.pow(2.0, cents / 1200) })
    }

    @Test
    fun theNoteBeforeStillRingingIsNotAnAnswer() {
        listener.ask(TabNote(0, 3))
        hear(31)
        listener.ask(TabNote(0, 1), ringingMidi = 31)
        hear(null)
        hear(31)
        assertEquals(listOf(31), played)
        hear(33)
        hear(29)
        assertEquals(listOf(31, 33, 29), played)
    }

    @Test
    fun theNoteBeforePlayedAgainAfterQuietIsAnAnswer() {
        listener.ask(TabNote(0, 1), ringingMidi = 31)
        repeat(2) { hear(null) }
        hear(31)
        assertEquals(listOf(31), played)
    }

    @Test
    fun nothingIsAnsweredBetweenQuestions() {
        listener.ask(null)
        hear(31)
        hear(33, cents = 45.0)
        assertEquals(emptyList<Int>(), played + strings)
    }

    @Test
    fun aStringOutOfTuneIsSaidInsteadOfAnswered() {
        listener.ask(TabNote(1, 0))
        hear(33, cents = -45.0)
        assertEquals(emptyList<Int>(), played)
        assertEquals(StringTuning.TOO_LOW, strings.last())
    }
}
