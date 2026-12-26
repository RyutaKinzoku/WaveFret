package com.example.wavefret.screens

import android.app.Application
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.R
import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.LessonRhythm
import com.example.wavefret.practice.PitchReading
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.PracticeProgress
import com.example.wavefret.practice.TabNote
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult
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

/** A whole song, played part by part and then from start to end. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class SongPartsScreenTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val container = AppContainer(application)
    private val song = Exercise(
        "My long song", BassTunings.STANDARD, 80, List(100) { TabNote(it % 4, it % 5) },
        rhythm = LessonRhythm.oneBeatPerNote(100).copy(beatsPerBar = 4)
    )

    @Before
    fun addTheSong() {
        QuietMicrophone.allowIn(application)
        container.importedExercisesRepository.save(song)
    }

    private fun onSong(check: (PracticeActivity) -> Unit) =
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentFor(application, song.title)).use { it.onActivity(check) }

    private fun PracticeActivity.text(id: Int) = findViewById<TextView>(id).text.toString()

    @Test
    fun theWholeSongIsPlayedUnlessAPartIsChosen() = onSong { activity ->
        assertTrue(activity.findViewById<View>(R.id.practicePartButton).isVisible)
        assertEquals("Whole song", activity.text(R.id.practicePartButton))
        assertEquals("Note 1 of 100", activity.text(R.id.practiceNoteProgressTextView))
    }

    @Test
    fun aPartIsPracticeAndLeadsToTheNextOne() = onSong { activity ->
        activity.choosePart(1)
        saveScreenshot(activity.window.decorView, "song_part_dark")
        assertEquals("Part 2 of 3", activity.text(R.id.practicePartButton))
        assertEquals("Note 1 of 32", activity.text(R.id.practiceNoteProgressTextView))

        activity.onPracticeCompleted(song.excerpt(32..63), PracticeMode.WAIT, PracticeProgress(32, 32, 32, 0, PitchReading.SILENT))
        shadowOf(Looper.getMainLooper()).idle()

        val summary = ShadowDialog.getLatestDialog()
        saveScreenshot(summary.window!!.decorView, "song_part_summary_dark")
        assertEquals(song.title + PracticeResult.PART_SUFFIX, container.practiceResultsRepository.listResults().last().exerciseTitle)
        val next = summary.findViewById<TextView>(R.id.practiceSummaryNextButton)
        assertEquals("Part 3 of 3", next.text)
        next.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("Part 3 of 3", activity.text(R.id.practicePartButton))
        assertEquals("Note 1 of 36", activity.text(R.id.practiceNoteProgressTextView))
    }

    @Test
    fun aShortLessonHasNoParts() = ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentFor(application, "Ode to Joy")).use { scenario ->
        scenario.onActivity { assertFalse(it.findViewById<View>(R.id.practicePartButton).isVisible) }
    }
}
