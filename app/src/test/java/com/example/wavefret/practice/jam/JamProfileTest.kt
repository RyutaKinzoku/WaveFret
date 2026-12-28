package com.example.wavefret.practice.jam

import com.example.wavefret.common.player.PlayerExperience
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where the player is on the ladder, and which minerals they really played for. */
class JamProfileTest {

    @Test
    fun someoneNewStartsAtTheBottomAsAlways() {
        val profile = JamProfile.startingFor(PlayerExperience.NEW)

        assertEquals(JamProfile(), profile)
        assertFalse(profile.isPlacing)
    }

    @Test
    fun experienceStartsHigherButEarnsNothingByItself() = listOf(PlayerExperience.KNOWS_SONGS to 5.0, PlayerExperience.PLAYED_FOR_YEARS to 10.0).forEach { (experience, level) ->
        val profile = JamProfile.startingFor(experience)

        assertEquals(level, profile.level, 0.0)
        assertTrue(profile.isPlacing)
        assertEquals(emptyList<Mineral>(), profile.minerals.collected)
        assertEquals("the one being played now", level.toInt(), profile.minerals.current!!.level)
    }

    @Test
    fun aSetThatFindsTheLevelEarnsNothingAndIsTheLastOfItsKind() {
        val found = JamProfile.startingFor(PlayerExperience.PLAYED_FOR_YEARS).after(newLevel = 14.0, isFinished = true)

        assertEquals(14.0, found.level, 0.0)
        assertEquals(emptyList<Mineral>(), found.minerals.collected)
        assertEquals(Mineral.RUBY, found.minerals.current)
        assertFalse(found.isPlacing)
        assertFalse("too high at first is not easing off", JamProfile.startingFor(PlayerExperience.PLAYED_FOR_YEARS).after(6.0, isFinished = true).minerals.isEasedOff)
    }

    @Test
    fun aSetLeftHalfwayGoesOnLookingForTheLevel() =
        assertTrue(JamProfile.startingFor(PlayerExperience.KNOWS_SONGS).after(newLevel = 7.0, isFinished = false).isPlacing)

    @Test
    fun aMineralIsEarnedByPlayingItsLevelToTheEnd() {
        val placed = JamProfile(level = 10.8, earned = emptySet())

        val after = placed.after(newLevel = 11.1, isFinished = true)

        assertEquals(listOf(Mineral.AQUAMARINE), after.minerals.collected)
        assertEquals(Mineral.OPAL, after.minerals.current)
    }

    @Test
    fun aHardSetTakesNothingAway() {
        val after = JamProfile(level = 4.4).after(newLevel = 3.8, isFinished = true)

        assertEquals(3, after.minerals.collected.size)
        assertEquals(4.4, after.bestLevel, 0.0)
        assertTrue(after.minerals.isEasedOff)
    }

    @Test
    fun anyMineralCanBeTriedAndTheWayBackIsKept() {
        val before = JamProfile(level = 4.4, bestRun = 30, setsPlayed = 9, delaySeconds = mapOf("speaker" to 0.1))

        val expert = before.startingAt(Mineral.RUBY)
        assertEquals(14.0, expert.level, 0.0)
        assertEquals(before.minerals.collected, expert.minerals.collected)
        assertEquals("not lost", 40, expert.minerals.percentOf(Mineral.COPPER))
        assertEquals("never played", 0, expert.minerals.percentOf(Mineral.GOLD))

        val back = expert.after(newLevel = 14.3, isFinished = true).startingAt(Mineral.COPPER)
        assertEquals(4.4, back.level, 1e-9)
        assertEquals(before.minerals.collected, back.minerals.collected)
        assertEquals(30, back.minerals.percentOf(Mineral.RUBY))
        assertEquals(before.copy(level = back.level, bestLevel = back.bestLevel, leftAt = back.leftAt), back)
    }

    @Test
    fun aMineralAlreadyYoursIsReplayedFromItsStart() {
        val again = JamProfile(level = 4.4).startingAt(Mineral.SALT)

        assertEquals(1.0, again.level, 0.0)
        assertTrue(Mineral.SALT in again.minerals.collected)
        assertEquals(100, again.minerals.percentOf(Mineral.SALT))
    }

    @Test
    fun tooEasyMovesUpAWholeLevelWithoutGivingItsMineral() {
        val up = requireNotNull(JamProfile(level = 4.4).adjusted(isTooEasy = true))

        assertEquals(5.0, up.level, 0.0)
        assertFalse(Mineral.COPPER in up.minerals.collected)
        assertEquals(40, up.minerals.percentOf(Mineral.COPPER))
        assertNull("nothing is harder than the last level", JamProfile(level = 15.0).adjusted(isTooEasy = true))
    }

    @Test
    fun tooHardMovesDownAWholeLevelAndKeepsTheBest() {
        val down = requireNotNull(JamProfile(level = 4.4).adjusted(isTooEasy = false))

        assertEquals(3.4, down.level, 1e-9)
        assertEquals(4.4, down.bestLevel, 0.0)
        assertNull("nothing is easier than the first level", JamProfile(level = 1.6).adjusted(isTooEasy = false))
    }

    /** They began at 10 or 14: slipping just under it and coming back is not playing the level before. */
    @Test
    fun recoveringFromAHardSetEarnsNoMineralThatWasNotPlayed() {
        val placed = JamProfile.startingFor(PlayerExperience.PLAYED_FOR_YEARS).after(10.0, isFinished = true)
        assertEquals(emptyList<Mineral>(), placed.after(9.8, isFinished = true).after(10.3, isFinished = true).minerals.collected)

        val moved = JamProfile(level = 4.4).startingAt(Mineral.RUBY)
        assertEquals(moved.minerals.collected, moved.after(13.8, isFinished = true).after(14.1, isFinished = true).minerals.collected)
    }

    @Test
    fun tooHardCanStillEarnTheEasierMineral() {
        val placed = JamProfile.startingFor(PlayerExperience.PLAYED_FOR_YEARS).after(10.3, isFinished = true)

        val down = requireNotNull(placed.adjusted(isTooEasy = false))
        assertEquals(9.0, down.level, 0.0)
        assertEquals(Mineral.GARNET, down.minerals.current)

        assertEquals(listOf(Mineral.GARNET), down.after(10.1, isFinished = true).minerals.collected)
    }

    @Test
    fun climbingBackToAMineralGoesOnWhereItWasLeft() {
        val easier = JamProfile(level = 4.4).startingAt(Mineral.entries[2])

        val back = easier.after(newLevel = 4.1, isFinished = true)

        assertEquals(4.4, back.level, 1e-9)
        assertEquals(40, back.minerals.percent)
    }

    /** An expert can finish the last level with most minerals still to play. */
    @Test
    fun theTopOfTheLadderIsNotTheWholeCollection() {
        val top = JamProfile(level = 15.5, earned = emptySet()).after(newLevel = 16.0, isFinished = true)

        assertEquals(listOf(Mineral.DIAMOND), top.minerals.collected)
        assertNull(top.minerals.current)
        assertFalse(top.minerals.isMastered)
    }
}
