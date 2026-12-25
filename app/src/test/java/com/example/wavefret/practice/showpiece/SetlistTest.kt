package com.example.wavefret.practice.showpiece

import com.example.wavefret.tuner.BassTunings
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
    private fun Showpiece.play(percent: Int): Showpiece = attempt().finish(percent).piece

    @Test
    fun aPieceIsLearnedInFourSteps() {
        val steps = generateSequence(Showpiece("Riff")) { it.play(100) }.take(5).map { it.nextStep }.toList()

        assertEquals(listOf(ShowStep.NOTES, ShowStep.SLOWLY, ShowStep.FULL_SPEED, ShowStep.FROM_MEMORY, null), steps)
    }

    @Test
    fun onlyPlayingFromMemoryMakesItReady() {
        val beforeLast = generateSequence(Showpiece("Riff")) { it.play(100) }.elementAt(3)

        assertFalse(beforeLast.isReady)
        assertTrue(beforeLast.play(90).isReady)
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

    @Test
    fun threeRoughRunsBringASlowerTempo() {
        val stuck = generateSequence(Showpiece("Riff", stepsDone = 2)) { it.play(50) }.elementAt(3)

        assertTrue(stuck.isStuck)
        assertTrue(stuck.attempt().tempoBpm(100) < 100)
        assertEquals(100, Showpiece("Riff", stepsDone = 2).attempt().tempoBpm(100))
    }

    @Test
    fun playingItWellSlowerGoesBackToTheStepsOwnSpeed() {
        val stuck = generateSequence(Showpiece("Riff", stepsDone = 2)) { it.play(50) }.elementAt(3)

        val after = stuck.attempt().finish(100)

        assertEquals(ShowpieceOutcome.UNSTUCK, after.outcome)
        assertEquals(ShowStep.FULL_SPEED, after.piece.nextStep)
        assertEquals(100, after.piece.attempt().tempoBpm(100))
    }

    @Test
    fun theOutcomeSaysWhatChanged() {
        val piece = Showpiece("Riff", stepsDone = 1)

        assertEquals(ShowpieceOutcome.STEP_DONE, piece.attempt().finish(90).outcome)
        assertEquals(ShowpieceOutcome.NOT_YET, piece.attempt().finish(50).outcome)
        assertEquals(ShowpieceOutcome.STUCK, piece.play(50).play(50).attempt().finish(50).outcome)
        assertEquals(ShowpieceOutcome.READY, Showpiece("Riff", stepsDone = 3).attempt().finish(90).outcome)
        assertEquals(ShowpieceOutcome.STILL_READY, Showpiece("Riff", stepsDone = 4).attempt().finish(20).outcome)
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
        assertEquals("Ode to Joy", Setlist().add("Ode to Joy").add("Jingle Bells").riffToOpen(lessonsNamed("Ode to Joy", "Jingle Bells")))

    @Test
    fun anEmptyListOpensTheFirstRiff() = assertEquals(firstRiff, Setlist().riffToOpen(lessonsNamed(firstRiff)))

    @Test
    fun aRiffThatNeedsItsTabOrAPartIsLeftToTheList() {
        val longLesson = mapOf("My song" to shortLesson.copy(title = "My song", notes = List(60) { TabNote(0, 0) }))

        assertNull(Setlist().add("Beat It").riffToOpen(lessonsNamed("Ode to Joy")))
        assertNull(Setlist().add("My song").riffToOpen(longLesson))
        assertEquals("My song", Setlist().update(Showpiece("My song", part = 0..7)).riffToOpen(longLesson))
    }

    @Test
    fun withEverythingLearnedThereIsNoNextRiff() =
        assertNull(Setlist().update(Showpiece("Ode to Joy", stepsDone = 4)).riffToOpen(lessonsNamed("Ode to Joy")))
}
