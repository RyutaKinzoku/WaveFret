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
import com.example.wavefret.MainActivity
import com.example.wavefret.R
import com.example.wavefret.common.music.DailyTuningCheck
import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.practice.PitchReading
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.PracticeProgress
import com.example.wavefret.practice.daily.DailySet
import com.example.wavefret.practice.jam.JamActivity
import com.example.wavefret.practice.memorize.MemorizeActivity
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult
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

/**
 * A real day: phrases 1 and 3 of 4 memorized, then sent to play the whole
 * song without the tab, for 16, 24, 4 and 8%. Nobody said it was enough.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class EnoughForTodayScreenTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val container = AppContainer(application)
    private val title = "Happy Birthday"
    private val everything = setOf(0, 1, 2, 3, 4, 5)

    @Before
    fun tuneFirst() {
        QuietMicrophone.allowIn(application)
        DailyTuningCheck(application).markDone(LocalDay.of(System.currentTimeMillis()))
    }

    private fun save(known: Set<Int>, stepsDone: Int = 3, roughRuns: Int = 0) =
        container.setlistRepository.save(Setlist().update(Showpiece(title, stepsDone, memorizedPhrases = known, roughRuns = roughRuns)))

    private fun record(name: String, score: Int = 90, mode: PracticeMode = PracticeMode.TEMPO) =
        container.practiceResultsRepository.record(PracticeResult(name, mode, score, 9, 1, System.currentTimeMillis()))

    private fun recordMemorized() = record(title + PracticeResult.MEMORIZED_SUFFIX, 70, PracticeMode.WAIT)

    private fun Activity.text(id: Int) = findViewById<TextView>(id).text.toString()

    private fun Activity.shows(id: Int) = findViewById<View>(id).isVisible

    /** @return The screens a tap opened, the lowest first; Robolectric hands several over from the top down. */
    private fun Activity.openedBy(id: Int): List<String> {
        while (shadowOf(this).nextStartedActivity != null) Unit
        findViewById<View>(id).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        return generateSequence { shadowOf(this).nextStartedActivity }.map { it.component!!.className }.toList().reversed()
    }

    private val home = MainActivity::class.java.name
    private val jam = JamActivity::class.java.name
    private val practice = PracticeActivity::class.java.name
    private val memorizing = MemorizeActivity::class.java.name

    private fun memorize(check: (MemorizeActivity) -> Unit) =
        ActivityScenario.launch<MemorizeActivity>(MemorizeActivity.intentFor(application, title)).use { it.onActivity(check) }

    /** Goes through everything left; [helped] says which passages need help, first to last. */
    private fun MemorizeActivity.goThrough(vararg helped: Pair<Int, Boolean>) {
        findViewById<View>(R.id.memorizeStartButton).takeIf { text(R.id.memorizeStartButton) == "Stop" }?.performClick()
        for ((notes, isHelped) in helped) {
            onHeard()
            repeat(if (isHelped) 3 else 1) {
                beginListening(nowMillis = 0)
                onProgress(PracticeProgress(0, notes, 0, 0, PitchReading.SILENT), if (isHelped) 5_000 else 100)
                onProgress(PracticeProgress(notes, notes, notes, 0, PitchReading.SILENT), 6_000)
            }
        }
    }

    private fun play(hits: Int, check: (PracticeActivity, (Int) -> TextView) -> Unit) {
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentToShow(application, title)).use { scenario ->
            scenario.onActivity { activity ->
                val song = container.allExercises().first { it.title == title }
                val missed = (hits until 25).toSet()
                activity.onPracticeCompleted(song.atTempo(63), PracticeMode.TEMPO, PracticeProgress(25, 25, hits, 25 - hits, PitchReading.SILENT, missedNoteIndices = missed))
                shadowOf(Looper.getMainLooper()).idle()
                val sheet = ShadowDialog.getLatestDialog()
                check(activity) { sheet.findViewById(it) }
            }
        }
    }

    @Test
    fun memorizingEndsWithEnoughAndLeadsToTheJam() {
        save(known = setOf(0, 2))
        memorize { activity ->
            activity.goThrough(6 to true, 6 to true)
            activity.beginListening(0)
            repeat(2) {
                activity.beginListening(nowMillis = 0)
                activity.onProgress(PracticeProgress(0, 12, 0, 0, PitchReading.SILENT), 5_000)
                activity.onProgress(PracticeProgress(12, 12, 12, 0, PitchReading.SILENT), 6_000)
            }
            activity.showEnd()
            assertEquals("Memorized: 2 of 4", activity.text(R.id.memorizeNowTextView))
            assertEquals("That's enough new for today. Next time you go on with the next phrase.", activity.text(R.id.memorizeHelpTextView))
            assertEquals("Next: the jam", activity.text(R.id.memorizeStartButton))
            assertEquals("Keep memorizing", activity.text(R.id.memorizeHearButton))
            assertEquals("Play the whole song", activity.text(R.id.memorizeWithTabButton))
            shadowOf(Looper.getMainLooper()).idle()
            saveScreenshot(activity.window.decorView, "enough_memorize")

            assertEquals(listOf(home, jam), activity.openedBy(R.id.memorizeStartButton))
            assertEquals(listOf(home, practice), activity.openedBy(R.id.memorizeWithTabButton))
            assertEquals(listOf(memorizing), activity.openedBy(R.id.memorizeHearButton))
        }
    }

    @Test
    fun withTheJamPlayedTheDayIsDone() {
        save(known = setOf(0, 2))
        record(DailySet.JAM_TITLE)
        recordMemorized()
        memorize { activity ->
            activity.goThrough()
            activity.showEnd()
            assertEquals("Done for today", activity.text(R.id.memorizeStartButton))
            assertEquals(listOf(home), activity.openedBy(R.id.memorizeStartButton))
        }
    }

    @Test
    fun theEndSaysWhatIsLeft() {
        save(known = emptySet())
        memorize { activity ->
            activity.showEnd()
            assertEquals("This takes more than one day. Next time you go on from here.", activity.text(R.id.memorizeHelpTextView))
        }
        save(known = setOf(0, 1, 2, 3))
        memorize { activity ->
            activity.goThrough()
            activity.showEnd()
            assertEquals("That's enough new for today. Next time you join the phrases.", activity.text(R.id.memorizeHelpTextView))
        }
    }

    @Test
    fun withEveryPhraseKnownTheWholeSongComesNext() {
        save(known = everything)
        memorize { activity ->
            activity.goThrough()
            activity.showEnd()
            assertEquals("You know every phrase. Now play the whole song.", activity.text(R.id.memorizeHelpTextView))
            assertEquals("Play the whole song", activity.text(R.id.memorizeStartButton))
            assertEquals(listOf(home, practice), activity.openedBy(R.id.memorizeStartButton))
        }
    }

    /** The last step hides the tab, so a button promising it would not tell the truth. */
    @Test
    fun theTabIsOnlyOfferedWhereThereIsOne() {
        save(known = emptySet())
        memorize { assertFalse(it.shows(R.id.memorizeWithTabButton)) }
        save(known = emptySet(), stepsDone = 2)
        memorize { assertTrue(it.shows(R.id.memorizeWithTabButton)) }
    }

    @Test
    fun aLostRunAfterMemorizingIsEnoughForToday() {
        save(known = setOf(0, 2))
        recordMemorized()
        play(hits = 4) { activity, view ->
            assertEquals("Lost your place?", view(R.id.practiceSummaryRatingTextView).text)
            val message = view(R.id.practiceSummaryMessageTextView).text.toString()
            assertTrue(message, message.startsWith("With a score this low, you probably got lost in the song. It doesn't mean you forgot the notes: the click doesn't wait.\nThat's enough of this song for today."))
            assertFalse("no drill of notes that were never reached", ShadowDialog.getLatestDialog().findViewById<View>(R.id.practiceSummaryTrickyGroup).isVisible)
            assertEquals("Next: the jam", view(R.id.practiceSummaryNextButton).text)
            assertEquals("Try again", view(R.id.practiceSummaryTryAgainButton).text)
            saveScreenshot(ShadowDialog.getLatestDialog().findViewById(R.id.practiceSummaryRoot), "enough_lost")
            view(R.id.practiceSummaryNextButton).performClick()
            assertEquals(jam, shadowOf(activity).nextStartedActivity.component!!.className)
        }
    }

    @Test
    fun aLostRunBeforeMemorizingLeadsToThePhrases() {
        save(known = emptySet())
        play(hits = 4) { activity, view ->
            assertEquals("Memorize it", view(R.id.practiceSummaryNextButton).text)
            view(R.id.practiceSummaryNextButton).performClick()
            assertEquals(memorizing, shadowOf(activity).nextStartedActivity.component!!.className)
        }
    }

    @Test
    fun aSongKnownIsTriedSlowerAndThenItIsEnough() {
        save(known = everything)
        play(hits = 4) { _, view ->
            assertTrue(view(R.id.practiceSummaryMessageTextView).text.contains("The next try is slower."))
            assertEquals("Try again", view(R.id.practiceSummaryNextButton).text)
        }
        play(hits = 4) { _, view ->
            assertTrue(view(R.id.practiceSummaryMessageTextView).text.contains("That's enough of this song for today."))
            assertEquals("Next: the jam", view(R.id.practiceSummaryNextButton).text)
        }
    }

    @Test
    fun aHardTimeDoesNotHideMemorizing() {
        save(known = setOf(0, 2), roughRuns = 3)
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentToShow(application, title)).use { scenario ->
            scenario.onActivity { assertTrue(it.shows(R.id.practiceMemorizeButton)) }
        }
    }

    @Test
    fun withoutTheTabTheScreenSaysWhereTheSongIs() {
        save(known = everything)
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentToShow(application, title)).use { scenario ->
            scenario.onActivity { activity ->
                val song = container.allExercises().first { it.title == title }
                assertEquals("Starts on E string, fret 3", activity.text(R.id.practiceCurrentNoteTextView))
                activity.onProgress(song, PracticeProgress(7, 25, 2, 5, PitchReading.SILENT, playheadPosition = 6.5))
                assertEquals("Phrase 2 of 4", activity.text(R.id.practiceCurrentNoteTextView))
                assertEquals("Next phrase starts on E string, fret 3", activity.text(R.id.practicePluckTextView))
                shadowOf(Looper.getMainLooper()).idle()
                saveScreenshot(activity.window.decorView, "place_without_tab")
                activity.onProgress(song, PracticeProgress(22, 25, 2, 20, PitchReading.SILENT, playheadPosition = 21.5))
                assertEquals("Phrase 4 of 4", activity.text(R.id.practiceCurrentNoteTextView))
                assertFalse(activity.shows(R.id.practicePluckTextView))
            }
        }
    }

    @Test
    @Config(sdk = [35], qualifiers = "es-rMX-w360dp-h640dp-notnight-xhdpi", fontScale = 1.5f)
    fun everythingFitsASmallPhoneWithLargeText() {
        save(known = setOf(0, 2))
        recordMemorized()
        memorize { activity ->
            activity.findViewById<View>(R.id.memorizeStartButton).performClick()
            activity.showEnd()
            shadowOf(Looper.getMainLooper()).idle()
            saveScreenshot(activity.window.decorView, "enough_memorize_es_large")
        }
        play(hits = 4) { _, _ -> saveScreenshot(ShadowDialog.getLatestDialog().findViewById(R.id.practiceSummaryRoot), "enough_lost_es_large") }
    }
}
