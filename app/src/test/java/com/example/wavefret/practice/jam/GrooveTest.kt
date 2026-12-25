package com.example.wavefret.practice.jam

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GrooveTest {

    @Test
    fun aStraightGrooveSplitsTheBeatEvenly() {
        val pulse = Pulse(tempoBpm = 60, swing = 0.5)

        assertEquals(listOf(0.0, 0.5, 1.0, 1.5), (0..3).map(pulse::secondsAtStep))
        assertEquals(8.0, pulse.secondsAtStep(Riff.STEPS), 1e-9)
    }

    @Test
    fun aSwungGrooveDelaysTheOffBeatsButNotTheBeats() {
        val pulse = Pulse(tempoBpm = 60, swing = 0.65)

        assertEquals(listOf(0.0, 0.65, 1.0, 1.65), (0..3).map(pulse::secondsAtStep))
        assertEquals(0.325, pulse.secondsAtSlot(1), 1e-9)
        assertEquals(0.825, pulse.secondsAtSlot(3), 1e-9)
    }

    @Test
    fun tempoGrowsWithTheLevelInsideTheGroovesOwnRange() = Groove.entries.forEach { groove ->
        val tempos = JamSkill.entries.map { groove.tempoAt(it.level) }
        assertEquals("$groove", tempos.sorted(), tempos)
        assertTrue("$groove starts at ${tempos.first()}", tempos.first() in 58..68)
        assertTrue("$groove is already at ${tempos[2]} on level 3", tempos[2] <= 72)
        assertTrue(tempos.last() in 80..124)
    }

    @Test
    fun aMomentIsPlacedOnTheGridEvenInASwungGroove() {
        val pulse = Pulse(tempoBpm = 60, swing = 0.65)

        assertEquals(listOf(0.0, 1.0, 1.5, 2.0), listOf(0.0, 0.65, 0.825, 1.0).map(pulse::stepAt).map { Math.round(it * 1_000) / 1_000.0 })
    }
}
