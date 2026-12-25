package com.example.wavefret.practice.jam

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Checks what must hold for every riff, over many composed ones. */
class RiffComposerTest {

    private fun riffs(skill: JamSkill, count: Int = 400): List<Riff> {
        val composer = RiffComposer(Random(5))
        return List(count) { composer.composeFor(skill) }
    }

    private fun forEverySkill(check: (JamSkill, Riff) -> Unit) = JamSkill.entries.forEach { skill -> riffs(skill).forEach { check(skill, it) } }

    @Test
    fun theFirstSkillNeedsNoFrettingAtAll() {
        assertTrue(riffs(JamSkill.OPEN_STRINGS).all { riff -> riff.notes.all { it.tabNote.fret == 0 } })
    }

    @Test
    fun fretsArriveOneAtATime() {
        assertEquals(setOf(0, 3), riffs(JamSkill.THIRD_FRET).flatMap { it.notes }.map { it.tabNote.fret }.toSet())
        assertEquals(setOf(0, 2, 3), riffs(JamSkill.SECOND_FRET).flatMap { it.notes }.map { it.tabNote.fret }.toSet())
    }

    @Test
    fun everyRiffFitsUnderOneHandWithoutShifting() = forEverySkill { skill, riff ->
        val fretted = riff.notes.map { it.tabNote.fret }.filter { it > 0 }
        val span = if (fretted.isEmpty()) 0 else fretted.max() - fretted.min()
        assertTrue("$skill spans $span frets", span <= 5)
        assertTrue(riff.notes.all { it.tabNote.stringIndex in 0..3 && it.tabNote.fret in 0..12 })
    }

    @Test
    fun everyRiffStartsOnTheDownbeatOnItsHomeNote() = forEverySkill { _, riff ->
        val first = riff.notes.first()
        assertEquals(0, first.step)
        assertEquals(riff.chords.first().rootMidi % 12, first.midiNumber % 12)
    }

    @Test
    fun theSecondHalfAnswersTheFirstInTheSameRhythm() = forEverySkill { skill, riff ->
        val (question, answer) = riff.notes.map { it.step }.partition { it < Riff.STEPS_PER_ROW }
        val shared = answer.map { it - Riff.STEPS_PER_ROW }.count { it in question }
        assertTrue("$skill: $question then $answer", shared * 2 >= answer.size && answer.isNotEmpty())
    }

    @Test
    fun thereIsRoomToBreatheBeforeTheRiffComesRoundAgain() = forEverySkill { skill, riff ->
        if (skill != JamSkill.RUNNING_EIGHTHS) assertTrue("$skill", riff.notes.last().step < Riff.STEPS - 1)
    }

    @Test
    fun silenceIsPartOfNearlyEverySkill() = forEverySkill { skill, riff ->
        val playedSteps = riff.notes.sumOf { it.lengthSteps }
        if (skill != JamSkill.RUNNING_EIGHTHS && skill != JamSkill.WALKING) assertTrue("$skill", playedSteps < Riff.STEPS)
    }

    @Test
    fun aRiffForASkillUsesThatSkill() {
        assertTrue(riffs(JamSkill.THIRD_FRET).all { riff -> riff.notes.any { it.tabNote.fret == 3 } })
        assertTrue(riffs(JamSkill.OFF_BEAT).all { riff -> riff.notes.any { it.step % Riff.STEPS_PER_BEAT == 1 } })
        assertTrue(riffs(JamSkill.OCTAVES).all { riff -> riff.notes.any { note -> note.midiNumber == riff.notes.first().midiNumber + 12 } })
        assertTrue(riffs(JamSkill.MOVING_SHAPES).all { riff -> riff.chords[0] != riff.chords[1] })
        assertTrue(riffs(JamSkill.MAJOR_SOUND).all { riff -> riff.hasNoteAboveHome(4) && riff.chords.all { it.quality == ChordQuality.DOMINANT_SEVENTH } })
        assertTrue(riffs(JamSkill.BLUE_NOTE).all { it.hasNoteAboveHome(6) })
        assertTrue(riffs(JamSkill.DISCO_OCTAVES).all { it.hasNoteAboveHome(12) })
        assertTrue(riffs(JamSkill.DRIVING_CHANGES).all { riff -> riff.chords[0] != riff.chords[1] })
        assertTrue(riffs(JamSkill.FULL_SPEED).all { riff -> riff.notes.all { it.tabNote.fret >= 5 } })
    }

    private fun Riff.hasNoteAboveHome(semitones: Int) = notes.any { it.midiNumber == notes.first().midiNumber + semitones }

    /** The last levels put it all together, so none may be a rest from the ones before. */
    @Test
    fun theLastLevelsNeverLetUp() = listOf(JamSkill.DISCO_OCTAVES, JamSkill.DRIVING_CHANGES, JamSkill.FULL_SPEED).forEach { skill ->
        assertTrue("$skill", riffs(skill).all { it.notes.size >= 12 })
    }

    @Test
    fun riffsHardlyEverRepeat() {
        JamSkill.entries.drop(2).forEach { skill ->
            val different = riffs(skill).map { it.notes }.distinct().size
            assertTrue("$skill made only $different different riffs of 400", different > 200)
        }
    }

    @Test
    fun laterSkillsAskForMoreNotes() {
        fun averageNotes(skill: JamSkill) = riffs(skill).map { it.notes.size }.average()

        assertTrue(averageNotes(JamSkill.OPEN_STRINGS) < averageNotes(JamSkill.OFF_BEAT))
        assertTrue(averageNotes(JamSkill.OFF_BEAT) < averageNotes(JamSkill.RUNNING_EIGHTHS))
    }

    @Test
    fun aLevelMostlyPractisesItsNewSkillAndSometimesAnEarlierOne() {
        val composer = RiffComposer(Random(5))
        val skills = List(400) { composer.compose(level = 4).skill }

        assertTrue(skills.count { it == JamSkill.SECOND_FRET } in 200..320)
        assertTrue(skills.all { it.ordinal in 1..3 })
    }

    @Test
    fun theSameSeedComposesTheSameRiff() {
        assertEquals(RiffComposer(Random(9)).compose(6), RiffComposer(Random(9)).compose(6))
    }

    @Test
    fun noRiffIsStuckOnOneNote() = forEverySkill { skill, riff ->
        assertTrue("$skill", riff.notes.map { it.midiNumber }.distinct().size > 1)
    }

    @Test
    fun aWalkingLineKeepsMovingAndLeadsBackHome() = riffs(JamSkill.WALKING).forEach { riff ->
        val pitches = riff.notes.map { it.midiNumber }
        assertTrue("$pitches", pitches.zipWithNext().all { (note, next) -> note != next })
        assertEquals(1, kotlin.math.abs(pitches.last() - pitches.first()))
    }
}
