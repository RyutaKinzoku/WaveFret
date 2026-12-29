package com.example.wavefret.screens

import android.app.Application
import android.app.Dialog
import android.content.Intent
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.widget.NestedScrollView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.R
import com.example.wavefret.common.appearance.AppearancePreferencesStore
import com.example.wavefret.common.appearance.TextSize
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.PitchReading
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.PracticeProgress
import com.example.wavefret.practice.jam.TuneUp
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.showpiece.Setlist
import com.example.wavefret.practice.showpiece.Showpiece
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.util.concurrent.TimeUnit

/** From a run that went wrong in one place, through practising that place, back to the whole piece. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class TrickyBitScreenTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val container = AppContainer(application)

    @Before
    fun allowTheMicrophone() = QuietMicrophone.allowIn(application)

    private fun open(intent: Intent, check: (PracticeActivity) -> Unit) {
        ActivityScenario.launch<PracticeActivity>(intent).use { it.onActivity(check) }
    }

    /** Opens a riff of 16 notes with some of its four steps done. */
    private fun onRiff(stepsDone: Int, check: (PracticeActivity) -> Unit) {
        container.setlistRepository.save(Setlist().update(Showpiece(RIFF, stepsDone = stepsDone)))
        open(PracticeActivity.intentToShow(application, RIFF), check)
    }

    /** Opens a lesson of 16 notes in tempo mode. */
    private fun onLesson(check: (PracticeActivity) -> Unit) = open(PracticeActivity.intentFor(application, LESSON)) { activity ->
        activity.findViewById<View>(R.id.practiceTempoModeButton).performClick()
        check(activity)
    }

    private fun lesson(title: String): Exercise = container.allExercises().first { it.title == title }

    private fun settle() = shadowOf(Looper.getMainLooper()).idle()

    private fun PracticeActivity.finishRun(title: String, missed: Set<Int>) {
        val played = lesson(title)
        onPracticeCompleted(played, PracticeMode.TEMPO, progressOf(played.noteCount, missed))
        settle()
    }

    private fun progressOf(noteCount: Int, missed: Set<Int>) =
        PracticeProgress(noteCount, noteCount, noteCount - missed.size, missed.size, PitchReading.SILENT, missedNoteIndices = missed)

    /** Ends the pass being played and waits for the next one, or for how it ended. */
    private fun PracticeActivity.finishPass(missCount: Int = 0) {
        onPassCompleted(progressOf(PASSAGE_NOTES, (0 until missCount).toSet()))
        assertTrue("the pause between passes belongs to the practice", isRunning || !ShadowDialog.getLatestDialog().isHidden)
        shadowOf(Looper.getMainLooper()).idleFor(2_100, TimeUnit.MILLISECONDS)
    }

    private val Dialog.isHidden get() = !isShowing
    private val PracticeActivity.isRunning get() = text(R.id.practiceStartButton) == getString(R.string.practice_stop)
    private fun PracticeActivity.text(id: Int) = findViewById<TextView>(id).text.toString()
    private fun Dialog.view(id: Int) = findViewById<View>(id)
    private fun Dialog.text(id: Int) = findViewById<TextView>(id).text.toString()

    private val summary get() = ShadowDialog.getLatestDialog()

    @Test
    fun aRiffThatWentWrongInOnePlaceOffersJustThatPlace() = onRiff(stepsDone = 2) { activity ->
        activity.finishRun(RIFF, MISSES)
        saveScreenshot(summary.window!!.decorView, "tricky_offer_riff_dark")

        assertTrue(summary.view(R.id.practiceSummaryTrickyGroup).isVisible)
        assertEquals(activity.getString(R.string.tricky_practice), summary.text(R.id.practiceSummaryNextButton))
        assertEquals(activity.getString(R.string.tricky_whole_riff), summary.text(R.id.practiceSummaryTryAgainButton))
        assertEquals(activity.getString(R.string.tricky_pluck), summary.text(R.id.practiceSummaryPluckTextView))
        assertFalse("open E no longer repeats the riff", summary.view(R.id.practiceSummaryMessageTextView).isVisible)
    }

    @Test
    fun fromAFailedRunToTheWholeRiffWithoutLettingGoOfTheBass() = onRiff(stepsDone = 3) { activity ->
        assertFalse(activity.findViewById<View>(R.id.practiceTabCard).isVisible)
        activity.finishRun(RIFF, MISSES)
        val historyBefore = container.practiceResultsRepository.listResults()
        val pieceBefore = container.setlistRepository.load().pieceNamed(RIFF)

        activity.onPluck(TuneUp.Ready)
        settle()
        assertTrue(activity.isRunning)
        assertTrue("the notes are shown while practising them", activity.findViewById<View>(R.id.practiceTabCard).isVisible)
        assertEquals("Note 1 of $PASSAGE_NOTES", activity.text(R.id.practiceNoteProgressTextView))
        saveScreenshot(activity.window.decorView, "tricky_first_pass_dark")

        activity.finishPass()
        assertEquals("one bar", activity.getString(R.string.practice_feedback_count_in, 4), activity.text(R.id.practiceFeedbackTextView))
        assertTrue(activity.text(R.id.practiceExerciseDetailTextView), activity.text(R.id.practiceExerciseDetailTextView).endsWith("60 BPM"))
        activity.finishPass()
        activity.finishPass(missCount = 2)
        assertTrue(activity.text(R.id.practiceExerciseDetailTextView), activity.text(R.id.practiceExerciseDetailTextView).endsWith("●○○○○ · 80 BPM"))
        saveScreenshot(activity.window.decorView, "tricky_second_speed_dark")
        repeat(4) { activity.finishPass() }

        assertEquals(activity.getString(R.string.tricky_got_it), summary.text(R.id.practiceSummaryRatingTextView))
        saveScreenshot(summary.window!!.decorView, "tricky_got_it_dark")
        assertFalse(activity.isRunning)
        assertEquals("nothing is recorded", historyBefore, container.practiceResultsRepository.listResults())
        assertEquals("no step is passed or lost", pieceBefore, container.setlistRepository.load().pieceNamed(RIFF))
        assertFalse("from memory again", activity.findViewById<View>(R.id.practiceTabCard).isVisible)

        activity.onPluck(TuneUp.Ready)
        settle()
        assertTrue(activity.isRunning)
        assertEquals("Note 1 of 16", activity.text(R.id.practiceNoteProgressTextView))
    }

    @Test
    fun itSaysHowEachPassWent() = onRiff(stepsDone = 2) { activity ->
        activity.finishRun(RIFF, MISSES)
        summary.view(R.id.practiceSummaryNextButton).performClick()
        settle()
        val feedback = listOf(0, 3, 0, 0, 0).map { misses ->
            activity.onPassCompleted(progressOf(PASSAGE_NOTES, (0 until misses).toSet()))
            activity.text(R.id.practiceFeedbackTextView).also { shadowOf(Looper.getMainLooper()).idleFor(2_100, TimeUnit.MILLISECONDS) }
        }

        assertEquals(listOf(R.string.tricky_in_time, R.string.tricky_again, R.string.tricky_faster, R.string.tricky_faster, R.string.tricky_same_speed).map(activity::getString), feedback)
    }

    @Test
    fun itStopsKindlyWhenItDoesNotWorkToday() = onRiff(stepsDone = 2) { activity ->
        activity.finishRun(RIFF, MISSES)
        activity.onPluck(TuneUp.Ready)
        settle()
        activity.finishPass()
        activity.finishPass()
        repeat(8) { activity.finishPass(missCount = 4) }

        assertEquals(activity.getString(R.string.summary_good), summary.text(R.id.practiceSummaryRatingTextView))
        assertTrue(summary.text(R.id.practiceSummaryMessageTextView).contains("60 BPM"))
        saveScreenshot(summary.window!!.decorView, "tricky_enough_dark")
        assertEquals(activity.getString(R.string.tricky_whole_riff), summary.text(R.id.practiceSummaryNextButton))
    }

    @Test
    fun stoppingInThePauseBetweenPassesStopsForGood() = onRiff(stepsDone = 3) { activity ->
        activity.finishRun(RIFF, MISSES)
        activity.onPluck(TuneUp.Ready)
        settle()
        activity.onPassCompleted(progressOf(PASSAGE_NOTES, emptySet()))
        activity.onPluck(TuneUp.Ready)
        assertEquals("a pluck in the pause starts nothing", "Note 1 of $PASSAGE_NOTES", activity.text(R.id.practiceNoteProgressTextView))

        activity.findViewById<View>(R.id.practiceStartButton).performClick()
        shadowOf(Looper.getMainLooper()).idleFor(5, TimeUnit.SECONDS)
        assertFalse(activity.isRunning)
        assertEquals("Note 1 of 16", activity.text(R.id.practiceNoteProgressTextView))
        assertFalse(activity.findViewById<View>(R.id.practiceTabCard).isVisible)
    }

    @Test
    fun leavingTheScreenEndsIt() {
        container.setlistRepository.save(Setlist().update(Showpiece(RIFF, stepsDone = 2)))
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentToShow(application, RIFF)).use { scenario ->
            scenario.onActivity {
                it.finishRun(RIFF, MISSES)
                it.onPluck(TuneUp.Ready)
                settle()
                it.onPassCompleted(progressOf(PASSAGE_NOTES, emptySet()))
            }
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.STARTED)
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            shadowOf(Looper.getMainLooper()).idleFor(5, TimeUnit.SECONDS)
            scenario.onActivity {
                assertFalse(it.isRunning)
                assertEquals("Note 1 of 16", it.text(R.id.practiceNoteProgressTextView))
            }
        }
    }

    @Test
    fun puttingTheOfferAwayGivesOpenEBackToTheWholeRiff() = onRiff(stepsDone = 2) { activity ->
        activity.finishRun(RIFF, MISSES)
        summary.dismiss()
        settle()
        activity.onPluck(TuneUp.Ready)
        settle()

        assertEquals("Note 1 of 16", activity.text(R.id.practiceNoteProgressTextView))
    }

    @Test
    fun aRunThatPassedOrMissedHereAndThereOffersNothing() = onRiff(stepsDone = 1) { activity ->
        activity.finishRun(RIFF, setOf(0, 4, 8, 12))
        assertFalse("scattered", summary.view(R.id.practiceSummaryTrickyGroup).isVisible)
        activity.finishRun(RIFF, setOf(8))
        assertFalse("passed", summary.view(R.id.practiceSummaryTrickyGroup).isVisible)
    }

    @Test
    fun aRunHeldBackByTwoMissedNotesTogetherOffersThem() = onRiff(stepsDone = 1) { activity ->
        activity.finishRun(RIFF, setOf(7, 8))
        assertTrue(summary.view(R.id.practiceSummaryTrickyGroup).isVisible)
    }

    @Test
    fun aLessonOffersItBesideWhatItOfferedBefore() = onLesson { activity ->
        activity.finishRun(LESSON, MISSES)
        saveScreenshot(summary.window!!.decorView, "tricky_offer_lesson_dark")
        assertEquals(activity.getString(R.string.summary_try_again), summary.text(R.id.practiceSummaryNextButton))
        summary.view(R.id.practiceSummaryTrickyButton).performClick()
        settle()

        assertTrue(activity.isRunning)
        assertEquals("Note 1 of $PASSAGE_NOTES", activity.text(R.id.practiceNoteProgressTextView))
        repeat(6) { activity.finishPass() }
        assertEquals(activity.getString(R.string.tricky_whole_song), summary.text(R.id.practiceSummaryNextButton))
        summary.view(R.id.practiceSummaryNextButton).performClick()
        settle()
        assertTrue(activity.isRunning)
        assertEquals("Note 1 of 16", activity.text(R.id.practiceNoteProgressTextView))
    }

    @Test
    fun aLessonThatWasTooFastIsSlowedDownInstead() = onLesson { activity ->
        activity.findViewById<View>(R.id.practiceFullSpeedButton).performClick()
        activity.finishRun(LESSON, (4..12).toSet())

        assertFalse(summary.view(R.id.practiceSummaryTrickyGroup).isVisible)
    }

    @Test
    @Config(qualifiers = "es-rMX-w360dp-h640dp-notnight-xxhdpi")
    fun everyButtonOfTheOfferCanBeReachedWithTheLargestText() {
        AppearancePreferencesStore(application).textSize = TextSize.entries.last()
        onLesson { activity ->
            activity.finishRun(LESSON, MISSES)
            saveScreenshot(summary.window!!.decorView, "tricky_offer_es_large")
            val lastButton = summary.view(R.id.practiceSummaryNextButton)
            val smallestTarget = 48 * activity.resources.displayMetrics.density
            val scroller = generateSequence(lastButton.parent) { it.parent }.filterIsInstance<NestedScrollView>().first()

            assertTrue(listOf(R.id.practiceSummaryTrickyButton, R.id.practiceSummaryNextButton).all { summary.view(it).height >= smallestTarget })
            scroller.scrollTo(0, lastButton.bottom)
            assertTrue("it scrolls into view", lastButton.bottom <= scroller.scrollY + scroller.height)
        }
    }

    private companion object {
        const val RIFF = "Habanera"
        const val LESSON = "E minor pentatonic"

        /** Leads to the fifth to eleventh notes. */
        val MISSES = setOf(6, 7, 8, 9)
        const val PASSAGE_NOTES = 7
    }
}
