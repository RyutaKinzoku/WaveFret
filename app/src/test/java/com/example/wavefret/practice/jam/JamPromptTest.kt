package com.example.wavefret.practice.jam

import com.example.wavefret.practice.TabNote
import org.junit.Assert.assertEquals
import org.junit.Test

class JamPromptTest {

    private val riff = riffOf(RiffNote(0, 2, TabNote(0, 0)))

    private fun promptAt(step: Double, phase: TurnPhase) = JamPrompt.of(
        JamFrame(Turn(TurnLabel.NEW_RIFF, riff, Groove.ROCK, Pulse(90, 0.5), BandCue(1, phase), card = 1), step, listOf(null), run = 0)
    )

    @Test
    fun listeningIsOnlyListeningToTheVeryEnd() {
        assertEquals(listOf(JamPrompt.Listen, JamPrompt.Listen), listOf(0.0, 15.9).map { promptAt(it, TurnPhase.LISTEN) })
    }

    @Test
    fun aWholeBarIsCountedDownBeforeYouPlay() {
        assertEquals(
            listOf(4, 4, 3, 2, 1, 1).map(JamPrompt::CountIn), listOf(-8.0, -6.1, -6.0, -4.0, -2.0, -0.01).map { promptAt(it, TurnPhase.GET_READY) }
        )
    }

    @Test
    fun yourTurnIsYourTurnFromStartToEnd() {
        assertEquals(listOf(JamPrompt.Play, JamPrompt.Play), listOf(0.0, 15.9).map { promptAt(it, TurnPhase.PLAY) })
    }

    @Test
    fun theRecapFindsSomethingTrueAndKindToSay() {
        fun recap(hitPercent: Int, isAbandoned: Boolean = false) =
            JamRecap(hitPercent, 5, false, 3, 10, emptyList(), 1.0, 1.0, isAbandoned)

        assertEquals(listOf(SetMood.TIGHT, SetMood.GROOVING, SetMood.WARMING_UP), listOf(95, 75, 30).map { recap(it).mood })
        assertEquals(SetMood.LOST_YOU, recap(95, isAbandoned = true).mood)
    }

    @Test
    fun aSkillIsAnnouncedWhenTheSetUnlockedIt() {
        fun recap(before: Double, after: Double) = JamRecap(90, 5, false, 3, 10, emptyList(), before, after, false)

        assertEquals(JamSkill.THIRD_FRET, recap(2.6, 3.1).newSkill)
        assertEquals(null, recap(3.1, 3.9).newSkill)
        assertEquals(null, recap(3.1, 2.9).newSkill)
        assertEquals("past the last skill there is nothing new to learn", null, recap(15.9, 16.0).newSkill)
    }

    @Test
    fun aMineralIsAnnouncedWhenTheSetFinishedItsLevel() {
        fun recap(before: Double, after: Double) = JamRecap(90, 5, false, 3, 10, emptyList(), before, after, false)

        assertEquals(Mineral.COAL, recap(2.6, 3.1).newMineral)
        assertEquals(null, recap(3.1, 3.9).newMineral)
        assertEquals(Mineral.DIAMOND, recap(15.9, 16.0).newMineral)
    }
}
