package com.example.wavefret.practice.jam

import com.example.wavefret.common.audio.BiquadFilter
import com.example.wavefret.common.audio.DrumSound
import com.example.wavefret.practice.TabNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class BandRendererTest {

    private val sampleRate = 22_050
    private val riff = riffOf(RiffNote(0, 2, TabNote(0, 0)), RiffNote(8, 2, TabNote(0, 0)))
    private val pulse = Pulse(tempoBpm = 120, swing = 0.5)

    private fun rendered(isOnSpeaker: Boolean, cue: BandCue = BandCue(BandCue.FULL_BAND, opensWithCrash = true)) =
        BandRenderer(sampleRate, isOnSpeaker).render(BandArranger.arrange(riff, Groove.ROCK, cue), pulse)

    private fun energy(samples: FloatArray) = samples.sumOf { it.toDouble() * it }

    @Test
    fun aRiffsWorthOfMusicIsExactlyThatLongSoTheBeatNeverDrifts() {
        assertEquals(4 * sampleRate, rendered(isOnSpeaker = false).size)
    }

    @Test
    fun theCountIsOneBarLong() {
        val count = BandRenderer(sampleRate, isOnSpeaker = false)
            .render(BandArranger.arrange(riff, Groove.ROCK, BandCue(1, TurnPhase.GET_READY)), pulse, Riff.STEPS_PER_ROW)

        assertEquals(2 * sampleRate, count.size)
    }

    @Test
    fun theFullBandIsLoudButNeverClips() {
        val peak = rendered(isOnSpeaker = false).maxOf { abs(it) }

        assertTrue("peak $peak", peak in 0.5f..1.0f)
    }

    @Test
    fun whatIsStillRingingCarriesOverIntoTheNextRiff() {
        val renderer = BandRenderer(sampleRate, isOnSpeaker = false)
        renderer.render(listOf(BandPart.Drum(slot = 31, sound = DrumSound.CRASH, level = 1f)), pulse)

        val next = renderer.render(emptyList(), pulse)

        assertTrue(energy(next.copyOfRange(0, 2_000)) > 0.1)
    }

    @Test
    fun onThePhonesSpeakerNothingIsPlayedWhereTheMicrophoneListensForTheBass() {
        fun bassShare(samples: FloatArray) = energy(BiquadFilter.lowPass(250.0, sampleRate).process(samples)) / energy(samples)

        assertTrue(bassShare(rendered(isOnSpeaker = false)) > 0.2)
        assertTrue("share ${bassShare(rendered(isOnSpeaker = true))}", bassShare(rendered(isOnSpeaker = true)) < 0.01)
    }

    @Test
    fun aNoteStartsOnItsBeat() {
        val hit = BandRenderer(sampleRate, isOnSpeaker = false)
            .render(listOf(BandPart.Drum(slot = 4, sound = DrumSound.RIM, level = 1f)), pulse)

        assertTrue(hit.indexOfFirst { abs(it) > 0.001f } - sampleRate / 2 in 0..40)
    }


    @Test
    fun onThePhonesSpeakerTheRiffToCopyIsHeardOverTheKeys() {
        /** What a phone's speaker can actually play. */
        fun audible(parts: List<BandPart>) =
            energy(BiquadFilter.highPass(300.0, sampleRate).process(BandRenderer(sampleRate, isOnSpeaker = true).render(parts, pulse)))
        val parts = BandArranger.arrange(riff, Groove.ROCK, BandCue(layers = 1, phase = TurnPhase.LISTEN))

        val bass = audible(parts.filterIsInstance<BandPart.Bass>())
        val keys = audible(parts.filterIsInstance<BandPart.Keys>())

        assertTrue("bass $bass, keys $keys", bass > keys)
    }
}
