package com.example.wavefret.practice.byheart

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.BuiltInExercises
import com.example.wavefret.practice.TabTextParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Learning a song by heart, a phrase at a time. */
class ByHeartDrillTest {

    private val happyBirthday = BuiltInExercises(TabTextParser(BassTunings.STANDARD)).all().first { it.title == "Happy Birthday" }
    private val habanera = BuiltInExercises(TabTextParser(BassTunings.STANDARD)).all().first { it.title == "Habanera" }

    private fun ByHeartDrill.playAll(isHelped: Boolean) {
        while (!isDone) if (round == ByHeartDrill.Round.HEAR) onHeard() else onPlayed(isHelped)
    }

    @Test
    fun aPhraseIsHeardThenPlayedWithoutTheTab() {
        val drill = ByHeartDrill(happyBirthday)
        assertEquals(0..5, drill.passage!!.notes)
        assertEquals(ByHeartDrill.Round.HEAR, drill.round)
        drill.onHeard()
        assertEquals(ByHeartDrill.Round.WITHOUT_TAB, drill.round)

        assertEquals(ByHeartDrill.Outcome.KNOWN, drill.onPlayed(wasHelped = false))
        assertEquals(6..11, drill.passage!!.notes)
        assertEquals(setOf(0), drill.known)
        assertEquals(1, drill.knownPhraseCount)
    }

    @Test
    fun aPhraseThatNeededHelpIsSeenOnceAndTriedAgain() {
        val drill = ByHeartDrill(happyBirthday).apply { onHeard() }
        assertEquals(ByHeartDrill.Outcome.LOOK_ONCE, drill.onPlayed(wasHelped = true))
        assertEquals(ByHeartDrill.Round.WITH_TAB, drill.round)
        assertEquals(ByHeartDrill.Outcome.TRY_AGAIN, drill.onPlayed(wasHelped = false))
        assertEquals(ByHeartDrill.Round.WITHOUT_TAB, drill.round)
        assertEquals("the tab was there a moment ago, but this run was from memory", ByHeartDrill.Outcome.KNOWN, drill.onPlayed(wasHelped = false))
    }

    @Test
    fun nobodyIsHeldAtAHardPhrase() {
        val drill = ByHeartDrill(happyBirthday).apply { onHeard(); onPlayed(true); onPlayed(true) }
        assertEquals(ByHeartDrill.Outcome.LATER, drill.onPlayed(wasHelped = true))
        assertEquals(6..11, drill.passage!!.notes)
        assertEquals(emptySet<Int>(), drill.known)
    }

    @Test
    fun neighboursAreJoinedAtTheEndWithoutBeingPlayedFirst() {
        val drill = ByHeartDrill(happyBirthday)
        repeat(4) { drill.onHeard(); drill.onPlayed(false) }
        assertEquals(0..11, drill.passage!!.notes)
        assertTrue(drill.passage!!.isPair)
        assertEquals(ByHeartDrill.Round.WITHOUT_TAB, drill.round)
        drill.onPlayed(false)
        assertEquals(12..24, drill.passage!!.notes)
        assertEquals("a pair is tried once", ByHeartDrill.Outcome.LATER, drill.onPlayed(true))
        assertTrue(drill.isDone)
        assertNull(drill.passage)
        assertTrue("every phrase is known, which is what counts", drill.knowsEveryPhrase)
    }

    @Test
    fun whatIsKnownIsNotAskedAgain() {
        val drill = ByHeartDrill(happyBirthday, known = setOf(0, 2, 4))
        assertEquals(6..11, drill.passage!!.notes)
        assertEquals(2, drill.knownPhraseCount)
        drill.onHeard(); drill.onPlayed(false)
        assertEquals(19..24, drill.passage!!.notes)
        drill.onHeard(); drill.onPlayed(false)
        assertEquals("the first pair was known", 12..24, drill.passage!!.notes)
    }

    @Test
    fun aSongKnownByHeartCanBeGoneThroughAgain() {
        val first = ByHeartDrill(happyBirthday).apply { playAll(isHelped = false) }
        val again = ByHeartDrill(happyBirthday, first.known)
        assertEquals(0..5, again.passage!!.notes)
        assertTrue(again.knowsEveryPhrase)
        again.playAll(isHelped = true)
        assertTrue("what was known stays known", again.knowsEveryPhrase)
    }

    @Test
    fun aRepeatedPhraseIsLearnedOnce() {
        val drill = ByHeartDrill(habanera)
        assertEquals(1, drill.phraseCount)
        drill.onHeard(); drill.onPlayed(false)
        assertEquals("joining it to itself is still worth doing, once", 0..7, drill.passage!!.notes)
        drill.onPlayed(false)
        assertTrue(drill.isDone)
    }

    @Test
    fun knownPassagesOfAnotherCutMeanNothing() =
        assertFalse(ByHeartDrill(habanera, known = setOf(17)).knowsEveryPhrase)
}
