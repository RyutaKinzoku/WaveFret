package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.progression.PracticeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrickyDrillTest {

    private fun drill(noteCount: Int = 5, tempoBpm: Int = 100) =
        TrickyDrill(Exercise("Song", BassTunings.STANDARD, tempoBpm, List(noteCount) { TabNote(0, it) }))

    /** Plays passes with the given misses, the untimed first one included. */
    private fun TrickyDrill.play(vararg misses: Int): TrickyDrill = misses.fold(afterPass(0)) { drill, missCount -> drill.afterPass(missCount) }

    @Test
    fun theFirstPassWaitsForEachNoteAndDoesNotCount() {
        assertEquals(PracticeMode.WAIT, drill().practiceMode)
        val next = drill().afterPass(0)

        assertEquals(PracticeMode.TEMPO, next.practiceMode)
        assertEquals(0, next.cleanPasses)
    }

    @Test
    fun eachCleanPassIsFasterUntilTheSpeedOfTheRun() {
        assertEquals(60, drill().play().lesson.tempoBpm)
        assertEquals(80, drill().play(0).lesson.tempoBpm)
        assertEquals(100, drill().play(0, 0).lesson.tempoBpm)
    }

    /** Two clean passes can still be luck. */
    @Test
    fun itTakesThreeCleanPassesAtTheSpeedOfTheRun() {
        assertEquals(listOf(100, 100, 100), listOf(drill().play(0, 0), drill().play(0, 0, 0), drill().play(0, 0, 0, 0)).map { it.lesson.tempoBpm })
        assertNull(drill().play(0, 0, 0, 0).ending)
        assertEquals(TrickyEnding.GOT_IT, drill().play(0, 0, 0, 0, 0).ending)
    }

    @Test
    fun aRoughPassRepeatsItsSpeedAndTakesNothingAway() {
        val drill = drill().play(0, 2)

        assertEquals(1, drill.cleanPasses)
        assertEquals(80, drill.lesson.tempoBpm)
        assertNull(drill.ending)
    }

    @Test
    fun aMistakeNeverMakesTheNextPassFaster() {
        for (noteCount in 4..8) {
            assertEquals(60, drill(noteCount).play(1).lesson.tempoBpm)
            assertEquals(80, drill(noteCount).play(0, 1).lesson.tempoBpm)
        }
    }

    @Test
    fun itEndsAfterNineTimedPassesHoweverTheyWent() {
        assertNull(drill().play(*IntArray(8) { 3 }).ending)
        assertEquals(TrickyEnding.ENOUGH_FOR_NOW, drill().play(*IntArray(9) { 3 }).ending)
        assertEquals("the ninth can still do it", TrickyEnding.GOT_IT, drill().play(3, 3, 0, 3, 0, 0, 3, 0, 0).ending)
    }

    @Test
    fun itRemembersTheFastestCleanPass() {
        assertNull(drill().play(3, 3).fastestCleanBpm)
        assertEquals(80, drill().play(0, 0, 3).fastestCleanBpm)
    }

    @Test
    fun aSlowRunIsNeverSlowedToACrawl() {
        assertEquals(40, drill(tempoBpm = 50).play().lesson.tempoBpm)
        assertEquals(40, drill(tempoBpm = 50).play(0).lesson.tempoBpm)
        assertEquals("nor sped up", 35, drill(tempoBpm = 35).play().lesson.tempoBpm)
    }

    @Test
    fun anUnevenPassKeepsItsSpeed() {
        val after = drill().play(0).afterPass(missCount = 0, isSteady = false)

        assertEquals(1, after.cleanPasses)
        assertEquals(80, after.lesson.tempoBpm)
    }
}
