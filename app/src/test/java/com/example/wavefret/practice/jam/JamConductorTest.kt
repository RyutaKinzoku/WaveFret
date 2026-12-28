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

    /** A perfect set used to jump more than two levels, so the next one asked for several new things at once. */
    @Test
    fun aSetBringsAtMostOneNewSkillHoweverWellItGoes() = repeat(50) { seed ->
        listOf(1.0, 1.9, 4.5).forEach { start ->
            val conductor = JamConductor(RiffComposer(Random(seed)), Random(seed), startingLevel = start)

            wholeSet(conductor) { perfect }

            assertTrue("from $start to ${conductor.level}", conductor.level > start && conductor.level < start.toInt() + 2)
        }
    }

    /** Plays every set there can be: each go nailed, half right or missed, in every combination. */
    @Test
    fun everyPossibleSetKeepsItsPromises() {
        val outcomes = listOf(perfect, fair, poor)
        val pending = ArrayDeque(listOf(emptyList<TurnScore>()))
        var sets = 0
        while (pending.isNotEmpty()) {
            val script = pending.removeLast()
            var goes = 0
            val conductor = conductor(level = 4.5)
            val turns = mutableListOf<Turn>()
            var finished: TurnScore? = null
            while (true) {
                val turn = conductor.nextTurn(finished) ?: break
                turns += turn
                finished = if (turn.isPlayersTurn && turn.label != TurnLabel.ENCORE) script.getOrNull(goes++) ?: break else null
            }
            if (goes > script.size) {
                outcomes.forEach { pending.addLast(script + it) }
                continue
            }
            sets++
            assertTrue("heard, counted in, then played", turns.chunked(3).all { round -> round.map { it.phase } == TurnPhase.entries && round.map { it.riff }.distinct().size == 1 })
            assertTrue("no riff is asked for more than 3 times", turns.filter { it.isPlayersTurn }.groupBy { it.card }.values.all { it.size <= 3 })
            assertTrue("one new skill at most", turns.filter { it.label == TurnLabel.NEW_SKILL }.map { it.riff.skill }.distinct().size <= 1)
            assertTrue("level ${conductor.level}", conductor.level >= 1.0 && conductor.level < 6.0)
            assertEquals("six riffs, the last one the encore", listOf(1, 2, 3, 4, 5, 6), turns.map { it.card }.distinct())
            assertEquals(TurnLabel.ENCORE, turns.last().label)
        }
        assertTrue("only $sets sets", sets > 5_000)
    }

    /** Mastery is a place you can reach, not a bar that stops just short of full. */
    @Test
    fun theLastLevelCanBeFinished() {
        var level = 1.0
        val sets = generateSequence(1) { it + 1 }.first { seed ->
            level = JamConductor(RiffComposer(Random(seed)), Random(seed), level).also { wholeSet(it) { perfect } }.level
            level >= JamSkill.entries.size + 1 || seed == 60
        }

        assertEquals(JamSkill.entries.size + 1.0, level, 0.0)
        assertTrue("took $sets sets", sets in 10..30)
        val afterwards = wholeSet(JamConductor(RiffComposer(Random(1)), Random(1), level)) { perfect }
        assertTrue("nothing new is left to announce", afterwards.none { it.label == TurnLabel.NEW_SKILL })
    }

    @Test
    fun aRiffThatBeatYouIsFollowedByOneFromASkillYouAlreadyHave() = repeat(50) { seed ->
        val conductor = JamConductor(RiffComposer(Random(seed)), Random(seed), startingLevel = 4.5)
        val turns = wholeSet(conductor) { if (it.card == 2) poor else perfect }

        val next = turns.first { it.card == 3 }.riff
        assertTrue("${next.skill}", next.skill < JamSkill.SECOND_FRET)
    }

    @Test
    fun nailingFewerThanHalfTheRiffsNeverRaisesTheLevel() = repeat(50) { seed ->
        val conductor = JamConductor(RiffComposer(Random(seed)), Random(seed), startingLevel = 4.5)

        wholeSet(conductor) { if (it.card <= 2) perfect else poor }

        assertTrue("${conductor.level}", conductor.level < 4.5)
    }

    /**
     * Players who can play the first skills, half manage the next one and fall
     * apart on the rest. Wherever they start, most riffs should end up nailed.
     */
    @Test
    fun theLevelSettlesWhereMostRiffsAreNailed() {
        listOf(2 to 1.0, 2 to 4.0, 5 to 1.0, 5 to 7.0, 8 to 1.0).forEach { (ability, start) ->
            var levels = 0.0
            var nailed = 0
            repeat(PLAYERS) { player ->
                var level = start
                repeat(SETS) { set ->
                    val seed = player * SETS + set
                    val conductor = JamConductor(RiffComposer(Random(seed)), Random(seed), startingLevel = level)
                    val luck = Random(seed + 5000)
                    wholeSet(conductor) { turn ->
                        val chance = when (turn.riff.skill.level - ability) {
                            in Int.MIN_VALUE..0 -> 0.95
                            1 -> 0.75
                            else -> 0.5
                        }
                        TurnScore(hits = turn.riff.notes.count { luck.nextDouble() < chance }, notes = turn.riff.notes.size)
                    }
                    level = conductor.level
                    if (set >= SETS - LAST_SETS) nailed += conductor.nailed.size
                }
                levels += level
            }
            val settled = levels / PLAYERS
            val nailedPerSet = nailed.toDouble() / (PLAYERS * LAST_SETS)
            assertTrue("ability $ability from $start settled at $settled", settled in ability - 0.5..ability + 1.7)
            assertTrue("ability $ability from $start nails $nailedPerSet of 5", nailedPerSet >= 3.2)
        }
    }

    private companion object {
        const val PLAYERS = 40
        const val SETS = 14
        const val LAST_SETS = 4
    }

    private fun placing(level: Double, seed: Int = 3) = JamConductor(RiffComposer(Random(seed)), Random(seed), startingLevel = level, isPlacing = true)

    @Test
    fun whileFindingTheLevelTwoCleanRiffsGoUpTwoLevels() = repeat(30) { seed ->
        val conductor = placing(10.0, seed)

        val turns = wholeSet(conductor) { perfect }

        assertEquals(14.0, conductor.level, 0.0)
        assertTrue("called notes say nothing about the level", turns.none { it.label == TurnLabel.NOTE_CALL })
    }

    @Test
    fun whileFindingTheLevelTwoMissedRiffsGoDownTwoLevels() = repeat(30) { seed ->
        val conductor = placing(10.0, seed)

        wholeSet(conductor) { poor }

        assertEquals(6.0, conductor.level, 0.0)
    }

    @Test
    fun aMixedStartStaysWhereItIsAndNeverLeavesTheLadder() {
        assertEquals(10.0, placing(10.0).also { wholeSet(it) { turn -> if (turn.card % 2 == 0) perfect else poor } }.level, 0.0)
        assertEquals(15.0, placing(14.0).also { wholeSet(it) { perfect } }.level, 0.0)
        assertEquals(1.0, placing(2.0).also { wholeSet(it) { poor } }.level, 0.0)
    }

    /** A microphone that hears nothing is not a player who misses. */
    @Test
    fun nothingHeardNeverLowersTheLevel() = listOf(false, true).forEach { isPlacing ->
        val conductor = JamConductor(RiffComposer(Random(3)), Random(3), startingLevel = 5.5, isPlacing = isPlacing)

        wholeSet(conductor) { TurnScore(hits = 0, notes = 10, isHeard = false) }

        assertEquals(5.5, conductor.level, 0.0)
    }
}
