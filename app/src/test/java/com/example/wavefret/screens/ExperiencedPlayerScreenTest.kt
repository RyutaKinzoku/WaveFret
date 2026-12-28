package com.example.wavefret.screens

import android.app.Application
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.R
import com.example.wavefret.common.player.ExperiencePreference
import com.example.wavefret.common.player.PlayerExperience
import com.example.wavefret.practice.PitchReading
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.PracticeProgress
import com.example.wavefret.practice.progression.LessonPass
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.settings.SettingsActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButtonToggleGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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

/** What changes in lessons for someone who has played for years, and the bar loop anyone can use. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class ExperiencedPlayerScreenTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val container = AppContainer(application)
    private val preference = ExperiencePreference(application)

    @Before
    fun allowTheMicrophone() = QuietMicrophone.allowIn(application)

    private fun onLesson(check: (PracticeActivity) -> Unit) {
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentFor(application, LESSON)).use { it.onActivity(check) }
    }

    private fun settle() = shadowOf(Looper.getMainLooper()).idle()

    private fun PracticeActivity.text(id: Int) = findViewById<TextView>(id).text.toString()

    private fun PracticeActivity.checked(groupId: Int) = findViewById<MaterialButtonToggleGroup>(groupId).checkedButtonId

    private fun PracticeActivity.finishCleanly() {
        val lesson = container.allExercises().first { it.title == LESSON }
        val offsets = List(lesson.noteCount) { it to 0L }.toMap()
        onPracticeCompleted(lesson, PracticeMode.TEMPO, cleanProgress(lesson.noteCount, offsets))
        settle()
    }

    private fun cleanProgress(noteCount: Int, offsets: Map<Int, Long>) =
        PracticeProgress(noteCount, noteCount, noteCount, 0, PitchReading.SILENT, hitOffsetsMillis = offsets)

    private fun isPassed() = LessonPass.progressOf(LESSON, container.practiceResultsRepository.listResults(), today = 0).isPassed

    @Test
    fun lessonsOpenInTimeAtFullSpeedAndOneCleanRunPassesThem() {
        preference.experience = PlayerExperience.PLAYED_FOR_YEARS
        onLesson { activity ->
            assertEquals(R.id.practiceTempoModeButton, activity.checked(R.id.practiceModeToggleGroup))
            assertEquals(R.id.practiceFullSpeedButton, activity.checked(R.id.practiceSpeedToggleGroup))

            activity.finishCleanly()

            assertTrue(isPassed())
            val sheet = requireNotNull(ShadowDialog.getLatestDialog())
            assertEquals("Lesson passed!", sheet.findViewById<TextView>(R.id.practiceSummaryRatingTextView).text.toString())
            saveScreenshot(requireNotNull(sheet.window).decorView, "summary_experienced_dark")
        }
        preference.experience = PlayerExperience.NEW
        assertTrue("saying new later takes nothing back", isPassed())
    }

    @Test
    fun aNewPlayersLessonsAreAsTheyWere() = onLesson { activity ->
        assertEquals(R.id.practiceWaitModeButton, activity.checked(R.id.practiceModeToggleGroup))
        assertEquals(R.id.practiceSlowSpeedButton, activity.checked(R.id.practiceSpeedToggleGroup))

        activity.finishCleanly()

        assertFalse(isPassed())
    }

    @Test
    fun theAnswerCanBeChangedInSettingsWithoutTouchingTheJam() {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertTrue(activity.findViewById<android.widget.RadioButton>(R.id.settingsExperienceNewRadioButton).isChecked)
                activity.findViewById<View>(R.id.settingsExperienceYearsRadioButton).performClick()
                activity.findViewById<View>(R.id.settingsScrollView).scrollTo(0, 500)
                saveScreenshot(activity.window.decorView, "settings_experience_dark")
            }
        }
        assertEquals(PlayerExperience.PLAYED_FOR_YEARS, preference.experience)
        assertFalse(container.jamProfileRepository.hasMetThePlayer())
    }

    private fun PracticeActivity.openLoopDialog(): AlertDialog {
        assertTrue(findViewById<MaterialToolbar>(R.id.topAppBar).menu.performIdentifierAction(R.id.practiceLoopMenuItem, 0))
        settle()
        return ShadowDialog.getLatestDialog() as AlertDialog
    }

    private fun AlertDialog.fill(first: String, last: String, tempo: String) {
        requireNotNull(findViewById<TextView>(R.id.loopFirstEditText)).text = first
        requireNotNull(findViewById<TextView>(R.id.loopLastEditText)).text = last
        requireNotNull(findViewById<TextView>(R.id.loopTempoEditText)).text = tempo
        getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick()
        settle()
    }

    @Test
    fun aFewBarsCanGoRoundAtAnyTempoUntilStopped() = onLesson { activity ->
        val whole = activity.text(R.id.practiceExerciseDetailTextView)
        val dialog = activity.openLoopDialog()
        saveScreenshot(requireNotNull(dialog.window).decorView, "loop_dialog_dark")
        dialog.fill("1", "2", "180")

        assertFalse(dialog.isShowing)
        assertEquals("Loop · Bars 1–2 · 180 BPM", activity.text(R.id.practiceExerciseDetailTextView))
        assertFalse(activity.findViewById<View>(R.id.practiceSetupGroup).isVisible)
        saveScreenshot(activity.window.decorView, "loop_playing_dark")

        activity.onLoopCompleted(cleanProgress(40, emptyMap()).copy(missedNoteIndices = setOf(3, 4)))
        assertEquals("2 of 40 notes missed. Here it comes again.", activity.text(R.id.practiceFeedbackTextView))
        assertTrue("a loop is not a run at the lesson", container.practiceResultsRepository.listResults().isEmpty())

        activity.findViewById<View>(R.id.practiceStartButton).performClick()
        settle()
        assertEquals(whole, activity.text(R.id.practiceExerciseDetailTextView))
        assertTrue(activity.findViewById<View>(R.id.practiceSetupGroup).isVisible)
    }

    @Test
    fun barsThatAreNotThereSayWhatToWrite() = onLesson { activity ->
        val dialog = activity.openLoopDialog()
        dialog.fill("3", "99", "100")

        assertTrue(dialog.isShowing)
        assertNotNull(requireNotNull(dialog.findViewById<TextView>(R.id.loopErrorTextView)).text.takeIf { it.contains("bars 1 to") })
        dialog.dismiss()
    }

    @Test
    fun aRiffLearntStepByStepHasNoLoop() {
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentToShow(application, LESSON)).use { scenario ->
            scenario.onActivity { assertNull(it.findViewById<MaterialToolbar>(R.id.topAppBar).menu.findItem(R.id.practiceLoopMenuItem)) }
        }
    }

    private companion object {
        const val LESSON = "Ode to Joy"
    }
}
