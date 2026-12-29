package com.example.wavefret.practice.jam

import com.example.wavefret.common.music.NoteMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The band names notes, as a guitarist names chords, and the player finds them anywhere on the neck. */
class NoteCallTest {

    private fun callsAt(level: Int) = (0..60).map { RiffComposer(Random(it)).noteCall(level) }

    private fun lettersOf(call: Riff) = call.notes.map { it.letter }

    @Test
    fun aCallNamesTwoNotesOneForEachBar() = callsAt(4).forEach { call ->
        assertTrue(call.isNoteCall)
        assertEquals(listOf(0, 4, 8, 12), call.notes.map { it.step })
        val (first, second) = lettersOf(call).chunked(2)
        assertEquals(1, first.distinct().size)
        assertEquals(1, second.distinct().size)
        assertFalse(first.first() == second.first())
        assertEquals("the band plays the chord it calls", lettersOf(call).let { listOf(it[0], it[2]) }, call.chords.map { NoteMapper.nameOf(it.rootMidi) })
    }

    @Test
    fun onlyNotesThePlayerHasReachedAreCalled() {
        fun lettersAt(level: Int) = callsAt(level).flatMap(::lettersOf).toSet()

        assertEquals(setOf("E", "A", "D", "G"), lettersAt(1))
        assertEquals(setOf("E", "A", "D", "G", "C", "F"), lettersAt(3))
        assertEquals(setOf("E", "A", "D", "G", "C", "F", "B"), lettersAt(4))
        assertEquals(setOf("E", "A", "D", "G", "C", "F", "B"), lettersAt(15))
    }

    private fun wholeSet(level: Double, scoreFor: (Turn) -> TurnScore): Pair<JamConductor, List<Turn>> {
        val conductor = JamConductor(RiffComposer(Random(5)), Random(5), startingLevel = level)
        val turns = mutableListOf<Turn>()
        var turn = conductor.nextTurn(null)
        while (turn != null) {
            turns += turn
            turn = conductor.nextTurn(if (turn.isPlayersTurn) scoreFor(turn) else null)
        }
        return conductor to turns
    }

    private fun score(isGood: Boolean) = if (isGood) TurnScore(4, 4) else TurnScore(0, 4)

    @Test
    fun aSetHasOneCallAndNeverEndsOnIt() {
        val (_, turns) = wholeSet(5.0) { score(isGood = true) }

        assertEquals(1, turns.filter { it.riff.isNoteCall }.map { it.card }.distinct().size)
        assertEquals(TurnLabel.NOTE_CALL, turns.first { it.riff.isNoteCall }.label)
        assertFalse(turns.last().riff.isNoteCall)
    }

    @Test
    fun aMissedCallCostsNothingAndIsNotAskedAgain() {
        val (_, turns) = wholeSet(5.0) { score(isGood = !it.riff.isNoteCall) }
        val (allGood, _) = wholeSet(5.0) { score(isGood = true) }
        val (missed, _) = wholeSet(5.0) { score(isGood = !it.riff.isNoteCall) }

        assertEquals(1, turns.filter { it.riff.isNoteCall }.map { it.card }.distinct().size)
        assertTrue(missed.level > 5.0)
        assertTrue(allGood.level >= missed.level)
    }

    @Test
    fun theFirstGoHidesThePlaceAndLaterOnesShowIt() {
        val (_, turns) = wholeSet(5.0) { score(isGood = !it.riff.isNoteCall) }
        val call = turns.filter { it.riff.isNoteCall }

        assertTrue(call.filter { it.label == TurnLabel.NOTE_CALL }.all { it.hidesPlaces })
        assertTrue(call.any { it.label != TurnLabel.NOTE_CALL })
        assertFalse(call.filter { it.label != TurnLabel.NOTE_CALL }.any { it.hidesPlaces })
    }

    private class Heard(private val sounding: Set<Int>) : Hearing {
        override val nowSeconds = 10.1
        override fun isSounding(midiNumber: Int, ringingMidiNumber: Int?) = midiNumber in sounding
        override fun pluckBetween(fromSeconds: Double, toSeconds: Double) = Pluck(10.0, rise = 5.0)
    }

    private fun hitsWhen(isCall: Boolean, vararg sounding: Int): Int {
        val lowG = riffOf(RiffNote(0, 2, com.example.wavefret.practice.TabNote(0, 3))).copy(isNoteCall = isCall)
        return RiffJudge(lowG, Pulse(60, 0.5), startSeconds = 10.0).judge(Heard(sounding.toSet())).count { it.isHit }
    }

    @Test
    fun aCalledNoteCountsInAnyOctaveButARiffsNoteDoesNot() {
        assertEquals(1, hitsWhen(isCall = true, 31))
        assertEquals(1, hitsWhen(isCall = true, 43))
        assertEquals(0, hitsWhen(isCall = true, 45))
        assertEquals(0, hitsWhen(isCall = false, 43))
    }

    /** A high D also sounds a little like the G an octave and a fifth below it. */
    @Test
    fun aHighNoteIsNotTakenForTheOneFarBelowIt() = assertEquals(0, hitsWhen(isCall = true, 50, 31))
}
