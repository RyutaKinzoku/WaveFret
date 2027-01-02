package com.example.wavefret.practice.showpiece

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.TabNote
import com.example.wavefret.practice.progression.PracticeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetlistTest {

    /** Plays the piece's next step with a score. */
    private fun Showpiece.play(percent: Int, today: Long = MONDAY): Showpiece = attempt().finish(percent, today).piece

    /** Plays the step with a score until something other than another good run comes of it. */
    private fun Showpiece.playStep(percent: Int = 100): Showpiece =
        generateSequence(this) { it.play(percent) }.drop(1).first { it.stepsDone != stepsDone }

    @Test
    fun aPieceIsLearnedInFourSteps() {
        val steps = generateSequence(Showpiece("Riff")) { if (it.isReady) null else it.playStep() }.take(5).map { it.nextStep }.toList()

        assertEquals(listOf(ShowStep.NOTES, ShowStep.SLOWLY, ShowStep.FULL_SPEED, ShowStep.FROM_MEMORY, null), steps)
    }

    @Test
    fun onlyPlayingFromMemoryMakesItReady() {
        val beforeLast = Showpiece("Riff").playStep().playStep().playStep()

        assertFalse(beforeLast.isReady)
        assertTrue(beforeLast.playStep(90).isReady)
        assertTrue(ShowStep.FROM_MEMORY.hidesTab)
        assertEquals(PracticeMode.TEMPO, ShowStep.FROM_MEMORY.practiceMode)
    }

    @Test
    fun gettingThroughTheNotesIsEnoughForTheFirstStep() {
        assertEquals(ShowStep.SLOWLY, Showpiece("Riff").play(30).nextStep)
    }

    @Test
    fun aRoughRunKeepsTheStepAndNothingIsLost() {
        val slowly = Showpiece("Riff").play(100)

        val after = slowly.play(40)

        assertEquals(ShowStep.SLOWLY, after.nextStep)
        assertEquals(1, after.stepsDone)
    }

    @Test
    fun aReadyPieceStaysReadyAfterABadDay() {
        val ready = Showpiece("Riff", stepsDone = 4)

        assertTrue(ready.play(20).isReady)
        assertEquals(ShowStep.FROM_MEMORY, ready.attempt().step)
    }

    /** One clean run can be luck, so each timed step takes three. */
    @Test
    fun aTimedStepTakesThreeGoodRuns() {
        for (stepsDone in 1..3) {
            val twice = Showpiece("Riff", stepsDone = stepsDone).play(100).play(100)

            assertEquals(stepsDone, twice.stepsDone)
            assertEquals(2, twice.goodRuns)
            assertEquals(stepsDone + 1, twice.play(100).stepsDone)
            assertEquals("the next step starts afresh", 0, twice.play(100).goodRuns)
        }
    }

    @Test
    fun aBadRunTakesNoGoodRunAway() {
        val twice = Showpiece("Riff", stepsDone = 1).play(100).play(100)

        assertEquals(2, twice.play(70).goodRuns)
        assertEquals(2, twice.play(20).goodRuns)
        assertEquals(2, twice.play(70).play(100).stepsDone)
    }

    /** It used to jump from 70 to 100 after one good run. */
    @Test
    fun theSpeedNeverJumps() {
        val tempos = generateSequence(Showpiece("Riff", stepsDone = 1)) { it.play(100) }.takeWhile { !it.isReady }.map { it.attempt().tempoBpm(100) }.toList()

        assertEquals(listOf(60, 70, 70, 80, 90, 100, 70, 85, 100), tempos)
    }

    @Test
    fun aRunThatFellApartIsFollowedByASlowerOne() {
        val after = Showpiece("Riff", stepsDone = 2, goodRuns = 1).attempt().finish(44, MONDAY)

        assertEquals(ShowpieceOutcome.STUCK, after.outcome)
        assertEquals(72, after.piece.attempt().tempoBpm(100))
    }

    @Test
    fun threeRoughRunsBringASlowerTempo() {
        val rough = generateSequence(Showpiece("Riff", stepsDone = 2, goodRuns = 2)) { it.play(70) }.take(4).toList()

        assertEquals(listOf(false, false, false, true), rough.map { it.isStuck })
        assertTrue(rough.last().attempt().tempoBpm(100) < 100)
    }

    @Test
    fun playingItWellSlowerGoesBackToTheStepsOwnSpeed() {
        val stuck = Showpiece("Riff", stepsDone = 2, goodRuns = 2).play(50)

        val after = stuck.attempt().finish(100, MONDAY)

        assertEquals(ShowpieceOutcome.UNSTUCK, after.outcome)
        assertEquals("the slower run proves nothing yet", 2, after.piece.goodRuns)
        assertEquals(100, after.piece.attempt().tempoBpm(100))
    }

    @Test
    fun theOutcomeSaysWhatChanged() {
        val piece = Showpiece("Riff", stepsDone = 1)

        assertEquals(ShowpieceOutcome.GOOD_RUN, piece.attempt().finish(90, MONDAY).outcome)
        assertEquals(ShowpieceOutcome.STEP_DONE, piece.copy(goodRuns = 2).attempt().finish(90, MONDAY).outcome)
        assertEquals(ShowpieceOutcome.NOT_YET, piece.attempt().finish(70, MONDAY).outcome)
        assertEquals(ShowpieceOutcome.STUCK, piece.play(70).play(70).attempt().finish(70, MONDAY).outcome)
        assertEquals(ShowpieceOutcome.READY, Showpiece("Riff", stepsDone = 3, goodRuns = 2).attempt().finish(90, MONDAY).outcome)
        assertEquals(ShowpieceOutcome.STILL_READY, Showpiece("Riff", stepsDone = 4).attempt().finish(90, MONDAY).outcome)
        assertEquals("a miss isn't praised", ShowpieceOutcome.FORGOTTEN, Showpiece("Riff", stepsDone = 4).attempt().finish(20, MONDAY).outcome)
    }

    @Test
    fun aReadyRiffIsPlayedAgainOnOtherDaysUntilItSticks() {
        val learned = Showpiece("Riff", stepsDone = 3, goodRuns = 2).play(90, MONDAY)
        assertEquals(1, learned.daysFromMemory)
        assertFalse("not again the same day", learned.isDue(MONDAY))
        assertEquals(1, learned.play(100, MONDAY).daysFromMemory)

        val nextDay = learned.play(30, MONDAY + 1)
        assertTrue("a bad run is no proof, and takes nothing away", nextDay.isReady && nextDay.isDue(MONDAY + 2))
        val stuck = learned.play(90, MONDAY + 1).play(90, MONDAY + 4)

        assertEquals(3, stuck.daysFromMemory)
        assertFalse(stuck.isDue(MONDAY + 17))
        assertTrue("known for good is still worth asking for", stuck.isDue(MONDAY + 18))
        assertFalse(Showpiece("Riff", stepsDone = 2).isDue(MONDAY))
    }

    @Test
    fun aKnownRiffComesBackAtGrowingGaps() {
        var piece = Showpiece("Riff", stepsDone = 4, daysFromMemory = 3, lastDayFromMemory = MONDAY)
        var day = MONDAY
        for (gap in listOf(14, 30, 60, 60)) {
            assertFalse(piece.isDue(day + gap - 1))
            assertTrue(piece.isDue(day + gap))
            day += gap
            piece = piece.play(90, day)
        }
    }

    @Test
    fun playingAKnownRiffBeforeItIsDueDoesNotMakeItsGapGrow() {
        val known = Showpiece("Riff", stepsDone = 4, daysFromMemory = 3, lastDayFromMemory = MONDAY)
        val playedDaily = (1..5).fold(known) { piece, day -> piece.play(100, MONDAY + day) }

        assertFalse(playedDaily.isDue(MONDAY + 5 + 13))
        assertTrue(playedDaily.isDue(MONDAY + 5 + 14))
    }

    @Test
    fun aForgottenRiffComesBackTheNextDayAndThenAtTheShortestGap() {
        val known = Showpiece("Riff", stepsDone = 4, daysFromMemory = 3, lastDayFromMemory = MONDAY, comebacks = 2)
        val missed = known.play(30, MONDAY + 60)

        assertTrue("nothing is taken away", missed.isReady)
        assertTrue(missed.isDue(MONDAY + 61))
        val again = missed.play(90, MONDAY + 61)
        assertFalse(again.isDue(MONDAY + 61 + 13))
        assertTrue(again.isDue(MONDAY + 61 + 14))
    }

    @Test
    fun aSecondTryTheSameDayIsStillAComeback() {
        val known = Showpiece("Riff", stepsDone = 4, daysFromMemory = 3, lastDayFromMemory = MONDAY)

        assertEquals(1, known.play(30, MONDAY + 14).play(90, MONDAY + 14).comebacks)
    }

    @Test
    fun riffsStillSettlingAreAskedForFirstThenTheMostOverdue() {
        fun known(title: String, day: Long, days: Int = 3) = Showpiece(title, stepsDone = 4, daysFromMemory = days, lastDayFromMemory = day)
        val late = known("Late", MONDAY - 20)
        val later = known("Later", MONDAY - 40)
        val settling = known("Settling", MONDAY - 1, days = 1)

        assertEquals("Settling", Setlist(listOf(late, later, settling)).dueOn(MONDAY)?.title)
        assertEquals("Later", Setlist(listOf(late, later)).dueOn(MONDAY)?.title)
    }

    /** Otherwise the riff being learned would be hard to reach until the old one went well. */
    @Test
    fun onlyOneRiffADayIsAskedForAgainHoweverItWent() {
        val known = listOf("A", "B", "C").map { Showpiece(it, stepsDone = 4) }
        val setlist = known.fold(Setlist().add("Jingle Bells")) { list, piece -> list.update(piece) }
        val lessons = lessonsNamed("A", "B", "C", "Jingle Bells")
        val afterABadRun = setlist.update(known.first().play(30, MONDAY))

        assertEquals("A", setlist.riffToOpen(lessons, MONDAY, warmUp = "A"))
        assertEquals("Jingle Bells", afterABadRun.riffToOpen(lessons, MONDAY, warmUp = "A"))
        assertEquals("A", afterABadRun.riffToOpen(lessons, MONDAY + 1, warmUp = "A"))
        assertEquals("a good run the same day still counts", 1, afterABadRun.pieceNamed("A")!!.play(90, MONDAY).daysFromMemory)
    }

    /** One old thing a day: on days that warm up on a lesson, the known riff waits. */
    @Test
    fun aDueRiffIsOnlyOfferedWhenItIsTheDaysWarmUp() {
        val setlist = Setlist().add("Jingle Bells").update(Showpiece("Ode to Joy", stepsDone = 4))
        val lessons = lessonsNamed("Ode to Joy", "Jingle Bells")

        assertEquals("Ode to Joy", setlist.riffToOpen(lessons, MONDAY, warmUp = "Ode to Joy"))
        assertEquals("Jingle Bells", setlist.riffToOpen(lessons, MONDAY, warmUp = "Open strings"))
    }

    @Test
    fun aRiffDueTodayOpensBeforeTheNextOne() {
        val learned = Showpiece("Ode to Joy", stepsDone = 4, daysFromMemory = 1, lastDayFromMemory = MONDAY)
        val setlist = Setlist().add("Jingle Bells").update(learned)
        val lessons = lessonsNamed("Ode to Joy", "Jingle Bells")

        assertEquals("Jingle Bells", setlist.riffToOpen(lessons, MONDAY, warmUp = "Ode to Joy"))
        assertEquals("Ode to Joy", setlist.riffToOpen(lessons, MONDAY + 1, warmUp = "Ode to Joy"))
        assertEquals(learned, setlist.dueOn(MONDAY + 1))
    }

    @Test
    fun theFirstTryInTimeIsRememberedToCompareWith() {
        val piece = Showpiece("Riff").play(100).play(45).play(70)

        assertEquals(45, piece.firstPercent)
        assertEquals(70, piece.bestPercent)
    }

    @Test
    fun thePlayerChoosesWhatComesFirst() {
        val setlist = Setlist().add("A").add("B").add("C").moveToTop("C")

        assertEquals(listOf("C", "A", "B"), setlist.learning.map { it.title })
        assertEquals("C", setlist.next?.title)
        assertEquals(setlist, setlist.add("A"))
        assertEquals(listOf("C", "B"), setlist.remove("A").learning.map { it.title })
    }

    @Test
    fun whatIsReadyLeavesTheLearningList() {
        val setlist = Setlist().add("A").add("B").update(Showpiece("A", stepsDone = 4))

        assertEquals(listOf("A"), setlist.ready.map { it.title })
        assertEquals(listOf("B"), setlist.learning.map { it.title })
        assertNull(Setlist().next)
    }

    @Test
    fun updatingAPieceThatIsNotListedAddsIt() {
        assertEquals(1, Setlist().update(Showpiece("A", stepsDone = 1)).learning.single().stepsDone)
    }

    @Test
    fun onlyTheRiffOfALongSongIsLearned() {
        val song = lessonOf(noteCount = 100)

        assertTrue(Showpiece("Song").needsPart(song))
        assertFalse(Showpiece("Song").needsPart(lessonOf(noteCount = 20)))
        val piece = Showpiece("Song", part = 8..23)
        assertFalse(piece.needsPart(song))
        assertEquals(16, piece.lessonFrom(song).noteCount)
        assertEquals(song, Showpiece("Song").lessonFrom(song))
    }

    @Test
    fun aPartOutsideAnEditedLessonIsIgnored() {
        val shortened = lessonOf(noteCount = 10)

        assertEquals(shortened, Showpiece("Song", part = 8..23).lessonFrom(shortened))
    }

    private fun lessonOf(noteCount: Int) =
        Exercise("Song", BassTunings.STANDARD, 100, List(noteCount) { TabNote(0, it % 5) })

    private val shortLesson = Exercise("Ode to Joy", BassTunings.STANDARD, 100, List(8) { TabNote(0, it) })
    private val firstRiff = PartyRiffs.all.first().title

    /** @param titles Lessons to have. Type: String @return Each by its title. Type: Map<String, Exercise> */
    private fun lessonsNamed(vararg titles: String): Map<String, Exercise> = titles.associateWith { shortLesson.copy(title = it) }

    @Test
    fun theNextRiffOpensStraightAway() =
        assertEquals("Ode to Joy", Setlist().add("Ode to Joy").add("Jingle Bells").riffToOpen(lessonsNamed("Ode to Joy", "Jingle Bells"), MONDAY, warmUp = null))

    @Test
    fun anEmptyListOpensTheFirstRiff() = assertEquals(firstRiff, Setlist().riffToOpen(lessonsNamed(firstRiff), MONDAY, warmUp = null))

    @Test
    fun aRiffThatNeedsItsTabOrAPartIsLeftToTheList() {
        val longLesson = mapOf("My song" to shortLesson.copy(title = "My song", notes = List(Showpiece.LONGEST_WHOLE_NOTES + 1) { TabNote(0, 0) }))

        assertNull(Setlist().add("Lantern Street").riffToOpen(lessonsNamed("Ode to Joy"), MONDAY, warmUp = null))
        assertNull(Setlist().add("My song").riffToOpen(longLesson, MONDAY, warmUp = null))
        assertEquals("My song", Setlist().update(Showpiece("My song", part = 0..7)).riffToOpen(longLesson, MONDAY, warmUp = null))
    }

    @Test
    fun withEverythingLearnedThereIsNoNextRiff() =
        assertNull(Setlist().update(Showpiece("Ode to Joy", stepsDone = 4, daysFromMemory = 3, lastDayFromMemory = MONDAY)).riffToOpen(lessonsNamed("Ode to Joy"), MONDAY, warmUp = null))

    private companion object {
        const val MONDAY = 20_000L
    }

    @Test
    fun rightNotesWithUnevenTimingKeepTheSpeedAndLoseNothing() {
        val piece = Showpiece("Riff", stepsDone = 2, goodRuns = 1, roughRuns = 2)

        val after = piece.attempt().finish(100, MONDAY, isSteady = false)

        assertEquals(ShowpieceOutcome.UNEVEN, after.outcome)
        assertEquals(piece.attempt().tempoBpm(100), after.piece.attempt().tempoBpm(100))
        assertEquals(1, after.piece.goodRuns)
        assertEquals("not a rough run either", 2, after.piece.roughRuns)
        assertEquals(100, after.piece.bestPercent)
    }

    @Test
    fun anUnevenRunKeepsTheSlowerSpeedToo() {
        val stuck = Showpiece("Riff", stepsDone = 2, roughRuns = 3)

        assertEquals(64, stuck.attempt().finish(100, MONDAY, isSteady = false).piece.attempt().tempoBpm(100))
    }

    @Test
    fun timingOnlyMattersForTheRightNotesOfARiffBeingLearned() {
        assertEquals(ShowpieceOutcome.NOT_YET, Showpiece("Riff", stepsDone = 2).attempt().finish(70, MONDAY, isSteady = false).outcome)
        assertEquals(ShowpieceOutcome.STILL_READY, Showpiece("Riff", stepsDone = 4).attempt().finish(100, MONDAY, isSteady = false).outcome)
    }

    @Test
    fun aRunWithMissedNotesIsNeverFollowedByAFasterOne() {
        for (stepsDone in 1..3) for (goodRuns in 0..2) for (roughRuns in listOf(0, Showpiece.ROUGH_RUNS_UNTIL_STUCK)) {
            val attempt = Showpiece("Riff", stepsDone = stepsDone, goodRuns = goodRuns, roughRuns = roughRuns).attempt()
            val after = attempt.finish(88, MONDAY, hasRightNotes = false).piece.attempt()

            assertTrue("$attempt, then $after", after.tempoBpm(100) <= attempt.tempoBpm(100))
        }
    }

    @Test
    fun aRunWithMissedNotesSaysTheSpeedStays() {
        val piece = Showpiece("Riff", stepsDone = 1)

        assertEquals(ShowpieceResult(piece.copy(firstPercent = 88, bestPercent = 88), ShowpieceOutcome.MISSED_SOME), piece.attempt().finish(88, MONDAY, hasRightNotes = false))
        assertEquals("the same speed comes next anyway", ShowpieceOutcome.GOOD_RUN, piece.copy(goodRuns = 1).attempt().finish(88, MONDAY, hasRightNotes = false).outcome)
    }

    /** From untimed phrases to the whole song at full speed is too big a jump. */
    @Test
    fun withoutTheTabTheSpeedGrowsToTheRealOne() {
        assertEquals(listOf(70, 85, 100), (0..2).map { Showpiece("Riff", stepsDone = 3, goodRuns = it).attempt().tempoBpm(100) })
        assertEquals("a retry is slower than what went wrong", 80, Showpiece("Riff", stepsDone = 3, goodRuns = 2, roughRuns = 3).attempt().tempoBpm(100))
    }

    @Test
    fun aRiffAlreadyLearnedIsAlwaysPlayedAtItsRealSpeed() =
        assertEquals(100, Showpiece("Riff", stepsDone = 4).attempt().tempoBpm(100))
}
