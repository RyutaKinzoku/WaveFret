package com.example.wavefret.practice.jam

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MineralProgressTest {

    @Test
    fun everyLevelHasItsMineralFromSaltToDiamond() {
        assertEquals(JamSkill.entries.map { it.level }, Mineral.entries.map { it.level })
        assertEquals(Mineral.SALT, Mineral.entries.first())
        assertEquals(Mineral.DIAMOND, Mineral.entries.last())
    }

    @Test
    fun aMineralIsYoursOnceItsLevelIsFinished() {
        val progress = MineralProgress(bestLevel = 4.4, level = 4.4)

        assertEquals(listOf(Mineral.SALT, Mineral.COAL, Mineral.IRON), progress.collected)
        assertEquals(Mineral.COPPER, progress.current)
        assertEquals(40, progress.percent)
        assertFalse(progress.isEasedOff)
    }

    @Test
    fun aNewPlayerIsAlreadyOnTheFirstOne() {
        val progress = MineralProgress(bestLevel = 1.0, level = 1.0)

        assertEquals(emptyList<Mineral>(), progress.collected)
        assertEquals(Mineral.SALT, progress.current)
    }

    @Test
    fun nothingIsTakenAwayWhenTheJamEasesOff() {
        val progress = MineralProgress(bestLevel = 4.4, level = 3.1)

        assertEquals(3, progress.collected.size)
        assertEquals(40, progress.percent)
        assertTrue(progress.isEasedOff)
    }

    @Test
    fun anAlmostFinishedMineralIsNotCalledFinished() = assertEquals(99, MineralProgress(4.999, 4.999).percent)

    @Test
    fun finishingTheLastLevelCollectsThemAll() {
        val progress = MineralProgress(bestLevel = 16.0, level = 16.0)

        assertEquals(Mineral.entries, progress.collected)
        assertNull(progress.current)
        assertTrue(progress.isMastered)
    }
}
