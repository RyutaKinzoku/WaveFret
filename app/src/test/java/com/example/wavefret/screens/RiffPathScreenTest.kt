package com.example.wavefret.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.MainActivity
import com.example.wavefret.R
import com.example.wavefret.common.appearance.AppearancePreferencesStore
import com.example.wavefret.common.appearance.TextSize
import com.example.wavefret.common.audio.OutputRoute
import com.example.wavefret.common.music.DailyTuningCheck
import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.practice.ClickDelay
import com.example.wavefret.practice.ClickDelayStore
import com.example.wavefret.practice.PitchReading
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.PracticeDisplayFormatter
import com.example.wavefret.practice.PracticeProgress
import com.example.wavefret.practice.PracticeSpeed
import com.example.wavefret.practice.TabStaffView
import com.example.wavefret.practice.jam.TuneUp
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult
import com.example.wavefret.practice.showpiece.Setlist
import com.example.wavefret.practice.showpiece.SetlistActivity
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

/** From the home screen to a riff learned, in as few taps as docs/product/getting-playing allows. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class RiffPathScreenTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val setlistRepository = AppContainer(application).setlistRepository

    private fun onHome(check: (MainActivity) -> Unit) {
        ActivityScenario.launch(MainActivity::class.java).use { it.onActivity(check) }
    }

    private fun onRiff(title: String, check: (PracticeActivity) -> Unit) {
        QuietMicrophone.allowIn(application)
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentToShow(application, title)).use { it.onActivity(check) }
    }

    private fun PracticeActivity.finishRun(hits: Int, mode: PracticeMode) {
        val riff = AppContainer(this).allExercises().first { it.title == "Jingle Bells" }
        onPracticeCompleted(riff, mode, PracticeProgress(riff.noteCount, riff.noteCount, hits, riff.noteCount - hits, PitchReading.SILENT))
        shadowOf(Looper.getMainLooper()).idle()
    }

    private val PracticeActivity.isRunning get() = findViewById<TextView>(R.id.practiceStartButton).text == getString(R.string.practice_stop)

    @Before
    fun tuneFirst() = DailyTuningCheck(application).markDone(LocalDay.of(System.currentTimeMillis()))

    @Test
    fun aNewPlayerIsOneTapFromTheFirstRiff() = onHome { activity ->
        saveScreenshot(activity.window.decorView, "home_first_riff_dark")
        activity.findViewById<View>(R.id.homeRiffButton).performClick()

        val opened = shadowOf(activity).nextStartedActivity
        assertEquals(PracticeActivity::class.java.name, opened.component!!.className)
        assertEquals("Shave and a Haircut", setlistRepository.load().next!!.title)
    }

    @Test
    fun theNextRiffAndTheWholeListAreBothOneTapAway() {
        setlistRepository.save(Setlist().update(Showpiece("Jingle Bells", stepsDone = 1)))
        onHome { activity ->
            assertEquals(activity.getString(R.string.home_riff_continue, "Jingle Bells"), activity.findViewById<TextView>(R.id.homeRiffButton).text)
            saveScreenshot(activity.window.decorView, "home_next_riff_dark")
            activity.findViewById<View>(R.id.homeSetlistButton).performClick()
            assertEquals(SetlistActivity::class.java.name, shadowOf(activity).nextStartedActivity.component!!.className)
        }
    }

    @Test
    fun aRiffWithoutItsTabIsLeftToTheList() {
        setlistRepository.save(Setlist().add("Lantern Street"))
        onHome { activity -> assertFalse(activity.findViewById<View>(R.id.homeRiffButton).isVisible) }
    }

    /** A song on the list from before, or whose lesson was deleted, can still be looked up by its name. */
    @Test
    fun aSavedSongTheAppDoesNotKnowIsStillLookedUpByItsName() {
        setlistRepository.save(Setlist().add("Lantern Street"))
        ActivityScenario.launch(SetlistActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.findTab(setlistRepository.load().pieces.single().title)
                val extras = shadowOf(activity).nextStartedActivity.extras!!
                @Suppress("DEPRECATION")
                assertEquals(setOf<Any?>("Lantern Street"), extras.keySet().map { extras.get(it) }.toSet())
            }
        }
    }

    @Test
    fun goingToTheNextStepStartsIt() {
        setlistRepository.save(Setlist().add("Jingle Bells"))
        onRiff("Jingle Bells") { activity ->
            activity.finishRun(hits = 11, PracticeMode.WAIT)
            assertFalse(activity.isRunning)
            ShadowDialog.getLatestDialog().findViewById<View>(R.id.practiceSummaryNextButton).performClick()

            assertTrue(activity.isRunning)
            assertEquals(activity.getString(R.string.practice_feedback_count_in, 8), activity.findViewById<TextView>(R.id.practiceFeedbackTextView).text)
            saveScreenshot(activity.window.decorView, "riff_count_dark")
        }
    }

    @Test
    fun pluckingTheOpenEStartsARunAndTriesAgain() {
        setlistRepository.save(Setlist().update(Showpiece("Jingle Bells", stepsDone = 1)))
        onRiff("Jingle Bells") { activity ->
            assertEquals(activity.getString(R.string.show_feedback_pluck), activity.findViewById<TextView>(R.id.practiceFeedbackTextView).text)
            saveScreenshot(activity.window.decorView, "riff_pluck_dark")
            activity.onPluck(TuneUp.Ready)
            assertTrue(activity.isRunning)

            activity.finishRun(hits = 3, PracticeMode.TEMPO)
            val summary = ShadowDialog.getLatestDialog()
            assertTrue(summary.findViewById<View>(R.id.practiceSummaryPluckTextView).isVisible)
            saveScreenshot(summary.window!!.decorView, "riff_try_again_dark")
            activity.onPluck(TuneUp.Ready)
            shadowOf(Looper.getMainLooper()).idle()

            assertFalse(summary.isShowing)
            assertTrue(activity.isRunning)
        }
    }

    @Test
    fun anEOutOfTuneSaysSoInsteadOfStarting() = onRiff("Jingle Bells") { activity ->
        activity.onPluck(TuneUp.OutOfTune(isLow = true))

        assertFalse(activity.isRunning)
        assertEquals(activity.getString(R.string.jam_start_low), activity.findViewById<TextView>(R.id.practiceFeedbackTextView).text)
    }

    @Test
    fun aRiffJustLearnedIsNotStartedAgainByAStrayPluck() {
        setlistRepository.save(Setlist().update(Showpiece("Jingle Bells", stepsDone = 3, goodRuns = 2)))
        onRiff("Jingle Bells") { activity ->
            activity.finishRun(hits = 11, PracticeMode.TEMPO)
            assertFalse(ShadowDialog.getLatestDialog().findViewById<View>(R.id.practiceSummaryPluckTextView).isVisible)
            activity.onPluck(TuneUp.Ready)

            assertFalse(activity.isRunning)
        }
    }

    @Test
    fun aGoodRunSaysHowManyAreLeftAndThePluckPlaysTheNext() {
        setlistRepository.save(Setlist().update(Showpiece("Jingle Bells", stepsDone = 1)))
        onRiff("Jingle Bells") { activity ->
            activity.finishRun(hits = 11, PracticeMode.TEMPO)
            val summary = ShadowDialog.getLatestDialog()
            saveScreenshot(summary.window!!.decorView, "riff_good_run_dark")

            assertEquals(activity.getString(R.string.show_headline_good_run, 1, 3), summary.findViewById<TextView>(R.id.practiceSummaryRatingTextView).text)
            activity.onPluck(TuneUp.Ready)
            assertTrue(activity.isRunning)
        }
        assertEquals(1, setlistRepository.load().next!!.goodRuns)
    }

    @Test
    fun aRiffToPlayAgainTodayIsOnTheHomeScreen() {
        setlistRepository.save(Setlist().add("Lantern Street").update(Showpiece("Jingle Bells", stepsDone = 4, daysFromMemory = 1, lastDayFromMemory = 1)))
        onHome { activity ->
            saveScreenshot(activity.window.decorView, "home_due_dark")
            assertEquals(activity.getString(R.string.home_riff_again, "Jingle Bells"), activity.findViewById<TextView>(R.id.homeRiffButton).text)
        }
    }

    /** After months a riff can be gone. The app says so, and shows the way back to its notes. */
    @Test
    fun aForgottenRiffIsNotPraisedAndLeadsBackToItsNotes() {
        setlistRepository.save(Setlist().update(Showpiece("Jingle Bells", stepsDone = 4, daysFromMemory = 3, lastDayFromMemory = 1)))
        onRiff("Jingle Bells") { activity ->
            activity.finishRun(hits = 3, PracticeMode.TEMPO)
            assertEquals(activity.getString(R.string.show_headline_forgotten), textOf(R.id.practiceSummaryRatingTextView))

            activity.finishRun(hits = 3, PracticeMode.TEMPO)
            assertEquals(activity.getString(R.string.memorize_open), textOf(R.id.practiceSummaryNextButton))
            saveScreenshot(ShadowDialog.getLatestDialog().window!!.decorView, "riff_forgotten_dark")
        }
        assertTrue("nothing is taken away", setlistRepository.load().ready.isNotEmpty())
    }

    /** Late by the same amount on every note is the phone, not the player. */
    @Test
    fun aSteadilyLateRunTeachesTheAppThePhonesDelay() = onRiff("Jingle Bells") { activity ->
        val riff = AppContainer(activity).allExercises().first { it.title == "Jingle Bells" }
        val late = PracticeProgress(riff.noteCount, riff.noteCount, 11, 0, PitchReading.SILENT, hitOffsetsMillis = (0 until 11).associateWith { 100L })
        activity.onPracticeCompleted(riff, PracticeMode.TEMPO, late)

        assertEquals(ClickDelay.STARTING_MILLIS + 100, ClickDelayStore(activity).load(OutputRoute.SPEAKER))
    }

    @Test
    fun aRiffYouAlreadyOwnCanBePlayedAgainByPlucking() {
        setlistRepository.save(Setlist().update(Showpiece("Jingle Bells", stepsDone = 4)))
        onRiff("Jingle Bells") { activity ->
            activity.finishRun(hits = 5, PracticeMode.TEMPO)
            val summary = ShadowDialog.getLatestDialog()
            assertTrue(summary.findViewById<View>(R.id.practiceSummaryPluckTextView).isVisible)
            saveScreenshot(summary.window!!.decorView, "riff_owned_again_dark")
            activity.onPluck(TuneUp.Ready)

            assertTrue(activity.isRunning)
        }
    }

    @Test
    fun startingWhileTheRiffIsPlayedToYouShowsTheCount() {
        setlistRepository.save(Setlist().update(Showpiece("Jingle Bells", stepsDone = 1)))
        onRiff("Jingle Bells") { activity ->
            activity.findViewById<View>(R.id.practiceHearButton).performClick()
            activity.findViewById<View>(R.id.practiceStartButton).performClick()
            shadowOf(Looper.getMainLooper()).idle()

            assertTrue(activity.isRunning)
            assertEquals(activity.getString(R.string.practice_feedback_count_in, 8), activity.findViewById<TextView>(R.id.practiceFeedbackTextView).text)
        }
    }

    /** With both hands on the bass nobody can scroll to the string they have to pluck. */
    private fun checkTheTabFitsWhilePlaying(screenshotName: String) {
        setlistRepository.save(Setlist().update(Showpiece("Jingle Bells", stepsDone = 1)))
        AppearancePreferencesStore(application).textSize = TextSize.entries.last()
        onRiff("Jingle Bells") { activity ->
            assertTrue(activity.findViewById<View>(R.id.practiceHearButton).isShown)
            activity.findViewById<View>(R.id.practiceStartButton).performClick()
            shadowOf(Looper.getMainLooper()).idle()
            saveScreenshot(activity.window.decorView, screenshotName)

            val tab = activity.findViewById<View>(R.id.practiceTabStaffView)
            val visible = Rect()
            assertTrue(tab.getGlobalVisibleRect(visible))
            assertEquals("the whole tab shows", tab.height, visible.height())
            assertFalse(activity.findViewById<View>(R.id.practiceHearButton).isShown)

            activity.findViewById<View>(R.id.practiceStartButton).performClick()
            assertTrue("the choices come back", activity.findViewById<View>(R.id.practiceHearButton).isShown)
        }
    }

    @Test
    @Config(qualifiers = "es-rMX-w360dp-h740dp-notnight-xxhdpi")
    fun theWholeTabFitsWhilePlayingWithTheLargestText() = checkTheTabFitsWhilePlaying("riff_run_es_large")

    @Test
    @Config(qualifiers = "es-rMX-w360dp-h740dp-notnight-xxhdpi", fontScale = 1.5f)
    fun theWholeTabFitsWhenThePhonesTextIsLargeToo() = checkTheTabFitsWhilePlaying("riff_run_es_largest")

    @Test
    fun theStringsNamesStayReadableAsNotesPass() {
        onRiff("Jingle Bells") { activity ->
            val staff = activity.findViewById<TabStaffView>(R.id.practiceTabStaffView)
            val riff = AppContainer(activity).allExercises().first { it.title == "Jingle Bells" }

            /** The left edge of the staff, where the names are, with the riff scrolled to a position. */
            fun namesAt(position: Double): List<Int> {
                val progress = PracticeProgress(0, riff.noteCount, 0, 0, PitchReading.SILENT, playheadPosition = position)
                staff.render(riff, PracticeDisplayFormatter().format(riff, progress))
                val bitmap = Bitmap.createBitmap(staff.width, staff.height, Bitmap.Config.ARGB_8888)
                staff.draw(Canvas(bitmap))
                val namesWidth = (20 * activity.resources.displayMetrics.density).toInt()
                return IntArray(namesWidth * staff.height).also { bitmap.getPixels(it, 0, namesWidth, 0, 0, namesWidth, staff.height) }.toList()
            }
            val names = namesAt(-3.0)

            assertTrue("something is drawn there", names.any { it != 0 })
            assertEquals("a passing note doesn't cover it", names, namesAt(1.2))
        }
    }

    @Test
    fun aNewPlayerIsNotShownARowOfZeros() {
        onHome { activity ->
            assertFalse(activity.findViewById<View>(R.id.homeProgressGroup).isVisible)
        }
        setlistRepository.save(Setlist().update(Showpiece("Jingle Bells", stepsDone = 4)))
        onHome { activity -> assertTrue(activity.findViewById<View>(R.id.homeProgressGroup).isVisible) }
    }

    /** The staff may be drawn on a canvas wider than itself, such as the whole window's. */
    @Test
    fun theTabLooksTheSameOnAWiderCanvas() {
        onRiff("Jingle Bells") { activity ->
            val staff = activity.findViewById<TabStaffView>(R.id.practiceTabStaffView)

            fun drawnOn(canvasWidth: Int, canvasHeight: Int): List<Int> {
                val bitmap = Bitmap.createBitmap(canvasWidth, canvasHeight, Bitmap.Config.ARGB_8888)
                staff.draw(Canvas(bitmap))
                return IntArray(staff.width * staff.height).also { bitmap.getPixels(it, 0, staff.width, 0, 0, staff.width, staff.height) }.toList()
            }

            assertTrue(drawnOn(staff.width, staff.height) == drawnOn(staff.width * 2, staff.height * 2))
        }
    }

    /** Early and late in turn, which average out to "on the beat". */
    private fun unevenRun(noteCount: Int) = PracticeProgress(
        noteCount, noteCount, noteCount, 0, PitchReading.SILENT,
        hitOffsetsMillis = (0 until noteCount).associateWith { listOf(-250L, 0L, 250L)[it % 3] }
    )

    private fun textOf(id: Int) = ShadowDialog.getLatestDialog().findViewById<TextView>(id).text.toString()

    @Test
    fun rightNotesWithUnevenTimingStayAtTheSameSpeedAndSayWhy() {
        setlistRepository.save(Setlist().update(Showpiece("Jingle Bells", stepsDone = 1)))
        onRiff("Jingle Bells") { activity ->
            val riff = AppContainer(activity).allExercises().first { it.title == "Jingle Bells" }
            activity.onPracticeCompleted(riff, PracticeMode.TEMPO, unevenRun(riff.noteCount))
            shadowOf(Looper.getMainLooper()).idle()
            saveScreenshot(ShadowDialog.getLatestDialog().window!!.decorView, "riff_uneven_dark")

            assertEquals(activity.getString(R.string.show_headline_uneven), textOf(R.id.practiceSummaryRatingTextView))
            assertEquals(activity.getString(R.string.show_play_again), textOf(R.id.practiceSummaryNextButton))
            val timing = textOf(R.id.practiceSummaryTimingTextView)
            assertTrue(timing, timing.contains(activity.getString(R.string.summary_timing_usual_mixed)))
            assertFalse(timing, timing.contains(activity.getString(R.string.summary_timing_usual_on_time)))
        }
        assertEquals(0, setlistRepository.load().next!!.goodRuns)
    }

    @Test
    fun aRunWithMissedNotesStaysAtTheSameSpeedAndSaysWhy() {
        setlistRepository.save(Setlist().update(Showpiece("Happy Birthday", stepsDone = 1)))
        onRiff("Happy Birthday") { activity ->
            val detailBefore = activity.findViewById<TextView>(R.id.practiceExerciseDetailTextView).text.toString()
            val riff = AppContainer(activity).allExercises().first { it.title == "Happy Birthday" }
            val missed = setOf(3, 9, 17)
            activity.onPracticeCompleted(riff, PracticeMode.TEMPO, PracticeProgress(
                riff.noteCount, riff.noteCount, riff.noteCount - missed.size, missed.size, PitchReading.SILENT,
                missedNoteIndices = missed, hitOffsetsMillis = (0 until riff.noteCount).minus(missed).associateWith { 0L }
            ))
            shadowOf(Looper.getMainLooper()).idle()
            saveScreenshot(ShadowDialog.getLatestDialog().window!!.decorView, "riff_missed_some_dark")

            assertEquals(activity.getString(R.string.show_headline_missed_some), textOf(R.id.practiceSummaryRatingTextView))
            assertEquals(activity.getString(R.string.show_play_again), textOf(R.id.practiceSummaryNextButton))
            assertEquals(detailBefore, activity.findViewById<TextView>(R.id.practiceExerciseDetailTextView).text.toString())
        }
        assertEquals(0, setlistRepository.load().next!!.goodRuns)
    }

    /** Plays a lesson at medium speed and leaves its card open. */
    private fun PracticeActivity.playLesson(offsetsMillis: List<Long> = listOf(0L), mode: PracticeMode = PracticeMode.TEMPO, missed: Set<Int> = emptySet(),
        speed: PracticeSpeed = PracticeSpeed.MEDIUM) {
        if (mode == PracticeMode.TEMPO) {
            findViewById<View>(R.id.practiceTempoModeButton).performClick()
            findViewById<View>(if (speed == PracticeSpeed.FULL) R.id.practiceFullSpeedButton else R.id.practiceMediumSpeedButton).performClick()
        }
        val lesson = AppContainer(this).allExercises().first { it.title == "E minor pentatonic" }
        val played = if (mode == PracticeMode.TEMPO) speed.applyTo(lesson) else lesson
        onPracticeCompleted(played, mode, unevenRun(lesson.noteCount).copy(
            hitCount = lesson.noteCount - missed.size, missCount = missed.size, missedNoteIndices = missed,
            hitOffsetsMillis = (0 until lesson.noteCount).minus(missed).associateWith { offsetsMillis[it % offsetsMillis.size] }
        ))
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun onLesson(check: (PracticeActivity) -> Unit) {
        val application = ApplicationProvider.getApplicationContext<android.app.Application>()
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentFor(application, "E minor pentatonic")).use { it.onActivity(check) }
    }

    @Test
    fun aLessonWithUnevenTimingIsOfferedSlower() = onLesson { activity ->
        activity.playLesson(offsetsMillis = listOf(-400L, 0L, 400L))
        saveScreenshot(ShadowDialog.getLatestDialog().window!!.decorView, "lesson_uneven_dark")

        assertEquals(activity.getString(R.string.show_headline_uneven), textOf(R.id.practiceSummaryRatingTextView))
        assertEquals("Try it at 35 BPM", textOf(R.id.practiceSummaryNextButton))
        assertFalse(AppContainer(activity).practiceResultsRepository.listResults().last().isSteady)
    }

    @Test
    fun theSecondRunAllRightIsEnoughForToday() = onLesson { activity ->
        activity.playLesson()
        assertEquals(activity.getString(R.string.lesson_headline_all_right, 1, 3), textOf(R.id.practiceSummaryRatingTextView))
        assertEquals(activity.getString(R.string.show_play_again), textOf(R.id.practiceSummaryNextButton))
        ShadowDialog.getLatestDialog().dismiss()
        activity.playLesson()
        saveScreenshot(ShadowDialog.getLatestDialog().window!!.decorView, "lesson_enough_dark")

        assertEquals(activity.getString(R.string.lesson_headline_all_right, 2, 3), textOf(R.id.practiceSummaryRatingTextView))
        assertTrue(textOf(R.id.practiceSummaryMessageTextView).contains(activity.getString(R.string.lesson_message_enough)))
        assertTrue(textOf(R.id.practiceSummaryNextButton), textOf(R.id.practiceSummaryNextButton).startsWith("Next: "))
    }

    @Test
    fun theThirdRunOnAnotherDayPassesTheLesson() = onLesson { activity ->
        val yesterday = System.currentTimeMillis() - 86_400_000L
        repeat(2) {
            AppContainer(activity).practiceResultsRepository.record(PracticeResult("E minor pentatonic", PracticeMode.TEMPO, 100, 16, 0, yesterday))
        }
        activity.playLesson()
        saveScreenshot(ShadowDialog.getLatestDialog().window!!.decorView, "lesson_passed_dark")

        assertEquals(activity.getString(R.string.lesson_headline_passed), textOf(R.id.practiceSummaryRatingTextView))
    }

    @Test
    fun theNotesAloneLeadToTheMetronome() = onLesson { activity ->
        activity.playLesson(mode = PracticeMode.WAIT)
        assertEquals(activity.getString(R.string.lesson_with_metronome), textOf(R.id.practiceSummaryNextButton))
        ShadowDialog.getLatestDialog().findViewById<View>(R.id.practiceSummaryNextButton).performClick()

        assertTrue(activity.findViewById<View>(R.id.practiceSpeedToggleGroup).isShown)
    }

    @Test
    fun masteringALessonStillShowsTheTrophy() = onLesson { activity ->
        activity.playLesson(speed = PracticeSpeed.FULL)
        val icon = ShadowDialog.getLatestDialog().findViewById<android.widget.ImageView>(R.id.practiceSummaryIconImageView)

        assertEquals(R.drawable.ic_trophy, shadowOf(icon.drawable).createdFromResId)
    }

    @Test
    fun enoughForTodayOffersNoMorePractice() = onLesson { activity ->
        val now = System.currentTimeMillis()
        repeat(3) {
            AppContainer(activity).practiceResultsRepository.record(PracticeResult("E minor pentatonic", PracticeMode.TEMPO, 70, 11, 5, now))
        }
        activity.playLesson(missed = setOf(4, 5, 6, 7))

        assertTrue(textOf(R.id.practiceSummaryMessageTextView).contains(activity.getString(R.string.lesson_message_enough)))
        assertFalse(ShadowDialog.getLatestDialog().findViewById<View>(R.id.practiceSummaryTrickyGroup).isVisible)
    }

    private fun recordOnEveryLesson(times: Int, misses: Int) = AppContainer(application).run {
        allExercises().forEach { lesson ->
            repeat(times) {
                practiceResultsRepository.record(PracticeResult(lesson.title, PracticeMode.TEMPO, 100, 16, misses, System.currentTimeMillis()))
            }
        }
    }

    @Test
    fun homeSaysWhenItIsEnoughForToday() {
        recordOnEveryLesson(times = 2, misses = 0)
        onHome { activity ->
            saveScreenshot(activity.window.decorView, "home_enough_dark")
            assertEquals(activity.getString(R.string.home_continue_label_enough), activity.findViewById<TextView>(R.id.homeContinueLabelTextView).text)
        }
    }

    private fun showLibraryRows(screenshotName: String) {
        val results = AppContainer(application).practiceResultsRepository
        results.record(PracticeResult("Open strings", PracticeMode.WAIT, 100, 16, 0, System.currentTimeMillis()))
        results.record(PracticeResult("E minor pentatonic", PracticeMode.TEMPO, 100, 16, 0, System.currentTimeMillis()))
        ActivityScenario.launch(com.example.wavefret.practice.SongLibraryActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val list = activity.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.songLibraryRecyclerView)
                list.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(20_000, View.MeasureSpec.AT_MOST))
                list.layout(0, 0, 1080, list.measuredHeight)
                saveScreenshot(list, screenshotName)
                val details = (0 until list.childCount).mapNotNull {
                    list.getChildAt(it).findViewById<TextView>(R.id.exercisePickerDetailTextView)?.text?.toString()
                }
                assertTrue("$details", details.any { it.endsWith(activity.getString(R.string.lesson_dots, 1, 3)) })
                assertTrue("$details", details.any { it.endsWith(activity.getString(R.string.lesson_played)) })
            }
        }
    }

    /** It has its trophy, but it still comes back until it is passed, so the list says how far it is. */
    @Test
    fun theLibraryShowsHowFarEachLessonIs() = showLibraryRows("library_dots_dark")

    @Test
    @Config(qualifiers = "es-w360dp-h740dp-night-xxhdpi")
    fun theLibraryShowsItInSpanishOnASmallPhone() = showLibraryRows("library_dots_es_dark")
}
