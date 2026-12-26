package com.example.wavefret.screens

import android.app.Application
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.R
import com.example.wavefret.practice.LessonEditorActivity
import com.example.wavefret.practice.LessonWriter
import com.example.wavefret.practice.TabStaffView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Writing a song from nothing, by touch, on the tab and on the staff. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class WriteSongScreenTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val repository = AppContainer(application).importedExercisesRepository

    /** Touches the preview one column after the selected note, at a share of its height. */
    private fun LessonEditorActivity.touchAfterTheSelectedNote(heightShare: Float) {
        val view = findViewById<TabStaffView>(R.id.lessonEditorTabStaffView)
        // The preview draws first: only then is it known where each column is
        saveScreenshot(window.decorView, "write_song_touch")
        val density = resources.displayMetrics.density
        val playheadX = if (view.showsStaff) (99 + 0.8f * 72) * density else view.width * 0.25f
        val x = playheadX + 72 * density
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val now = SystemClock.uptimeMillis()
            view.dispatchTouchEvent(MotionEvent.obtain(now, now, action, x, view.height * heightShare, 0))
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun LessonEditorActivity.chip(groupId: Int, label: String): Chip {
        val group = findViewById<ChipGroup>(groupId)
        return (0 until group.childCount).map { group.getChildAt(it) as Chip }.first { it.text == label }
    }

    @Test
    fun aSongIsWrittenOnTabAndStaffAndSaved() {
        repository.save(LessonWriter.newSong("My song"))
        ActivityScenario.launch<LessonEditorActivity>(LessonEditorActivity.intentForNewSong(application)).use { scenario ->
            scenario.onActivity { activity ->
                activity.touchAfterTheSelectedNote(heightShare = 0.6f)
                activity.chip(R.id.writeFretChipGroup, "3").performClick()
                activity.chip(R.id.writeLengthChipGroup, "Half").performClick()
                saveScreenshot(activity.window.decorView, "write_song_tab")

                activity.findViewById<View>(R.id.lessonEditorNotationButton).performClick()
                assertTrue(activity.findViewById<View>(R.id.writeSignChipGroup).isVisible)
                activity.touchAfterTheSelectedNote(heightShare = 0.5f)
                activity.chip(R.id.writeSignChipGroup, "♯").performClick()
                saveScreenshot(activity.window.decorView, "write_song_staff")

                assertEquals("My song", activity.findViewById<EditText>(R.id.lessonEditorTitleEditText).text.toString())
                activity.findViewById<View>(R.id.lessonEditorSaveButton).performClick()
            }
        }
        val written = repository.listExercises().single { it.title == "My song 2" }
        assertEquals("A string, fret 3", listOf(1, 3), written.notes[1].let { listOf(it.stringIndex, it.fret) })
        assertEquals("D sharp or the note the middle of the staff is on, raised", 1, written.notes[2].fret)
        assertEquals(listOf(1.0, 2.0, 2.0), written.rhythm?.noteBeats)
        assertEquals("the older song is untouched", 1, repository.listExercises().single { it.title == "My song" }.noteCount)
    }

    @Test
    fun aLongRestIsOneChoiceAndTheNextNoteOneTap() {
        ActivityScenario.launch<LessonEditorActivity>(LessonEditorActivity.intentForNewSong(application)).use { scenario ->
            scenario.onActivity { activity ->
                fun click(id: Int) = activity.findViewById<View>(id).performClick()
                fun help() = activity.findViewById<TextView>(R.id.writeHelpTextView).text.toString()
                assertFalse("lengths are chosen here, not tapped", activity.findViewById<View>(R.id.lessonEditorTapRhythmButton).isVisible)
                activity.chip(R.id.writeBarChipGroup, "6/8").performClick()
                click(R.id.writeRestButton)
                assertTrue(help(), "rest" in help())
                activity.chip(R.id.writeLengthChipGroup, "Whole").performClick()
                saveScreenshot(activity.window.decorView, "write_rest_tab")
                click(R.id.lessonEditorNotationButton)
                shadowOf(Looper.getMainLooper()).idle()
                saveScreenshot(activity.window.decorView, "write_rest_staff")
                click(R.id.writeAddNoteButton)
                shadowOf(Looper.getMainLooper()).idle()
                saveScreenshot(activity.window.decorView, "write_after_rest_staff")
                click(R.id.lessonEditorSaveButton)
            }
        }
        val rhythm = repository.listExercises().single().rhythm!!
        assertEquals(listOf(0.0, 4.0), rhythm.restBeatsBefore)
        assertEquals(listOf(1.0, 1.0), rhythm.noteBeats)
        assertEquals(6 to 8, rhythm.beatsPerBar to rhythm.beatUnit)
    }
}
