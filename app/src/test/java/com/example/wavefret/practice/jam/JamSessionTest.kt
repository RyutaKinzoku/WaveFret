package com.example.wavefret.practice.jam

import com.example.wavefret.common.player.PlayerExperience
import com.example.wavefret.common.audio.OutputRoute
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Whole jams, from the band's sound to the player's level, with simulated bassists. */
class JamSessionTest {

    private val sampleRate = 44_100

    private fun session(profile: JamProfile = JamProfile()) =
        JamSession(profile, OutputRoute.SPEAKER, sampleRate, Random(4))

    @Test
    fun someoneWhoPlaysWellIsHeardAndMovesUpWhateverThePhonesDelay() {
        val session = session()
        val phone = SimulatedPhone(session, sampleRate, delaySeconds = 0.16, bandLoudness = 0.2) { note, _ -> note.midiNumber }

        val seconds = phone.playToTheEnd()

        val recap = session.recap()
        assertTrue("heard ${recap.hitPercent}% of the notes", recap.hitPercent >= 93)
        assertTrue("reached ${recap.levelAfter}", recap.levelAfter >= 2.0)
        assertTrue("nailed ${recap.nailed.size}", recap.nailed.size >= 4)
        assertEquals(0.16, session.profile().delaySeconds.getValue("speaker"), 0.03)
        assertEquals(TurnLabel.ENCORE, phone.turns.last().label)
        assertTrue("lasted $seconds s", seconds in 90.0..300.0)
    }

    @Test
    fun playingAnythingAtAllIsNotEnoughToMoveUp() {
        val session = session()

        SimulatedPhone(session, sampleRate, delaySeconds = 0.05, bandLoudness = 0.2) { note, _ -> note.midiNumber + 1 }.playToTheEnd()

        val recap = session.recap()
        assertTrue("credited ${recap.hitPercent}%", recap.hitPercent <= 8)
        assertEquals(1.0, recap.levelAfter, 0.0)
    }

    @Test
    fun theBandDoesNotPlayForSomeoneWhoLeft() {
        val session = session()
        val phone = SimulatedPhone(session, sampleRate, delaySeconds = 0.1, bandLoudness = 0.2) { _, _ -> null }

        val seconds = phone.playToTheEnd()

        assertTrue("went on for $seconds s", seconds < 75)
        assertTrue(session.recap().isAbandoned)
        assertEquals(0, session.profile().setsPlayed)
    }

    @Test
    fun theScreenKnowsWhatIsHappeningAtEveryMoment() {
        val session = session()
        val first = session.nextAudio()!!
        val beat = first.turn!!.pulse.beatSeconds

        val frame = session.frameAt(beat * 1.5)!!

        assertFalse(frame.turn.isPlayersTurn)
        assertEquals(3.0, frame.step, 0.35)
        assertEquals(first.turn!!.riff.notes.size, frame.notes.size)
        assertTrue(frame.notes.all { it == null })
        assertNull(session.frameAt(-1.0))
    }

    @Test
    fun theCountLeadsUpToTheFirstNoteOfYourTurn() {
        val session = session()
        val listenSeconds = session.nextAudio()!!.turn!!.seconds
        val count = session.nextAudio()!!.turn!!
        session.nextAudio()

        assertEquals(-8.0, session.frameAt(listenSeconds + 0.001)!!.step, 0.05)
        assertEquals(-2.0, session.frameAt(listenSeconds + count.seconds - count.pulse.beatSeconds)!!.step, 0.05)
        val yours = session.frameAt(listenSeconds + count.seconds + 0.001)!!
        assertTrue(yours.turn.isPlayersTurn)
        assertEquals(0.0, yours.step, 0.05)
    }

    @Test
    fun aFinishedSetIsRemembered() {
        val session = session(JamProfile(level = 2.0, bestRun = 500, setsPlayed = 3))

        SimulatedPhone(session, sampleRate, delaySeconds = 0.0, bandLoudness = 0.1) { note, _ -> note.midiNumber }.playToTheEnd()

        val profile = session.profile()
        assertEquals(4, profile.setsPlayed)
        assertEquals(500, profile.bestRun)
        assertTrue(profile.level > 2.0)
        assertNotNull(session.recap().nailed.firstOrNull())
    }

    @Test
    fun aHardSetLowersTheDifficultyButNotTheBestLevel() {
        val session = session(JamProfile(level = 4.4, bestLevel = 4.6, setsPlayed = 3))

        SimulatedPhone(session, sampleRate, delaySeconds = 0.0, bandLoudness = 0.1) { note, _ -> note.midiNumber.takeIf { note.step < 4 } ?: (note.midiNumber + 1) }.playToTheEnd()

        val profile = session.profile()
        assertTrue("difficulty went to ${profile.level}", profile.level < 4.4)
        assertEquals(4.6, profile.bestLevel, 0.0)
        assertEquals(4.6, session.recap().levelAfter, 0.0)
        assertTrue(session.recap().minerals.isEasedOff)
    }

    /** The last mineral must be won by playing well, not lost to a microphone that cannot keep up. */
    @Test
    fun aBassistWhoPlaysTheLastLevelWellIsHeardAtFullSpeed() {
        val session = session(JamProfile(level = 15.2, setsPlayed = 40, delaySeconds = mapOf("speaker" to 0.12)))

        SimulatedPhone(session, sampleRate, delaySeconds = 0.12, bandLoudness = 0.2) { note, _ -> note.midiNumber }.playToTheEnd()

        val recap = session.recap()
        assertTrue("heard ${recap.hitPercent}% of the notes", recap.hitPercent >= 90)
        assertTrue("nailed ${recap.nailed.size}", recap.nailed.size >= 4)
    }

    /** Turns nobody could hear used to be scored as missed, which lowered the level. */
    @Test
    fun aSetWhoseSoundBreaksStopsThereAndCostsNothing() = runBlocking {
        val session = session(JamProfile(level = 4.4, setsPlayed = 3))
        var pieces = 0

        val isHeardToTheEnd = session.playInto { ++pieces < 5 }

        assertFalse(isHeardToTheEnd)
        assertEquals("nothing is composed after the sound broke", 5, pieces)
        assertEquals(4.4, session.profile().level, 0.0)
        assertEquals("a broken set is not a finished one", 3, session.profile().setsPlayed)
    }

    /** The phone's delay is unknown on the first set, and it must not look like bad timing. */
    @Test
    fun anExperiencedPlayerClimbsOnTheFirstSetWhateverThePhonesDelay() = listOf(0.03, 0.16).forEach { delaySeconds ->
        val session = session(JamProfile.startingFor(PlayerExperience.PLAYED_FOR_YEARS))

        SimulatedPhone(session, sampleRate, delaySeconds, bandLoudness = 0.2) { note, _ -> note.midiNumber }.playToTheEnd()

        val profile = session.profile()
        assertTrue("with $delaySeconds s reached ${profile.level}", profile.level >= 12.0)
        assertFalse(profile.isPlacing)
        assertEquals(emptyList<Mineral>(), profile.minerals.collected)
        assertNull(session.recap().newMineral)
        assertTrue(session.recap().foundTheLevel)
    }

    @Test
    fun aBandNobodyAnswersLowersNothing() {
        val session = session(JamProfile(level = 4.4, setsPlayed = 3))

        SimulatedPhone(session, sampleRate, delaySeconds = 0.1, bandLoudness = 0.2) { _, _ -> null }.playToTheEnd()

        assertEquals(4.4, session.profile().level, 0.0)
        assertFalse(session.recap().isHeard)
    }

    @Test
    fun wrongNotesAreHeardAndDoLowerIt() {
        val session = session(JamProfile(level = 4.4, setsPlayed = 3))

        SimulatedPhone(session, sampleRate, delaySeconds = 0.05, bandLoudness = 0.2) { note, _ -> note.midiNumber.takeIf { note.step < 4 } ?: (note.midiNumber + 1) }.playToTheEnd()

        assertTrue(session.recap().isHeard)
        assertTrue("${session.profile().level}", session.profile().level < 4.4)
    }
}
