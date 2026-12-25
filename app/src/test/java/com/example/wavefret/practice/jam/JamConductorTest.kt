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

    /** Moves on to the player's next turn. */
    private fun JamConductor.playersTurn(finished: TurnScore? = null): Turn {
        var turn = nextTurn(finished)!!
        while (!turn.isPlayersTurn) turn = nextTurn(null)!!
        return turn
    }

    /** The complaint this rule answers: a riff heard once and then asked for two or three times, one of them changed. */
    @Test
    fun whateverYouPlayYouHaveJustHeardAndHadTimeToGetReadyFor() = listOf(perfect, fair, poor).forEach { score ->
        val rounds = wholeSet(conductor()) { score }.chunked(3)

        rounds.forEach { round ->
            assertEquals(listOf(TurnPhase.LISTEN, TurnPhase.GET_READY, TurnPhase.PLAY), round.map { it.phase })
            assertEquals("one riff per round", 1, round.map { it.riff }.distinct().size)
            assertEquals("one reason per round", 1, round.map { it.label }.distinct().size)
        }
        assertTrue(rounds.any { it.first().label == TurnLabel.ENCORE })
    }

    @Test
    fun nailingARiffBringsANewOne() {
        val conductor = conductor()
        val first = conductor.playersTurn()

        val next = conductor.nextTurn(perfect)!!

        assertNotEquals(first.riff, next.riff)
        assertEquals(2, next.card)
        assertTrue(next.cue.opensWithCrash)
    }

    @Test
    fun aFairTryGetsAnotherGoAtTheSameRiff() {
        val conductor = conductor()
        val first = conductor.playersTurn()

        val again = conductor.playersTurn(fair)

        assertEquals(first.riff, again.riff)
        assertEquals(TurnLabel.AGAIN, again.label)
    }

    @Test
    fun aHardRiffIsStrippedToItsBonesAndThenBuiltBackUp() {
        val conductor = conductor()
        val full = conductor.playersTurn().riff

        val bones = conductor.playersTurn(poor)
        val whole = conductor.playersTurn(perfect)

        assertEquals(full.simplified(), bones.riff)
        assertEquals(TurnLabel.SIMPLER, bones.label)
        assertEquals(full, whole.riff)
    }

    @Test
    fun noRiffOutstaysItsWelcome() {
        /** Struggles with every riff but manages its bones, which takes the most goes. */
        val turns = wholeSet(conductor()) { if (it.label == TurnLabel.SIMPLER) perfect else poor }

        turns.filter { it.isPlayersTurn }.groupBy { it.card }.forEach { (card, goes) ->
            assertTrue("card $card took ${goes.size} goes", goes.size <= 3)
        }
    }

    @Test
    fun aSetEndsWithAnEncoreOfARiffYouNailedAndTheWholeBand() {
        val turns = wholeSet(conductor()) { perfect }

        val encore = turns.filter { it.label == TurnLabel.ENCORE }
        assertEquals(turns.takeLast(encore.size), encore)
        assertEquals(1, encore.count { it.isPlayersTurn })
        assertTrue(encore.all { it.cue.layers == BandCue.FULL_BAND })
        assertTrue(encore.first().riff in turns.dropLast(encore.size).map { it.riff })
    }

    @Test
    fun aSetLastsAFewMinutes() = listOf(1.0, 3.0).forEach { level ->
        listOf(perfect, fair, poor).forEach { score ->
            val minutes = wholeSet(conductor(level)) { score }.sumOf { it.seconds } / 60

            assertTrue("$minutes minutes", minutes in 1.5..4.5)
        }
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
        assertEquals(1, turns.count { it.label == TurnLabel.NEW_SKILL && it.riff.skill == JamSkill.THIRD_FRET && it.isPlayersTurn })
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
