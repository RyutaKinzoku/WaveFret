package com.example.wavefret.screens

import android.app.Activity
import android.app.Application
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.R
import com.example.wavefret.common.music.DailyTuningCheck
import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.practice.PitchReading
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.PracticeProgress
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.byheart.ByHeartActivity
import com.example.wavefret.practice.progression.PracticeResult
import com.example.wavefret.practice.showpiece.Setlist
import com.example.wavefret.practice.showpiece.Showpiece
import java.time.Duration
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

/** Learning a song by heart, from the practice screen and back. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class ByHeartScreenTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val container = AppContainer(application)
    private val title = "Happy Birthday"

    @Before
    fun tuneFirst() {
        QuietMicrophone.allowIn(application)
        DailyTuningCheck(application).markDone(LocalDay.of(System.currentTimeMillis()))
    }

    private fun save(piece: Showpiece) = container.setlistRepository.save(Setlist().update(piece))

    private fun saved() = container.setlistRepository.load().pieceNamed(title)!!

    private fun byHeart(check: (ByHeartActivity) -> Unit) {
        ActivityScenario.launch<ByHeartActivity>(ByHeartActivity.intentFor(application, title)).use { it.onActivity(check) }
    }

    private fun practice(check: (PracticeActivity) -> Unit) {
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentToShow(application, title)).use { it.onActivity(check) }
    }

    private fun settledScreenshot(activity: Activity, name: String) {
        shadowOf(Looper.getMainLooper()).idle()
        saveScreenshot(activity.window.decorView, name)
    }

    private fun ByHeartActivity.text(id: Int) = findViewById<TextView>(id).text.toString()

    private fun ByHeartActivity.shows(id: Int) = findViewById<View>(id).isVisible

    private fun ByHeartActivity.reach(note: Int, of: Int, atMillis: Long) =
        onProgress(PracticeProgress(note, of, note, 0, PitchReading.SILENT), atMillis)

    /** Plays a phrase through with or without waiting so long that a note is shown. */
    private fun ByHeartActivity.playPhrase(notes: Int, isHelped: Boolean = false) {
        beginListening(nowMillis = 0)
        reach(0, notes, if (isHelped) 5_000 else 100)
        reach(notes, notes, 6_000)
    }

    @Test
    fun nothingGivesThePhraseAwayWhileItIsPlayed() {
        save(Showpiece(title, stepsDone = 2, goodRuns = 2))
        byHeart { activity ->
            activity.showRound()
            assertEquals("Phrase 1 of 4", activity.text(R.id.byHeartWhereTextView))
            assertEquals("Listen", activity.text(R.id.byHeartNowTextView))
            assertFalse(activity.shows(R.id.byHeartTabCard))
            settledScreenshot(activity, "by_heart_listen")

            activity.onHeard()
            assertEquals("Now you", activity.text(R.id.byHeartNowTextView))
            assertFalse(activity.shows(R.id.byHeartTabCard))
            settledScreenshot(activity, "by_heart_play")
        }
    }

    /** The real thing, with a silent room for a microphone: it plays, leaves time to sing, then listens and helps. */
    @Test
    fun onePhraseFollowsItsOwnCourse() {
        save(Showpiece(title, stepsDone = 2))
        byHeart { activity ->
            activity.findViewById<View>(R.id.byHeartStartButton).performClick()
            val seen = linkedSetOf<String>()
            val endMillis = System.currentTimeMillis() + 60_000
            while ("G" !in seen && System.currentTimeMillis() < endMillis) {
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
                Thread.sleep(2)
                seen += activity.text(R.id.byHeartNowTextView)
            }
            assertEquals(listOf("Listen", "Sing it", "Now you", "G"), seen.toList())

            activity.findViewById<View>(R.id.byHeartStartButton).performClick()
            assertEquals("Start", activity.text(R.id.byHeartStartButton))
            assertEquals("By heart", activity.text(R.id.byHeartNowTextView))
        }
    }

    @Test
    fun onlyTheNoteThatDoesNotComeIsShown() {
        save(Showpiece(title, stepsDone = 2))
        byHeart { activity ->
            activity.onHeard()
            activity.beginListening(nowMillis = 0)
            activity.reach(2, of = 6, atMillis = 1_000)
            assertEquals("Now you", activity.text(R.id.byHeartNowTextView))
            assertEquals("2 of 6 notes", activity.text(R.id.byHeartNotesTextView))

            activity.reach(2, of = 6, atMillis = 9_000)
            assertEquals("A", activity.text(R.id.byHeartNowTextView))
            assertEquals("Pluck only the open A string", activity.text(R.id.byHeartHelpTextView))
            settledScreenshot(activity, "by_heart_stuck")

            activity.reach(3, of = 6, atMillis = 9_100)
            assertEquals("Now you", activity.text(R.id.byHeartNowTextView))
        }
    }

    @Test
    fun aPhraseThatNeededHelpIsSeenOnce() {
        save(Showpiece(title, stepsDone = 2))
        byHeart { activity ->
            activity.onHeard()
            activity.playPhrase(notes = 6, isHelped = true)
            assertEquals("Look once, then try again.", activity.text(R.id.byHeartHelpTextView))
            activity.showRound()
            assertTrue(activity.shows(R.id.byHeartTabCard))
            settledScreenshot(activity, "by_heart_look")
            assertTrue("tall enough to read", activity.findViewById<View>(R.id.byHeartTabStaffView).height > 300)

            activity.playPhrase(notes = 6)
            activity.showRound()
            assertFalse(activity.shows(R.id.byHeartTabCard))
            assertEquals(emptySet<Int>(), saved().knownByHeart)
        }
    }

    @Test
    fun eachPhraseIsKeptAsSoonAsItIsKnown() {
        save(Showpiece(title, stepsDone = 2, goodRuns = 2))
        byHeart { activity ->
            activity.onHeard()
            activity.playPhrase(notes = 6)
            assertEquals("You know 1 of 4 by heart.", activity.text(R.id.byHeartKnownTextView))
            assertEquals(setOf(0), saved().knownByHeart)
        }
        byHeart { assertEquals("Phrase 2 of 4", it.apply { showRound() }.text(R.id.byHeartWhereTextView)) }
    }

    @Test
    fun theWholeSongByHeartLeavesTheFullSpeedRunToPlay() {
        save(Showpiece(title, stepsDone = 2, goodRuns = 2))
        byHeart { activity ->
            for (notes in listOf(6, 6, 7, 6)) {
                activity.onHeard()
                activity.playPhrase(notes)
            }
            activity.showRound()
            assertEquals("Two phrases together", activity.text(R.id.byHeartWhereTextView))
            activity.playPhrase(notes = 12)
            activity.playPhrase(notes = 13)
            activity.showEnd()

            assertEquals("4 of 4 by heart", activity.text(R.id.byHeartNowTextView))
            assertEquals("The whole song is in your head. Now play it in time.", activity.text(R.id.byHeartHelpTextView))
            settledScreenshot(activity, "by_heart_done")
        }
        assertEquals(Showpiece(title, stepsDone = 2, goodRuns = 2, knownByHeart = setOf(0, 1, 2, 3, 4, 5)), saved())
        val result = container.practiceResultsRepository.listResults().single()
        assertEquals(title + PracticeResult.BY_HEART_SUFFIX to 100, result.exerciseTitle to result.scorePercent)
    }

    @Test
    fun thePracticeScreenOffersItWhenItHelps() {
        save(Showpiece(title, stepsDone = 1))
        practice { assertFalse(it.findViewById<View>(R.id.practiceByHeartButton).isVisible) }

        save(Showpiece(title, stepsDone = 2, goodRuns = 2))
        practice { activity ->
            val button = activity.findViewById<TextView>(R.id.practiceByHeartButton)
            assertEquals("Learn it by heart", button.text)
            settledScreenshot(activity, "practice_by_heart")
            button.performClick()
            assertEquals(ByHeartActivity::class.java.name, shadowOf(activity).nextStartedActivity.component!!.className)
        }
    }

    @Test
    fun whatWasLearnedIsThereOnTheWayBack() {
        save(Showpiece(title, stepsDone = 1, goodRuns = 1))
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentToShow(application, title)).use { scenario ->
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.STARTED)
            save(Showpiece(title, stepsDone = 2, knownByHeart = setOf(0, 1, 2, 3)))
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            scenario.onActivity { activity ->
                assertTrue(activity.findViewById<TextView>(R.id.practiceExerciseDetailTextView).text.startsWith("Step 3 of 4"))
                assertEquals("By heart: 4 of 4 phrases", activity.findViewById<TextView>(R.id.practiceByHeartButton).text)
            }
        }
    }

    @Test
    fun aGoodRunLeadsToItOnceAndTheTabStaysAChoice() {
        val song = container.allExercises().first { it.title == title }
        save(Showpiece(title, stepsDone = 1))
        practice { activity ->
            activity.onPracticeCompleted(song.atTempo(54), PracticeMode.TEMPO, PracticeProgress(25, 25, 25, 0, PitchReading.SILENT))
            shadowOf(Looper.getMainLooper()).idle()
            val sheet = ShadowDialog.getLatestDialog()
            val next = sheet.findViewById<TextView>(R.id.practiceSummaryNextButton)
            assertEquals("Learn it by heart", next.text)
            assertEquals("Play it again", sheet.findViewById<TextView>(R.id.practiceSummaryTryAgainButton).text)
            assertTrue(sheet.findViewById<View>(R.id.practiceSummaryTryAgainButton).isVisible)
            saveScreenshot(sheet.findViewById(R.id.practiceSummaryRoot), "by_heart_offer")
            next.performClick()
            assertEquals(ByHeartActivity::class.java.name, shadowOf(activity).nextStartedActivity.component!!.className)
        }
    }

    @Test
    @Config(sdk = [35], qualifiers = "es-w411dp-h891dp-night-xxhdpi")
    fun aLetterIsAskedByItselfForThoseWhoSayDoReMi() {
        byHeart { activity ->
        assertEquals(listOf("G", "A"), activity.lettersToAsk())
        activity.askLetter("G")
        assertEquals("G", activity.text(R.id.byHeartNowTextView))
        assertFalse(activity.shows(R.id.byHeartTabCard))
        assertFalse(activity.onLetterHeard("G", midi = 33))
        settledScreenshot(activity, "by_heart_letter_es")

        activity.showLetter("G")
        assertEquals("G  Sol", activity.text(R.id.byHeartNowTextView))
        assertEquals("Toca solo la cuerda E, traste 3", activity.text(R.id.byHeartHelpTextView))
        assertTrue("any G will do", activity.onLetterHeard("G", midi = 43))
        }
    }

    @Test
    fun nobodyElseIsAsked() {
        byHeart { assertEquals(emptyList<String>(), it.lettersToAsk()) }
    }
}
