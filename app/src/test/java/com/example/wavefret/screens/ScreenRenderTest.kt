package com.example.wavefret.screens

import android.app.Activity
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.MainActivity
import com.example.wavefret.R
import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.eartraining.EarTrainingActivity
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.LessonEditorActivity
import com.example.wavefret.practice.LessonRhythm
import com.example.wavefret.AppContainer
import com.example.wavefret.practice.LessonMediaSource
import com.example.wavefret.practice.PitchReading
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.PracticeProgress
import com.example.wavefret.practice.PracticeSpeed
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.playalong.ListenActivity
import com.example.wavefret.practice.playalong.PlayAlongActivity
import com.example.wavefret.practice.TabNote
import com.example.wavefret.practice.SongLibraryActivity
import com.example.wavefret.practice.showpiece.Setlist
import com.example.wavefret.practice.showpiece.SetlistActivity
import com.example.wavefret.practice.showpiece.Showpiece
import com.example.wavefret.practice.showpiece.ShowpieceOutcome
import com.example.wavefret.practice.showpiece.ShowpieceResult
import com.example.wavefret.practice.showpiece.ShowpieceSummary
import com.example.wavefret.practice.songsearch.SongFinderActivity
import com.example.wavefret.recording.RecorderActivity
import com.example.wavefret.settings.SettingsActivity
import com.example.wavefret.tuner.TunerActivity
import com.google.android.material.button.MaterialButtonToggleGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog
import java.io.File

/**
 * Launches every screen under Robolectric with real (native) graphics: each
 * must inflate with the app theme without crashing, show its primary action,
 * and is rendered to `app/build/screenshots/` in light and dark for review.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenRenderTest {

    @Test
    fun homeShowsThePracticeActionInLightTheme() = renderAndCheck(MainActivity::class.java, "home_light", R.id.homePracticeButton)

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun homeShowsThePracticeActionInDarkTheme() = renderAndCheck(MainActivity::class.java, "home_dark", R.id.homePracticeButton)

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun homeOffersEarTraining() = renderAndCheck(MainActivity::class.java, "home_ear_training_dark", R.id.homeEarTrainingCard)

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun earTrainingOffersNoteNamesToChooseFrom() {
        ActivityScenario.launch(EarTrainingActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val choices = activity.findViewById<ViewGroup>(R.id.earTrainingChoiceGroup)
                assertEquals(3, choices.childCount)
                assertTrue(activity.findViewById<View>(R.id.earTrainingPlayButton).isShown)
                saveScreenshot(activity.window.decorView, "ear_training_dark")
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun playItBackModeAsksForTheNoteOnTheBassInsteadOfItsName() {
        ActivityScenario.launch(EarTrainingActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<View>(R.id.earTrainingPlayBackModeButton).performClick()
                shadowOf(Looper.getMainLooper()).idle()
                assertTrue(activity.findViewById<View>(R.id.earTrainingShowMeButton).isShown)
                assertFalse(activity.findViewById<View>(R.id.earTrainingChoiceGroup).isShown)
                saveScreenshot(activity.window.decorView, "ear_training_play_back_dark")
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun recorderShowsTheRecordButton() = renderAndCheck(RecorderActivity::class.java, "recorder_dark", R.id.recorderToggleButton)

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun recorderListsAudioAndVideoTakesWithShareButtons() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val storageFolder = context.getExternalFilesDir(null) ?: context.filesDir
        File(storageFolder, "recordings").apply { mkdirs() }.let { recordingsFolder ->
            File(recordingsFolder, "recording_1.m4a").writeBytes(byteArrayOf(0))
            File(recordingsFolder, "recording_2.mp4").writeBytes(byteArrayOf(0))
        }
        renderAndCheck(RecorderActivity::class.java, "recorder_takes_dark", R.id.recorderTakesRecyclerView)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun tunerShowsTheGauge() = renderAndCheck(TunerActivity::class.java, "tuner_dark", R.id.tunerGaugeView)

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun practiceShowsTheStartButton() = renderAndCheck(PracticeActivity::class.java, "practice_dark", R.id.practiceStartButton)

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun songLibraryShowsTheAddSongButton() =
        renderAndCheck(SongLibraryActivity::class.java, "library_dark", R.id.songLibraryAddSongButton)

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun theLibraryListsTheSongsToLearnAfterTheLessons() {
        ActivityScenario.launch(SongLibraryActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<View>(R.id.songLibraryToLearnChip).performClick()
                val songList = activity.findViewById<RecyclerView>(R.id.songLibraryRecyclerView)
                songList.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(20_000, View.MeasureSpec.AT_MOST))
                songList.layout(0, 0, 1080, songList.measuredHeight)
                val shownTexts = (0 until songList.childCount).flatMap { index -> textsIn(songList.getChildAt(index)) }
                assertTrue("Stand By Me" in shownTexts)
                assertTrue(activity.getString(R.string.song_library_find_tab_badge) in shownTexts)
                saveScreenshot(activity.window.decorView, "library_to_learn_dark")
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun songsToLearnListTheSongPathStageByStage() {
        ActivityScenario.launch(SongLibraryActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<View>(R.id.songLibraryAddSongButton).performClick()
                ShadowDialog.getLatestDialog().findViewById<View>(R.id.addSongToLearnOption).performClick()
                shadowOf(Looper.getMainLooper()).idle()
                val songsSheet = ShadowDialog.getLatestDialog()
                val songList = songsSheet.findViewById<ViewGroup>(R.id.songsToLearnList)
                val shownTexts = (0 until songList.childCount).flatMap { index -> textsIn(songList.getChildAt(index)) }
                assertTrue(activity.getString(R.string.songs_to_learn_stage_foundations) in shownTexts)
                assertTrue("Stand By Me" in shownTexts)
                assertTrue("Death by Glamour" in shownTexts)
                saveScreenshot(songsSheet.window!!.decorView, "songs_to_learn_dark")
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun lessonEditorShowsRestsBetweenNotes() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val draft = Exercise(
            title = "Groove with rests",
            tuning = BassTunings.STANDARD,
            tempoBpm = 90,
            notes = listOf(TabNote(0, 0), TabNote(0, 0), TabNote(1, 2), TabNote(1, 0), TabNote(0, 3)),
            rhythm = LessonRhythm(
                noteBeats = listOf(0.5, 0.5, 1.0, 0.25, 1.0),
                restBeatsBefore = listOf(0.0, 0.5, 1.0, 0.5, 0.25),
                restBeatsAtEnd = 4.0
            )
        )
        ActivityScenario.launch<LessonEditorActivity>(LessonEditorActivity.intentFor(context, draft, originalTitle = null)).use { scenario ->
            scenario.onActivity { activity ->
                saveScreenshot(activity.window.decorView, "lesson_editor_rests_dark")
                assertTrue(activity.findViewById<View>(R.id.lessonEditorSaveButton).isShown)
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun playSomethingShowsWhatThePlayerCanPlayAndWhatIsNext() {
        ActivityScenario.launch(SetlistActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertTrue("Shave and a Haircut" in textsIn(activity.window.decorView as ViewGroup))
                saveScreenshot(activity.window.decorView, "setlist_new_dark")
                AppContainer(activity).setlistRepository.save(
                    Setlist().add("Jingle Bells").add("Beat It").update(Showpiece("Jingle Bells", stepsDone = 1)).update(Showpiece("Shave and a Haircut", stepsDone = 4))
                )
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                val shownTexts = textsIn(activity.window.decorView as ViewGroup)
                assertTrue(activity.getString(R.string.show_starts_on, "A", 3) in shownTexts)
                assertTrue(activity.getString(R.string.setlist_find_tab) in shownTexts)
                saveScreenshot(activity.window.decorView, "setlist_dark")
            }
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals("1", activity.findViewById<TextView>(R.id.homeRiffsValueTextView).text)
                saveScreenshot(activity.window.decorView, "home_setlist_dark")
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun finishingARiffShowsTheProofAndOneWayOn() {
        ActivityScenario.launch(SetlistActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val summary = activity.layoutInflater.inflate(R.layout.bottom_sheet_practice_summary, FrameLayout(activity), false)
                var pressed = ""
                val stepDone = ShowpieceResult(Showpiece("Ode to Joy", stepsDone = 2, firstPercent = 60, bestPercent = 80), ShowpieceOutcome.STEP_DONE)
                ShowpieceSummary.bind(summary, stepDone, onNextStep = { pressed = "next" }, onRunAgain = {}, onDone = {})
                summary.findViewById<View>(R.id.practiceSummaryNextButton).performClick()
                assertEquals("next", pressed)
                assertFalse(summary.findViewById<View>(R.id.practiceSummaryTryAgainButton).isVisible)
                assertTrue(activity.getString(R.string.show_proof, 60, 80) in summary.findViewById<TextView>(R.id.practiceSummaryMessageTextView).text)

                val ready = ShowpieceResult(Showpiece("Ode to Joy", stepsDone = 4, firstPercent = 60, bestPercent = 90), ShowpieceOutcome.READY)
                ShowpieceSummary.bind(summary, ready, onNextStep = {}, onRunAgain = {}, onDone = { pressed = "done" })
                summary.findViewById<View>(R.id.practiceSummaryNextButton).performClick()
                assertEquals("done", pressed)
                assertTrue(summary.findViewById<View>(R.id.practiceSummaryTryAgainButton).isVisible)
                assertEquals(
                    activity.getString(R.string.show_headline_ready, "Ode to Joy"),
                    summary.findViewById<TextView>(R.id.practiceSummaryRatingTextView).text
                )
                activity.setContentView(summary)
                shadowOf(Looper.getMainLooper()).idle()
                saveScreenshot(activity.window.decorView, "show_ready_summary_dark")
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun theLastStepHidesTheTab() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        AppContainer(context).setlistRepository.save(Setlist().update(Showpiece("Ode to Joy", stepsDone = 3)))
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentToShow(context, "Ode to Joy")).use { scenario ->
            scenario.onActivity { activity ->
                assertFalse(activity.findViewById<View>(R.id.practiceTabStaffView).isShown)
                assertFalse(activity.findViewById<View>(R.id.practiceModeToggleGroup).isShown)
                assertEquals(
                    activity.getString(R.string.show_starts_on, "A", 2),
                    activity.findViewById<android.widget.TextView>(R.id.practiceCurrentNoteTextView).text
                )
                assertEquals(
                    activity.getString(R.string.show_feedback_from_memory),
                    activity.findViewById<TextView>(R.id.practiceFeedbackTextView).text
                )
                saveScreenshot(activity.window.decorView, "show_from_memory_dark")
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun theRhythmOfATabCanBeTapped() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val draft = Exercise("My riff", BassTunings.STANDARD, 100, List(3) { TabNote(0, it) })
        ActivityScenario.launch<LessonEditorActivity>(LessonEditorActivity.intentFor(context, draft, originalTitle = null)).use { scenario ->
            scenario.onActivity { activity ->
                val rhythmText = activity.findViewById<android.widget.TextView>(R.id.lessonEditorRhythmTextView)
                assertEquals(activity.getString(R.string.lesson_editor_rhythm_unknown), rhythmText.text)
                saveScreenshot(activity.window.decorView, "lesson_editor_no_rhythm_dark")
                activity.findViewById<View>(R.id.lessonEditorTapRhythmButton).performClick()
                shadowOf(Looper.getMainLooper()).idle()
                val sheet = ShadowDialog.getLatestDialog()
                repeat(3) {
                    sheet.findViewById<View>(R.id.tapRhythmPad).performClick()
                    shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(600))
                    if (it == 0) saveScreenshot(sheet.window!!.decorView, "tap_rhythm_dark")
                }
                sheet.findViewById<View>(R.id.tapRhythmUseButton).performClick()
                assertEquals(activity.getString(R.string.lesson_editor_rhythm_written), rhythmText.text)
                val tempoBpm = activity.findViewById<android.widget.EditText>(R.id.lessonEditorTempoEditText).text.toString().toInt()
                assertTrue("tempo $tempoBpm", tempoBpm in 95..105)
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun lessonEditorShowsADraftWithItsNotes() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val draft = Exercise(
            title = "Seven Nation Army",
            tuning = BassTunings.STANDARD,
            tempoBpm = 120,
            notes = listOf(TabNote(1, 7), TabNote(1, 7), TabNote(1, 10), TabNote(1, 7), TabNote(1, 5), TabNote(1, 3), TabNote(1, 2)),
            noteOnsetsMillis = listOf(0L, 750L, 1_000L, 1_375L, 1_625L, 1_750L, 2_250L)
        )
        ActivityScenario.launch<LessonEditorActivity>(LessonEditorActivity.intentFor(context, draft, originalTitle = null)).use { scenario ->
            scenario.onActivity { activity ->
                saveScreenshot(activity.window.decorView, "lesson_editor_dark")
                assertEquals(
                    activity.getString(R.string.lesson_editor_rhythm_recorded),
                    activity.findViewById<android.widget.TextView>(R.id.lessonEditorRhythmTextView).text
                )
                assertTrue(activity.findViewById<View>(R.id.lessonEditorSaveButton).isShown)
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun playAlongShowsTheSongAndTheFirstNote() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val lesson = Exercise(
            title = "Another One Bites the Dust",
            tuning = BassTunings.STANDARD,
            tempoBpm = 110,
            notes = listOf(TabNote(1, 0), TabNote(1, 0), TabNote(1, 0), TabNote(1, 3), TabNote(1, 0), TabNote(1, 5)),
            noteOnsetsMillis = listOf(1_000L, 1_300L, 1_600L, 2_000L, 2_200L, 2_400L),
            mediaSource = LessonMediaSource.YouTubeVideo("rY0WxgSXdEE")
        )
        AppContainer(context).importedExercisesRepository.save(lesson)
        ActivityScenario.launch<PlayAlongActivity>(PlayAlongActivity.intentFor(context, lesson.title)).use { scenario ->
            scenario.onActivity { activity ->
                assertTrue(activity.findViewById<View>(R.id.playAlongStartButton).isShown)
                saveScreenshot(activity.window.decorView, "play_along_dark")
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun listenModeShowsTheStartButton() =
        renderAndCheck(ListenActivity::class.java, "listen_dark", R.id.listenToggleButton)

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun playingInTimeStartsSlowAndSpeedsUpWhenItGoesWell() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentFor(context, "E minor pentatonic")).use { scenario ->
            scenario.onActivity { activity ->
                val speeds = activity.findViewById<MaterialButtonToggleGroup>(R.id.practiceSpeedToggleGroup)
                assertFalse("waiting for each note needs no speed", speeds.isShown)

                activity.findViewById<View>(R.id.practiceTempoModeButton).performClick()
                assertTrue(speeds.isShown)
                assertEquals(R.id.practiceSlowSpeedButton, speeds.checkedButtonId)
                assertEquals(listOf("Slow · 35", "Medium · 53", "Full · 70"), textsIn(speeds))
                shadowOf(Looper.getMainLooper()).idle()
                saveScreenshot(activity.window.decorView, "practice_speed_dark")

                val lesson = AppContainer(activity).allExercises().single { it.title == "E minor pentatonic" }
                val perfectRun = PracticeProgress(lesson.noteCount, lesson.noteCount, hitCount = lesson.noteCount, missCount = 0, PitchReading.MATCHING)
                repeat(2) { earlierRuns ->
                    activity.onPracticeCompleted(PracticeSpeed.SLOW.applyTo(lesson), PracticeMode.TEMPO, perfectRun)
                    shadowOf(Looper.getMainLooper()).idle()
                    val goodRun = ShadowDialog.getLatestDialog()
                    assertEquals("Good run ${earlierRuns + 1} of 3", goodRun.findViewById<TextView>(R.id.practiceSummaryRatingTextView).text.toString())
                    goodRun.dismiss()
                }
                activity.onPracticeCompleted(PracticeSpeed.SLOW.applyTo(lesson), PracticeMode.TEMPO, perfectRun)
                shadowOf(Looper.getMainLooper()).idle()
                val summary = ShadowDialog.getLatestDialog()
                val nextButton = summary.findViewById<Button>(R.id.practiceSummaryNextButton)
                assertEquals("Try it at 53 BPM", nextButton.text.toString())
                assertFalse("a slow run masters nothing yet", summary.findViewById<View>(R.id.practiceSummaryMasteredChip).isVisible)
                saveScreenshot(summary.window!!.decorView, "practice_speed_summary_dark")

                nextButton.performClick()
                assertEquals(R.id.practiceMediumSpeedButton, speeds.checkedButtonId)
                assertEquals(70, AppContainer(activity).allExercises().single { it.title == "E minor pentatonic" }.tempoBpm)
            }
        }
    }

    /** A rough run needs another go, not a different exercise. */
    @Test
    fun aRoughSlowRunLeadsToAnotherGo() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentFor(context, "E minor pentatonic")).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<View>(R.id.practiceTempoModeButton).performClick()
                val lesson = AppContainer(activity).allExercises().single { it.title == "E minor pentatonic" }
                val roughRun = PracticeProgress(lesson.noteCount, lesson.noteCount, hitCount = 6, missCount = 10, PitchReading.MATCHING)

                activity.onPracticeCompleted(PracticeSpeed.SLOW.applyTo(lesson), PracticeMode.TEMPO, roughRun)
                shadowOf(Looper.getMainLooper()).idle()

                val summary = ShadowDialog.getLatestDialog()
                assertEquals("Try again", summary.findViewById<Button>(R.id.practiceSummaryNextButton).text.toString())
                assertFalse("one button is enough", summary.findViewById<View>(R.id.practiceSummaryTryAgainButton).isVisible)
            }
        }
    }

    @Test
    @Config(qualifiers = "es-w411dp-h891dp-notnight-xxhdpi")
    fun theSpeedsFitInSpanish() {
        ActivityScenario.launch(PracticeActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<View>(R.id.practiceTempoModeButton).performClick()
                shadowOf(Looper.getMainLooper()).idle()
                saveScreenshot(activity.window.decorView, "practice_speed_es_light")
            }
        }
    }

    @Test
    fun practiceShowsTheStartButtonInLightTheme() =
        renderAndCheck(PracticeActivity::class.java, "practice_light", R.id.practiceStartButton)

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun practiceStartButtonSaysStartBeforePlaying() {
        ActivityScenario.launch(PracticeActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(
                    activity.getString(R.string.practice_start),
                    activity.findViewById<Button>(R.id.practiceStartButton).text.toString()
                )
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun settingsShowsThemeAndTextSizeChoices() =
        renderAndCheck(SettingsActivity::class.java, "settings_dark", R.id.settingsTextSizeRadioGroup)

    @Test
    fun settingsShowsThemeChoicesInLightTheme() =
        renderAndCheck(SettingsActivity::class.java, "settings_light", R.id.settingsThemeRadioGroup)

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun settingsShowsTheInstalledVersion() {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val packageInfo = activity.packageManager.getPackageInfo(activity.packageName, 0)
                val versionTextView = activity.findViewById<TextView>(R.id.settingsVersionTextView)
                assertEquals(
                    activity.getString(R.string.settings_version, packageInfo.versionName, PackageInfoCompat.getLongVersionCode(packageInfo)),
                    versionTextView.text.toString()
                )
                assertTrue("version must be shown", versionTextView.isShown)
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun songFinderShowsTheSearchAndTheUseButton() {
        val songFinderIntent = SongFinderActivity.intentFor(
            ApplicationProvider.getApplicationContext(), songTitle = "Seven Nation Army", searchKind = SongFinderActivity.SearchKind.TAB
        )
        ActivityScenario.launch<SongFinderActivity>(songFinderIntent).use { scenario ->
            scenario.onActivity { activity ->
                val useButton = activity.findViewById<View>(R.id.songFinderUseButton)
                assertTrue("use button must be shown", useButton.isShown && useButton.height > 0)
                saveScreenshot(activity.window.decorView, "song_finder_dark")
            }
        }
    }

    /**
     * @param activityClass Screen to launch. Type: Class<T>
     * @param screenshotName File name, without extension. Type: String
     * @param primaryViewId View that must be laid out and visible. Type: Int
     * @return Unit
     */
    private fun <T : Activity> renderAndCheck(activityClass: Class<T>, screenshotName: String, primaryViewId: Int) {
        ActivityScenario.launch(activityClass).use { scenario ->
            scenario.onActivity { activity ->
                val primaryView = activity.findViewById<View>(primaryViewId)
                assertTrue("primary view must be shown", primaryView.isShown && primaryView.height > 0)
                saveScreenshot(activity.window.decorView, screenshotName)
            }
        }
    }

    /**
     * @param view A view, possibly a group. Type: View
     * @return The texts of every text view in it. Type: List<String>
     */
    private fun textsIn(view: View): List<String> = when (view) {
        is TextView -> listOf(view.text.toString())
        is ViewGroup -> (0 until view.childCount).flatMap { index -> textsIn(view.getChildAt(index)) }
        else -> emptyList()
    }
}
