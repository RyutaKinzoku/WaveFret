package com.example.wavefret.practice

import com.example.wavefret.common.music.NoteMapper
import com.example.wavefret.common.music.BassTunings
import org.junit.Assert.assertEquals
import org.junit.Test

/** A run started by plucking the open E, while that E is still ringing. */
class PluckStartedSessionTest {

    private val openE = TabNote(stringIndex = 0, fret = 0)
    private val openA = TabNote(stringIndex = 1, fret = 0)
    private val openEHz = NoteMapper.frequencyOf(28)
    private val openAHz = NoteMapper.frequencyOf(33)

    private fun sessionFor(vararg notes: TabNote): PracticeSession {
        val exercise = Exercise("Test", BassTunings.STANDARD, tempoBpm = 60, notes = notes.toList())
        val hitConfirmer = HitConfirmer()
        return PluckStartedSession.guard(WaitModePracticeSession(exercise, NoteMatcher(), hitConfirmer), hitConfirmer)
    }

    /** The first reading of a string that already rings looks like a pluck to the attack detector. */
    private fun PracticeSession.ringOn(readings: Int): PracticeProgress {
        onAttack()
        return List(readings) { onPitchDetected(openEHz, 0) }.last()
    }

    @Test
    fun theEThatStartedTheRunIsNotItsFirstNote() = assertEquals(0, sessionFor(openE, openA).ringOn(100).hitCount)

    @Test
    fun pluckingTheEAgainIsTheFirstNote() {
        val session = sessionFor(openE, openA)
        session.ringOn(20)

        session.onAttack()

        assertEquals(1, List(3) { session.onPitchDetected(openEHz, 0) }.last().hitCount)
    }

    /** A soft first note over a loud ringing E might not be heard as a new pluck, and doesn't need to be. */
    @Test
    fun anotherFirstNoteNeedsNoNewPluck() {
        val session = sessionFor(openA, openE)
        session.ringOn(20)

        assertEquals(1, List(3) { session.onPitchDetected(openAHz, 0) }.last().hitCount)
    }
}
