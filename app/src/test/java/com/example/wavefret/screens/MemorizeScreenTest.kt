package com.example.wavefret.screens

import android.app.Activity
import android.app.Application
import android.graphics.Rect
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
import com.example.wavefret.practice.memorize.MemorizeActivity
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

/** Memorizing a song, from the practice screen and back. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class MemorizeScreenTest {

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

    private fun memorize(check: (MemorizeActivity) -> Unit) {
        ActivityScenario.launch<MemorizeActivity>(MemorizeActivity.intentFor(application, title)).use { it.onActivity(check) }
    }

    private fun practice(check: (PracticeActivity) -> Unit) {
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentToShow(application, title)).use { it.onActivity(check) }
    }

    private fun settledScreenshot(activity: Activity, name: String) {
        shadowOf(Looper.getMainLooper()).idle()
        saveScreenshot(activity.window.decorView, name)
    }

    private fun MemorizeActivity.text(id: Int) = findViewById<TextView>(id).text.toString()

    private fun MemorizeActivity.shows(id: Int) = findViewById<View>(id).isVisible

    private fun MemorizeActivity.reach(note: Int, of: Int, atMillis: Long) =
        onProgress(PracticeProgress(note, of, note, 0, PitchReading.SILENT), atMillis)

    /** Plays a phrase through with or without waiting so long that a note is shown. */
    private fun MemorizeActivity.playPhrase(notes: Int, isHelped: Boolean = false) {
        beginListening(nowMillis = 0)
        reach(0, notes, if (isHelped) 5_000 else 100)
        reach(notes, notes, 6_000)
    }

    @Test
    fun nothingGivesThePhraseAwayWhileItIsPlayed() {
        save(Showpiece(title, stepsDone = 2, goodRuns = 2))
        memorize { activity ->
            activity.showRound()
            assertEquals("Phrase 1 of 4", activity.text(R.id.memorizeWhereTextView))
            assertEquals("Listen", activity.text(R.id.memorizeNowTextView))
            assertFalse(activity.shows(R.id.memorizeTabCard))
            settledScreenshot(activity, "memorize_listen")

            activity.onHeard()
            assertEquals("Now you", activity.text(R.id.memorizeNowTextView))
            assertFalse(activity.shows(R.id.memorizeTabCard))
            settledScreenshot(activity, "memorize_play")
        }
    }

    /** The real thing, with a silent room for a microphone: it plays, leaves time to sing, then listens and helps. */
    @Test
    fun onePhraseFollowsItsOwnCourse() {
        save(Showpiece(title, stepsDone = 2))
        memorize { activity ->
            activity.findViewById<View>(R.id.memorizeStartButton).performClick()
            val seen = linkedSetOf<String>()
            val endMillis = System.currentTimeMillis() + 60_000
            while ("G" !in seen && System.currentTimeMillis() < endMillis) {
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
                Thread.sleep(2)
                seen += activity.text(R.id.memorizeNowTextView)
            }
            assertEquals(listOf("Listen", "Sing it", "Now you", "G"), seen.toList())

            activity.findViewById<View>(R.id.memorizeStartButton).performClick()
            assertEquals("Start", activity.text(R.id.memorizeStartButton))
            assertEquals("Memorize", activity.text(R.id.memorizeNowTextView))
        }
    }

    @Test
    fun theFirstTimeSaysWhatThisIsAndWaits() {
        save(Showpiece(title, stepsDone = 2))
        memorize { activity ->
            assertEquals("Memorize", activity.text(R.id.memorizeNowTextView))
            assertEquals("Start", activity.text(R.id.memorizeStartButton))
            settledScreenshot(activity, "memorize_ready")
        }
    }

    /** Whoever comes back has just asked for it, so there is nothing left to press. */
    @Test
    fun whoComesBackHearsTheNextPhraseAtOnce() {
        save(Showpiece(title, stepsDone = 2, memorizedPhrases = setOf(0)))
        memorize { activity ->
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals("Stop", activity.text(R.id.memorizeStartButton))
            assertEquals("Phrase 2 of 4", activity.text(R.id.memorizeWhereTextView))
            assertEquals("Listen", activity.text(R.id.memorizeNowTextView))
        }
    }

    @Test
    @Config(sdk = [35], qualifiers = "es-rMX-w360dp-h640dp-notnight-xhdpi", fontScale = 1.5f)
    fun everythingFitsASmallPhoneWithLargeText() {
        save(Showpiece(title, stepsDone = 2))
        memorize { activity ->
            settledScreenshot(activity, "memorize_ready_es_large")
            activity.onHeard()
            activity.playPhrase(notes = 6, isHelped = true)
            activity.showRound()
            settledScreenshot(activity, "memorize_look_es_large")
            val tab = activity.findViewById<View>(R.id.memorizeTabStaffView)
            val seen = Rect().also(tab::getGlobalVisibleRect)
            assertEquals("every string can be seen without scrolling", tab.height, seen.height())
            activity.showLetter("G")
            settledScreenshot(activity, "memorize_letter_es_large")
        }
        practice { settledScreenshot(it, "practice_memorize_es_large") }
    }

    @Test
    fun onlyTheNoteThatDoesNotComeIsShown() {
        save(Showpiece(title, stepsDone = 2))
        memorize { activity ->
            activity.onHeard()
            activity.beginListening(nowMillis = 0)
            activity.reach(2, of = 6, atMillis = 1_000)
            assertEquals("Now you", activity.text(R.id.memorizeNowTextView))
            assertEquals("Notes: 2 of 6", activity.text(R.id.memorizeNotesTextView))

            activity.reach(2, of = 6, atMillis = 9_000)
            assertEquals("A", activity.text(R.id.memorizeNowTextView))
            assertEquals("Pluck only the open A string", activity.text(R.id.memorizeHelpTextView))
            settledScreenshot(activity, "memorize_stuck")

            activity.reach(3, of = 6, atMillis = 9_100)
            assertEquals("Now you", activity.text(R.id.memorizeNowTextView))
        }
    }

    @Test
    fun aPhraseThatNeededHelpIsSeenOnce() {
        save(Showpiece(title, stepsDone = 2))
        memorize { activity ->
            activity.onHeard()
            activity.playPhrase(notes = 6, isHelped = true)
            assertEquals("Look once, then try again.", activity.text(R.id.memorizeHelpTextView))
            activity.showRound()
            assertTrue(activity.shows(R.id.memorizeTabCard))
            settledScreenshot(activity, "memorize_look")
            assertTrue("tall enough to read", activity.findViewById<View>(R.id.memorizeTabStaffView).height > 300)

            activity.playPhrase(notes = 6)
            activity.showRound()
            assertFalse(activity.shows(R.id.memorizeTabCard))
            assertEquals(emptySet<Int>(), saved().memorizedPhrases)
        }
    }

    @Test
    fun eachPhraseIsKeptAsSoonAsItIsKnown() {
        save(Showpiece(title, stepsDone = 2, goodRuns = 2))
        memorize { activity ->
            activity.onHeard()
            activity.playPhrase(notes = 6)
            assertEquals("Memorized: 1 of 4", activity.text(R.id.memorizeKnownTextView))
            assertEquals(setOf(0), saved().memorizedPhrases)
        }
        memorize { assertEquals("Phrase 2 of 4", it.apply { showRound() }.text(R.id.memorizeWhereTextView)) }
    }

    @Test
    fun theWholeSongMemorizedLeavesTheFullSpeedRunToPlay() {
        save(Showpiece(title, stepsDone = 2, goodRuns = 2))
        memorize { activity ->
            for (notes in listOf(6, 6, 7, 6)) {
                activity.onHeard()
                activity.playPhrase(notes)
            }
            activity.showRound()
            assertEquals("Two phrases together", activity.text(R.id.memorizeWhereTextView))
            activity.playPhrase(notes = 12)
            activity.playPhrase(notes = 13)
            activity.showEnd()

            assertEquals("Memorized: 4 of 4", activity.text(R.id.memorizeNowTextView))
            assertEquals("You know the whole song. Now play it with the click.", activity.text(R.id.memorizeHelpTextView))
            settledScreenshot(activity, "memorize_done")
        }
        assertEquals(Showpiece(title, stepsDone = 2, goodRuns = 2, memorizedPhrases = setOf(0, 1, 2, 3, 4, 5)), saved())
        val result = container.practiceResultsRepository.listResults().single()
        assertEquals(title + PracticeResult.MEMORIZED_SUFFIX to 100, result.exerciseTitle to result.scorePercent)
    }

    @Test
    fun thePracticeScreenOffersItWhenItHelps() {
        save(Showpiece(title, stepsDone = 1))
        practice { assertFalse(it.findViewById<View>(R.id.practiceMemorizeButton).isVisible) }

        save(Showpiece(title, stepsDone = 2, goodRuns = 2))
        practice { activity ->
            val button = activity.findViewById<TextView>(R.id.practiceMemorizeButton)
            assertEquals("Memorize it", button.text)
            settledScreenshot(activity, "practice_memorize")
            button.performClick()
            assertEquals(MemorizeActivity::class.java.name, shadowOf(activity).nextStartedActivity.component!!.className)
        }
    }

    @Test
    fun whatWasLearnedIsThereOnTheWayBack() {
        save(Showpiece(title, stepsDone = 1, goodRuns = 1))
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentToShow(application, title)).use { scenario ->
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.STARTED)
            save(Showpiece(title, stepsDone = 2, memorizedPhrases = setOf(0, 1, 2, 3)))
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            scenario.onActivity { activity ->
                assertTrue(activity.findViewById<TextView>(R.id.practiceExerciseDetailTextView).text.startsWith("Step 3 of 4"))
                assertEquals("Memorized: 4 of 4", activity.findViewById<TextView>(R.id.practiceMemorizeButton).text)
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
            assertEquals("Memorize it", next.text)
            assertEquals("Play it again", sheet.findViewById<TextView>(R.id.practiceSummaryTryAgainButton).text)
            assertTrue(sheet.findViewById<View>(R.id.practiceSummaryTryAgainButton).isVisible)
            saveScreenshot(sheet.findViewById(R.id.practiceSummaryRoot), "memorize_offer")
            next.performClick()
            assertEquals(MemorizeActivity::class.java.name, shadowOf(activity).nextStartedActivity.component!!.className)
        }
    }

    @Test
    @Config(sdk = [35], qualifiers = "es-w411dp-h891dp-night-xxhdpi")
    fun aLetterIsAskedByItselfForThoseWhoSayDoReMi() {
        memorize { activity ->
        assertEquals(listOf("G", "A"), activity.lettersToAsk())
        activity.askLetter("G")
        assertEquals("G", activity.text(R.id.memorizeNowTextView))
        assertFalse(activity.shows(R.id.memorizeTabCard))
        assertFalse(activity.onLetterHeard("G", midi = 33, afterMillis = 1_500))
        settledScreenshot(activity, "memorize_letter_es")

        activity.showLetter("G")
        assertEquals("G  Sol", activity.text(R.id.memorizeNowTextView))
        assertEquals("Toca solo la cuerda E, traste 3", activity.text(R.id.memorizeHelpTextView))
        assertTrue("any G will do", activity.onLetterHeard("G", midi = 43, afterMillis = 1_500))
        }
    }

    /** The real thing in a silent room: the letter alone, then its name and place. */
    @Test
    @Config(sdk = [35], qualifiers = "es-w411dp-h891dp-night-xxhdpi")
    fun aLetterThatDoesNotComeIsShownInTheEnd() {
        save(Showpiece(title, stepsDone = 2))
        memorize { activity ->
            activity.findViewById<View>(R.id.memorizeStartButton).performClick()
            val seen = linkedSetOf<String>()
            val endMillis = System.currentTimeMillis() + 60_000
            while ("G  Sol" !in seen && System.currentTimeMillis() < endMillis) {
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
                Thread.sleep(2)
                seen += activity.text(R.id.memorizeNowTextView)
            }
            assertEquals(listOf("G", "G  Sol"), seen.toList())
            activity.findViewById<View>(R.id.memorizeStartButton).performClick()
        }
    }

    @Test
    fun aStringStillRingingDoesNotAnswerForThePlayer() {
        memorize { activity ->
            assertFalse(activity.onLetterHeard("G", midi = 31, afterMillis = 190))
            assertTrue(activity.onLetterHeard("G", midi = 31, afterMillis = 1_500))
        }
    }

    /** Leaving a phrase halfway and hearing it again must not count its shown notes against the player. */
    @Test
    fun aPhraseLeftHalfwayDoesNotSpoilTheScore() {
        save(Showpiece(title, stepsDone = 2))
        memorize { activity ->
            activity.onHeard()
            repeat(3) {
                activity.beginListening(nowMillis = 0)
                activity.reach(0, of = 6, atMillis = 5_000)
            }
            for (notes in listOf(6, 6, 7, 6)) {
                activity.onHeard()
                activity.playPhrase(notes)
            }
            activity.playPhrase(notes = 12)
            activity.playPhrase(notes = 13)
        }
        assertEquals(100, container.practiceResultsRepository.listResults().single().scorePercent)
    }

    @Test
    fun memorizingIsNotOfferedWhilePlaying() {
        save(Showpiece(title, stepsDone = 2))
        practice { activity ->
            assertTrue(activity.findViewById<View>(R.id.practiceMemorizeButton).isVisible)
            activity.findViewById<View>(R.id.practiceStartButton).performClick()
            assertFalse("not while playing", activity.findViewById<View>(R.id.practiceMemorizeButton).isShown)
        }
    }

    @Test
    fun nobodyElseIsAsked() {
        memorize { assertEquals(emptyList<String>(), it.lettersToAsk()) }
    }
}
