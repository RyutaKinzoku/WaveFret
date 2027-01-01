package com.example.wavefret.screens

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.MainActivity
import com.example.wavefret.R
import com.example.wavefret.common.music.DailyTuningCheck
import com.example.wavefret.common.player.SoreHandsNote
import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.practice.neck.DailyNeckRound
import com.example.wavefret.practice.PitchReading
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.PracticeProgress
import com.example.wavefret.practice.daily.DailySet
import com.example.wavefret.practice.daily.DailyStep
import com.example.wavefret.practice.daily.Gig
import com.example.wavefret.practice.daily.GigActivity
import com.example.wavefret.practice.jam.JamActivity
import com.example.wavefret.practice.jam.JamRecap
import com.example.wavefret.practice.jam.TuneUp
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult
import com.example.wavefret.practice.showpiece.Setlist
import com.example.wavefret.practice.showpiece.Showpiece
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/** One button on Home leads through the day: warm up, something new, the jam, done. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class DailySetScreenTest {

    /** The note about sore hands is only said on the first day. */
    @Before
    fun afterTheFirstDay() {
        SoreHandsNote(ApplicationProvider.getApplicationContext()).isShownOn(0L)
    }

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val container = AppContainer(application)
    private val today = LocalDay.of(System.currentTimeMillis())

    private fun record(title: String, times: Int = 1, daysAgo: Int = 0, score: Int = 90) = repeat(times) {
        container.practiceResultsRepository.record(
            PracticeResult(title, PracticeMode.TEMPO, score, 9, 1, System.currentTimeMillis() - daysAgo * 86_400_000L)
        )
    }

    private fun onHome(check: (MainActivity) -> Unit) {
        ActivityScenario.launch(MainActivity::class.java).use { it.onActivity(check) }
    }

    private fun Activity.text(id: Int) = findViewById<TextView>(id).text.toString()

    private fun Activity.opened(): Intent? {
        shadowOf(Looper.getMainLooper()).idle()
        return shadowOf(this).nextStartedActivity
    }

    private val Intent.screen get() = component!!.className

    private fun PracticeActivity.finishRun(title: String, hits: Int, mode: PracticeMode) {
        val lesson = AppContainer(this).allExercises().first { it.title == title }
        onPracticeCompleted(lesson, mode, PracticeProgress(lesson.noteCount, lesson.noteCount, hits, lesson.noteCount - hits, PitchReading.SILENT))
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun onRiff(title: String, check: (PracticeActivity) -> Unit) {
        QuietMicrophone.allowIn(application)
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentToShow(application, title)).use { it.onActivity(check) }
    }

    private fun summary(id: Int) = ShadowDialog.getLatestDialog().findViewById<TextView>(id)

    @Before
    fun tuneAndPlayTheNotesFirst() = LocalDay.of(System.currentTimeMillis()).let { today ->
        DailyTuningCheck(application).markDone(today)
        DailyNeckRound(application).markDone(today)
    }

    @Test
    fun aNewPlayerStartsTheDayWithOneTap() = onHome { activity ->
        assertEquals("Play today", activity.text(R.id.homeDailyButton))
        assertEquals("About 10 minutes. First: Counting rests.", activity.text(R.id.homeDailyDetailTextView))
        saveScreenshot(activity.window.decorView, "home_daily_new_dark")
        activity.findViewById<View>(R.id.homeDailyButton).performClick()

        assertEquals(PracticeActivity::class.java.name, activity.opened()?.screen)
    }

    @Test
    fun theButtonGoesToTheFirstUnfinishedPart() {
        container.setlistRepository.save(Setlist().update(Showpiece("Jingle Bells", stepsDone = 1)))
        record("Jingle Bells (part)", times = 3)
        onHome { activity ->
            assertEquals("Keep going", activity.text(R.id.homeDailyButton))
            assertEquals("Streak safe today. Next: the jam.", activity.text(R.id.homeDailyDetailTextView))
            assertEquals("New, done", activity.findViewById<View>(R.id.homeNewStepButton).contentDescription)
            assertEquals("Jam, to do", activity.findViewById<View>(R.id.homeJamStepButton).contentDescription)
            saveScreenshot(activity.window.decorView, "home_daily_dark")
            activity.findViewById<View>(R.id.homeDailyButton).performClick()
            assertEquals(JamActivity::class.java.name, activity.opened()?.screen)
        }
    }

    @Test
    fun anyPartCanBePlayedFirst() = onHome { activity ->
        activity.findViewById<View>(R.id.homeJamStepButton).performClick()

        assertEquals(JamActivity::class.java.name, activity.opened()?.screen)
    }

    @Test
    fun aFinishedDaySaysSoAndLeavesTheBandToPlayWith() {
        record("Jingle Bells (part)", times = 3)
        record(DailySet.JAM_TITLE)
        onHome { activity ->
            assertEquals("Start the band", activity.text(R.id.homeDailyButton))
            assertEquals("Full day done. See you tomorrow.", activity.text(R.id.homeDailyDetailTextView))
            saveScreenshot(activity.window.decorView, "home_daily_done_dark")
        }
    }

    @Test
    fun aMissedDayIsForgivenOutLoud() {
        listOf(2, 3, 4).forEach { record("Open strings", daysAgo = it) }

        onHome { assertEquals("You missed a day, and that's fine. Play today to keep your 3-day streak.", it.text(R.id.homeGreetingTextView)) }
    }

    @Test
    fun comingBackIsGreetedWithTheDaysPlayed() {
        listOf(9, 10).forEach { record("Open strings", daysAgo = it) }

        onHome { assertEquals("Play today to start a new streak. Your 2 days played still count.", it.text(R.id.homeGreetingTextView)) }
        onHome {
            assertEquals("the number that is never lost, not a zero", "2", it.text(R.id.homeStreakValueTextView))
            assertEquals("Days played", it.text(R.id.homeStreakLabelTextView))
        }
    }

    @Test
    fun theDayTheStreakWouldEndIsSaidOnHome() {
        listOf(1, 3, 4).forEach { record("Open strings", daysAgo = it) }

        onHome { assertEquals("Play today to keep your 3-day streak.", it.text(R.id.homeGreetingTextView)) }
    }

    @Test
    fun theWarmUpEndsByNamingWhatIsNext() {
        container.setlistRepository.save(Setlist(listOf(Showpiece("Jingle Bells", stepsDone = 4, daysFromMemory = 3, lastDayFromMemory = today - 9), Showpiece("Ode to Joy"))))
        container.gigRepository.save(Gig("Party", today + 40, today, listOf("Ode to Joy")))
        onRiff("Jingle Bells") { activity ->
            activity.finishRun("Jingle Bells", hits = 11, PracticeMode.TEMPO)

            assertEquals("Today counts for your streak. You can stop here, or go on: the new part is where you improve.", summary(R.id.practiceSummaryDailyTextView).text)
            assertEquals("Next: Ode to Joy", summary(R.id.practiceSummaryNextButton).text)
            saveScreenshot(ShadowDialog.getLatestDialog().window!!.decorView, "daily_warm_up_done_dark")
            summary(R.id.practiceSummaryNextButton).performClick()
            assertEquals("Ode to Joy", activity.opened()?.getStringExtra("com.example.wavefret.practice.EXERCISE_TITLE"))
            assertTrue(activity.isFinishing)
        }
    }

    /** Riffs learned before 0.35 were saved without the days they were played from memory. */
    @Test
    fun aRiffOwnedSinceBeforeDaysWereCountedIsOnlyAWarmUp() {
        container.setlistRepository.save(Setlist(listOf(Showpiece("Jingle Bells", stepsDone = 4), Showpiece("Ode to Joy"))))
        container.gigRepository.save(Gig("Party", today + 40, today, listOf("Ode to Joy")))
        onRiff("Jingle Bells") { activity ->
            activity.finishRun("Jingle Bells", hits = 11, PracticeMode.TEMPO)

            assertEquals("Today counts for your streak. You can stop here, or go on: the new part is where you improve.", summary(R.id.practiceSummaryDailyTextView).text)
            assertEquals("Next: Ode to Joy", summary(R.id.practiceSummaryNextButton).text)
        }
    }

    @Test
    fun aSongForTheDateIsLearnedFromTheDayButtonWithNothingElseSetUp() {
        container.gigRepository.save(Gig("Party", today + 40, today, listOf("Celebration waltz")))
        QuietMicrophone.allowIn(application)
        val day = container.dailySet()
        val intent = com.example.wavefret.practice.daily.DailyTexts.intentFor(application, day, com.example.wavefret.practice.daily.DailyPart.NEW)
        ActivityScenario.launch<PracticeActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                val notes = container.allExercises().first { it.title == "Celebration waltz" }.noteCount
                activity.finishRun("Celebration waltz", hits = notes, PracticeMode.WAIT)
            }
        }
        assertEquals(1, container.setlistRepository.load().pieceNamed("Celebration waltz")?.stepsDone)
    }

    @Test
    fun thePluckThatGoesAgainGoesOnInstead() {
        container.setlistRepository.save(Setlist(listOf(Showpiece("Jingle Bells", stepsDone = 1, goodRuns = 1))))
        record("Jingle Bells (part)", times = 2)
        onRiff("Jingle Bells") { activity ->
            activity.finishRun("Jingle Bells", hits = 11, PracticeMode.TEMPO)
            assertEquals("Next: the jam", summary(R.id.practiceSummaryNextButton).text)
            assertEquals("Pluck your open E to go on", summary(R.id.practiceSummaryPluckTextView).text)
            activity.onPluck(TuneUp.Ready)

            assertEquals(JamActivity::class.java.name, activity.opened()?.screen)
        }
    }

    @Test
    fun eightTriesEndTheNewPartEvenWithATrickyBit() {
        container.setlistRepository.save(Setlist(listOf(Showpiece("Ode to Joy", stepsDone = 1))))
        record("Ode to Joy (part)", times = 7, score = 30)
        onRiff("Ode to Joy") { activity ->
            activity.finishRun("Ode to Joy", hits = 10, PracticeMode.TEMPO)

            assertEquals("That's enough new for one day. Sleep does the rest.", summary(R.id.practiceSummaryDailyTextView).text)
            assertFalse(ShadowDialog.getLatestDialog().findViewById<View>(R.id.practiceSummaryTrickyGroup).isVisible)
        }
    }

    @Test
    fun aRunInTheMiddleOfAPartKeepsItsOwnCard() {
        container.setlistRepository.save(Setlist(listOf(Showpiece("Jingle Bells"))))
        onRiff("Jingle Bells") { activity ->
            activity.finishRun("Jingle Bells", hits = 11, PracticeMode.WAIT)

            assertEquals(activity.getString(R.string.show_next_step), summary(R.id.practiceSummaryNextButton).text)
            assertEquals("Today counts for your streak. You can stop here, or go on: the new part is where you improve.", summary(R.id.practiceSummaryDailyTextView).text)
        }
        onRiff("Jingle Bells") { activity ->
            activity.finishRun("Jingle Bells", hits = 11, PracticeMode.TEMPO)

            assertFalse(summary(R.id.practiceSummaryDailyTextView).isVisible)
        }
    }

    private val goodSet = JamRecap(80, 12, false, 8, 20, emptyList(), 1.0, 1.2, isAbandoned = false)

    private fun JamActivity.stepAfterJam(): DailyStep {
        val before = AppContainer(this).dailySet()
        record(DailySet.JAM_TITLE)
        return DailyStep(before, AppContainer(this).dailySet())
    }

    @Test
    fun theJamThatEndsTheDayOffersNothingMore() {
        container.gigRepository.save(Gig("Party", today + 41, today, listOf("Jingle Bells")))
        record("Jingle Bells (part)", times = 3)
        ActivityScenario.launch(JamActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.showRecap(goodSet, setsPlayed = 5, activity.stepAfterJam())

                assertEquals("That's today done. 41 days until Party.", activity.text(R.id.jamRecapDailyTextView))
                assertEquals("Done for today", activity.text(R.id.jamRecapAgainButton))
                assertFalse(activity.findViewById<View>(R.id.jamRecapHintTextView).isVisible)
                assertFalse(activity.findViewById<View>(R.id.jamRecapDoneButton).isVisible)
                shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(500))
                saveScreenshot(activity.window.decorView, "daily_done_dark")
                activity.onTuneUp(TuneUp.Ready)
                assertTrue("an open E doesn't start another set", activity.findViewById<View>(R.id.jamRecapGroup).isVisible)
                activity.findViewById<View>(R.id.jamRecapAgainButton).performClick()
                assertTrue(activity.isFinishing)
            }
        }
    }

    /** Songs that can be played for someone are the proof that the days add up. */
    @Test
    fun theDayEndsByCountingTheRiffsKnownFromMemory() {
        val known = listOf("Habanera", "Ode to Joy").map { Showpiece(it, stepsDone = 4, daysFromMemory = 3, lastDayFromMemory = today) }
        container.setlistRepository.save(Setlist(known + Showpiece("Jingle Bells", stepsDone = 1)))
        record("Jingle Bells (part)", times = 3)
        ActivityScenario.launch(JamActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.showRecap(goodSet, setsPlayed = 5, activity.stepAfterJam())

                assertEquals("That's today done. See you tomorrow.\nYou can play 2 riffs from memory.", activity.text(R.id.jamRecapDailyTextView))
            }
        }
    }

    @Test
    fun theCountAlsoEndsADayThatEndsWithARiff() {
        container.setlistRepository.save(Setlist(listOf(Showpiece("Ode to Joy", stepsDone = 4), Showpiece("Jingle Bells", stepsDone = 1, goodRuns = 1))))
        record("Jingle Bells (part)", times = 2)
        record(DailySet.JAM_TITLE)
        onRiff("Jingle Bells") { activity ->
            activity.finishRun("Jingle Bells", hits = 11, PracticeMode.TEMPO)

            assertEquals("That's today done. See you tomorrow.\nYou can play 1 riff from memory.", summary(R.id.practiceSummaryDailyTextView).text)
        }
    }

    @Test
    fun aJamPlayedFirstLeadsToTheRest() {
        ActivityScenario.launch(JamActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.showRecap(goodSet, setsPlayed = 5, activity.stepAfterJam())
                assertEquals("Next: Counting rests", activity.text(R.id.jamRecapAgainButton))
                activity.findViewById<View>(R.id.jamRecapAgainButton).performClick()

                assertEquals(PracticeActivity::class.java.name, activity.opened()?.screen)
            }
        }
    }

    @Test
    fun aDateCountsDownOnHome() {
        container.setlistRepository.save(Setlist(listOf(Showpiece("Ode to Joy", stepsDone = 4, daysFromMemory = 3, lastDayFromMemory = today - 9))))
        container.gigRepository.save(Gig("Party", today + 40, today, listOf("Ode to Joy", "Celebration waltz")))
        onHome { activity ->
            assertEquals("Party: 40 days left", activity.text(R.id.homeGigTitleTextView))
            assertEquals("1 of 2 songs ready from memory", activity.text(R.id.homeGigDetailTextView))
            assertEquals("Continue Celebration waltz", activity.text(R.id.homeRiffButton))
            saveScreenshot(activity.window.decorView, "home_gig_dark")
            activity.findViewById<View>(R.id.homeGigCard).performClick()
            assertEquals(GigActivity::class.java.name, activity.opened()?.screen)
        }
        container.gigRepository.save(Gig("Party", today, today - 40, listOf("Ode to Joy")))
        onHome { assertEquals("Today: Party", it.text(R.id.homeGigTitleTextView)) }
        container.gigRepository.save(Gig("Party", today - 1, today - 40, listOf("Ode to Joy")))
        onHome { assertEquals("Play for someone", it.text(R.id.homeGigTitleTextView)) }
    }

    /** The bar on Home is every song together; the date's own screen says which one needs work. */
    @Test
    fun aDateShowsHowFarItsSongsAre() {
        container.setlistRepository.save(Setlist(listOf(Showpiece("Ode to Joy", stepsDone = 4, daysFromMemory = 3, lastDayFromMemory = today - 9))))
        container.gigRepository.save(Gig("Party", today + 40, today, listOf("Ode to Joy", "Celebration waltz")))
        onHome { activity ->
            assertEquals(50, activity.findViewById<LinearProgressIndicator>(R.id.percentBarIndicator).progress)
            assertEquals("50%", activity.text(R.id.percentBarTextView))
            assertTrue(activity.findViewById<View>(R.id.homeGigProgressRow).isVisible)
        }
        ActivityScenario.launch(GigActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val rows = activity.findViewById<ViewGroup>(R.id.gigSongsGroup).children.toList()
                assertEquals(listOf("Ode to Joy", "Celebration waltz"), rows.map { it.findViewById<TextView>(R.id.gigSongTitleTextView).text.toString() })
                assertEquals(listOf(100, 0), rows.map { it.findViewById<LinearProgressIndicator>(R.id.percentBarIndicator).progress })
                assertEquals("Ready from memory", rows[0].findViewById<TextView>(R.id.gigSongDetailTextView).text.toString())
                assertTrue(rows[1].findViewById<TextView>(R.id.gigSongDetailTextView).text.startsWith("Your daily practice starts it by "))
                saveScreenshot(activity.window.decorView, "gig_progress_dark")
            }
        }
    }

    /** What was played before the date was planned counts, and starting the song for the date doesn't take it back. */
    @Test
    fun aSongAlreadyPlayedForTheDateHasNotToStartAgain() {
        container.practiceResultsRepository.record(PracticeResult("Celebration waltz", PracticeMode.WAIT, 100, 9, 0, System.currentTimeMillis() - 86_400_000L))
        container.setlistRepository.save(Setlist(listOf(Showpiece("Ode to Joy"))))
        container.gigRepository.save(Gig("Party", today + 40, today, listOf("Celebration waltz")))
        var before = 0
        onHome { activity ->
            before = activity.findViewById<LinearProgressIndicator>(R.id.percentBarIndicator).progress
            assertTrue("$before", before > 0)
            assertEquals("Next: Celebration waltz, step 2 of 4", activity.text(R.id.homeSetlistDetailTextView))
        }
        ActivityScenario.launch(GigActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val row = activity.findViewById<ViewGroup>(R.id.gigSongsGroup).children.first()
                assertEquals("Step 2 of 4: slowly, in time", row.findViewById<TextView>(R.id.gigSongDetailTextView).text.toString())
            }
        }
        onHome { it.findViewById<View>(R.id.homeRiffButton).performClick() }
        assertEquals(1, container.setlistRepository.load().pieceNamed("Celebration waltz")?.stepsDone)
        onHome { assertEquals(before, it.findViewById<LinearProgressIndicator>(R.id.percentBarIndicator).progress) }
    }

    @Test
    fun aDateWithoutSongsYetHasNoBar() = onHome { assertFalse(it.findViewById<View>(R.id.homeGigProgressRow).isVisible) }

    /** The largest text on a small phone, in Spanish, with songs at different points. */
    @Test
    @Config(qualifiers = "es-w360dp-h640dp-notnight-xxhdpi")
    fun aDatesProgressFitsLargeTextInSpanish() {
        com.example.wavefret.common.appearance.AppearancePreferencesStore(application).textSize = com.example.wavefret.common.appearance.TextSize.entries.last()
        container.setlistRepository.save(Setlist(listOf(Showpiece("Happy Birthday", stepsDone = 3, memorizedPhrases = setOf(0, 2)))))
        container.gigRepository.save(Gig("Fiesta", today + 40, today, listOf("Happy Birthday", "Celebration waltz")))
        ActivityScenario.launch(GigActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val first = activity.findViewById<ViewGroup>(R.id.gigSongsGroup).children.first()
                assertEquals("Paso 4 de 4: de memoria", first.findViewById<TextView>(R.id.gigSongDetailTextView).text.toString())
                saveScreenshot(activity.window.decorView, "gig_progress_es_large")
            }
        }
        onHome { saveScreenshot(it.window.decorView, "home_gig_progress_es_large") }
    }

    @Test
    fun aDateIsPlannedWithANameADayAndSongs() {
        ActivityScenario.launch(GigActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertFalse(activity.findViewById<View>(R.id.gigSaveButton).isEnabled)
                activity.findViewById<EditText>(R.id.gigNameEditText).setText("Party")
                activity.chooseDay(today + 20)
                activity.chooseSongs(listOf("Happy Birthday", "Las Mañanitas"))
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertTrue(activity.findViewById<MaterialButton>(R.id.gigSaveButton).isEnabled)
                saveScreenshot(activity.window.decorView, "gig_dark")
                activity.findViewById<View>(R.id.gigSaveButton).performClick()
                assertTrue(activity.isFinishing)
            }
        }
        assertEquals(Gig("Party", today + 20, today, listOf("Happy Birthday", "Las Mañanitas")), container.gigRepository.load())
    }

    @Test
    fun changingADateKeepsWhenItWasPlannedAndItCanBeRemoved() {
        container.gigRepository.save(Gig("Party", today + 20, today - 5, listOf("Happy Birthday")))
        ActivityScenario.launch(GigActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.chooseDay(today + 25)
                activity.findViewById<View>(R.id.gigSaveButton).performClick()
            }
        }
        assertEquals(Gig("Party", today + 25, today - 5, listOf("Happy Birthday")), container.gigRepository.load())
        ActivityScenario.launch(GigActivity::class.java).use { scenario ->
            scenario.onActivity { it.findViewById<View>(R.id.gigRemoveButton).performClick() }
        }
        assertNull(container.gigRepository.load())
    }

    @Test
    @Config(qualifiers = "es-rMX-w360dp-h640dp-notnight-xhdpi")
    fun itFitsASmallPhoneWithLargeSpanishText() {
        com.example.wavefret.common.appearance.AppearancePreferencesStore(application).textSize = com.example.wavefret.common.appearance.TextSize.entries.last()
        container.gigRepository.save(Gig("Fiesta", today + 40, today, listOf("Happy Birthday", "Las Mañanitas")))
        record("Open strings")
        onHome { saveScreenshot(it.window.decorView, "home_daily_es_large") }
        ActivityScenario.launch(GigActivity::class.java).use { it.onActivity { activity -> saveScreenshot(activity.window.decorView, "gig_es_large") } }
        ActivityScenario.launch(JamActivity::class.java).use {
            it.onActivity { activity ->
                activity.showRecap(goodSet, setsPlayed = 5, activity.stepAfterJam())
                shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(500))
                saveScreenshot(activity.window.decorView, "daily_recap_es_large")
            }
        }
    }
}
