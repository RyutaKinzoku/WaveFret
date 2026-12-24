package com.example.wavefret.practice.jam

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class JamConductorTest {

    private val perfect = TurnScore(hits = 10, notes = 10)
    private val fair = TurnScore(hits = 6, notes = 10)
    private val poor = TurnScore(hits = 2, notes = 10)

    private fun conductor(level: Double = 1.0) = JamConductor(RiffComposer(Random(3)), Random(3), startingLevel = level)

    /** Plays a whole set, answering every turn the player takes with the same score. */
    private fun wholeSet(conductor: JamConductor, scoreFor: (Turn) -> TurnScore): List<Turn> {
        val turns = mutableListOf<Turn>()
        var finished: TurnScore? = null
        while (true) {
            val turn = conductor.nextTurn(finished) ?: return turns
            turns += turn
            finished = if (turn.isPlayersTurn) scoreFor(turn) else null
        }
    }

    @Test
    fun everyRiffIsPlayedToYouBeforeItIsYourTurn() {
        val conductor = conductor()

        val heard = conductor.nextTurn(null)!!
        val answered = conductor.nextTurn(null)!!

        assertTrue(!heard.isPlayersTurn && heard.cue.playsRiff)
        assertTrue(answered.isPlayersTurn && !answered.cue.playsRiff)
        assertEquals(heard.riff, answered.riff)
        assertTrue("a fill hands over", heard.cue.endsWithFill)
    }

    @Test
    fun nailingARiffBringsANewOneAtOnce() {
        val conductor = conductor()
        val first = conductor.nextTurn(null)!!
        conductor.nextTurn(null)

        val next = conductor.nextTurn(perfect)!!

        assertNotEquals(first.riff, next.riff)
        assertEquals(2, next.card)
        assertTrue(next.cue.opensWithCrash)
    }

    @Test
    fun aFairTryGetsAnotherGoStraightAway() {
        val conductor = conductor()
        val first = conductor.nextTurn(null)!!
        conductor.nextTurn(null)

        val again = conductor.nextTurn(fair)!!

        assertTrue(again.isPlayersTurn)
        assertEquals(first.riff, again.riff)
        assertEquals(TurnLabel.AGAIN, again.label)
    }

    @Test
    fun aHardRiffIsStrippedToItsBonesAndThenBuiltBackUp() {
        val conductor = conductor()
        val full = conductor.nextTurn(null)!!.riff
        conductor.nextTurn(null)

        val bones = conductor.nextTurn(poor)!!
        val whole = conductor.nextTurn(perfect)!!

        assertEquals(full.simplified(), bones.riff)
        assertEquals(TurnLabel.SIMPLER, bones.label)
        assertEquals(full, whole.riff)
    }

    @Test
    fun noRiffOutstaysItsWelcome() {
        wholeSet(conductor()) { fair }.dropLast(2).groupBy { it.card }.forEach { (card, turns) ->
            assertTrue("card $card took ${turns.size} turns", turns.size <= 4)
        }
    }

    @Test
    fun aSetEndsWithAnEncoreOfARiffYouNailedAndTheWholeBand() {
        val turns = wholeSet(conductor()) { perfect }

        val encore = turns.filter { it.label == TurnLabel.ENCORE }
        assertEquals(turns.takeLast(encore.size), encore)
        assertTrue(encore.all { it.isPlayersTurn && it.cue.layers == BandCue.FULL_BAND })
        assertTrue(encore.first().riff in turns.dropLast(encore.size).map { it.riff })
    }

    @Test
    fun aSetLastsAFewMinutes() = listOf(perfect, fair, poor).forEach { score ->
        val minutes = wholeSet(conductor(level = 3.0)) { score }.sumOf { it.pulse.riffSeconds } / 60

        assertTrue("$minutes minutes", minutes in 1.5..5.0)
    }

    @Test
    fun theBandGrowsAsYouPlayWellAndNeverLeavesYouAlone() {
        val turns = wholeSet(conductor()) { perfect }
        val struggling = wholeSet(conductor()) { poor }

        assertEquals(1, turns.first().cue.layers)
        assertEquals(BandCue.FULL_BAND, turns[turns.size / 2 + 2].cue.layers)
        assertTrue(struggling.all { it.cue.layers >= 1 })
    }

    @Test
    fun aRiffThatBeatYouComesBackLaterInTheSet() {
        var beaten: Riff? = null
        val turns = wholeSet(conductor(level = 4.0)) { turn ->
            if (turn.card == 2) { if (turn.label != TurnLabel.SIMPLER) beaten = turn.riff; poor } else perfect
        }

        val rematch = turns.first { it.label == TurnLabel.REMATCH }
        assertEquals(beaten, rematch.riff)
        assertTrue(rematch.card > 3)
    }

    @Test
    fun theGrooveChangesDuringTheSetButNeverInTheMiddleOfARiff() {
        val turns = wholeSet(conductor()) { fair }

        assertTrue(turns.map { it.groove }.distinct().size >= 3)
        turns.groupBy { it.card }.values.forEach { assertEquals(1, it.map { turn -> turn.pulse }.distinct().size) }
    }

    @Test
    fun aNewLevelIntroducesItsSkillOnTheVeryNextRiff() {
        val turns = wholeSet(conductor(level = 2.95)) { perfect }

        val introduction = turns.first { it.label == TurnLabel.NEW_SKILL }
        assertEquals(JamSkill.THIRD_FRET, introduction.riff.skill)
        assertEquals(1, turns.count { it.label == TurnLabel.NEW_SKILL && it.riff.skill == JamSkill.THIRD_FRET && !it.isPlayersTurn })
    }

    /** A player who can play the first skills and falls apart on the rest: practice should settle at their edge. */
    @Test
    fun theLevelSettlesWhereThePlayerIsChallengedButNotLost() {
        listOf(2, 5, 8).forEach { ability ->
            var level = 1.0
            repeat(8) { set ->
                val conductor = JamConductor(RiffComposer(Random(set)), Random(set), startingLevel = level)
                val luck = Random(set + 50)
                wholeSet(conductor) { turn ->
                    val chance = if (turn.riff.skill.level <= ability) 0.95 else 0.45
                    TurnScore(hits = turn.riff.notes.count { luck.nextDouble() < chance }, notes = turn.riff.notes.size)
                }
                level = conductor.level
            }
            assertTrue("ability $ability settled at $level", level in ability - 0.5..ability + 2.5)
        }
    }
}
