package com.example.wavefret.practice.jam

import com.example.wavefret.common.audio.DrumSound
import com.example.wavefret.common.audio.KeysSound
import com.example.wavefret.practice.TabNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BandArrangerTest {

    private val riff = riffOf(RiffNote(0, 2, TabNote(0, 0)), RiffNote(4, 1, TabNote(0, 3)), RiffNote(8, 2, TabNote(0, 0)))

    private fun parts(groove: Groove = Groove.ROCK, layers: Int = 1, phase: TurnPhase = TurnPhase.PLAY, opensWithCrash: Boolean = false) =
        BandArranger.arrange(riff, groove, BandCue(layers, phase, opensWithCrash))

    @Test
    fun everyGrooveKeepsTheBeatWithAKickAndABackbeat() = Groove.entries.forEach { groove ->
        val drums = parts(groove).filterIsInstance<BandPart.Drum>()
        assertTrue("$groove", drums.any { it.sound == DrumSound.KICK })
        assertTrue("$groove", drums.any { it.sound in listOf(DrumSound.SNARE, DrumSound.RIM, DrumSound.CLAP) })
    }

    @Test
    fun eachLayerAddsToTheBandAndTakesNothingAway() = Groove.entries.forEach { groove ->
        (0 until BandCue.FULL_BAND).forEach { layers ->
            val fewer = parts(groove, layers)
            val more = parts(groove, layers + 1)
            assertTrue("$groove $layers", more.size > fewer.size && more.containsAll(fewer))
        }
    }

    @Test
    fun theFullBandHasEveryKeyboard() {
        val keys = parts(layers = BandCue.FULL_BAND).filterIsInstance<BandPart.Keys>().map { it.sound }.toSet()

        assertEquals(KeysSound.entries.toSet(), keys)
    }

    @Test
    fun theKeysLeaveTheBassItsOwnRegister() = Groove.entries.forEach { groove ->
        val lowest = parts(groove, BandCue.FULL_BAND).filterIsInstance<BandPart.Keys>().minOf { it.midiNumber }
        assertTrue("$groove plays down to $lowest", lowest >= 60)
    }

    @Test
    fun theKeysFollowTheChords() {
        val moving = riff.copy(chords = listOf(Chord(40, ChordQuality.MINOR_SEVENTH), Chord(45, ChordQuality.MINOR_SEVENTH)))
        val pads = BandArranger.arrange(moving, Groove.ROCK, BandCue(BandCue.FULL_BAND)).filterIsInstance<BandPart.Keys>().filter { it.sound == KeysSound.PAD }

        val (first, second) = pads.partition { it.slot < Riff.STEPS }
        assertTrue(first.all { (it.midiNumber - 40) % 12 in listOf(0, 3, 7, 10) })
        assertTrue(second.all { (it.midiNumber - 45) % 12 in listOf(0, 3, 7, 10) })
    }

    @Test
    fun theBassPlaysTheRiffWhenItIsTheBandsTurnAndLeavesItToThePlayerOtherwise() {
        assertEquals(riff.notes, parts(phase = TurnPhase.LISTEN).filterIsInstance<BandPart.Bass>().map { it.note })
        assertTrue(parts(phase = TurnPhase.PLAY).none { it is BandPart.Bass })
    }

    @Test
    fun aCrashCelebratesTheRiffBefore() {
        assertTrue(parts(opensWithCrash = true).any { it.slot == 0 && it is BandPart.Drum && it.sound == DrumSound.CRASH })
        assertFalse(parts().any { it is BandPart.Drum && it.sound == DrumSound.CRASH })
    }

    @Test
    fun theDrummerAloneCountsFourBeforeYouPlay() = Groove.entries.forEach { groove ->
        val count = parts(groove, BandCue.FULL_BAND, TurnPhase.GET_READY)

        assertEquals("$groove", listOf(0, 4, 8, 12), count.map { it.slot })
        assertTrue(count.all { it is BandPart.Drum && it.sound == DrumSound.RIM })
    }

    @Test
    fun aSetEndsOnOneLastChordTogether() {
        val ending = BandArranger.ending(riff)

        assertTrue(ending.all { it.slot == 0 })
        assertTrue(ending.any { it is BandPart.Keys } && ending.any { it is BandPart.Bass } && ending.any { it is BandPart.Drum && it.sound == DrumSound.CRASH })
    }
}
