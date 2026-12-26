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
import com.example.wavefret.common.appearance.AppearancePreferencesStore
import com.example.wavefret.common.appearance.TextSize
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
        val x = view.xOfSlot(selectedNoteIndex + 1)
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

    /** A song of [count] notes going up one string, with the last one selected. */
    private fun LessonEditorActivity.writeNotes(count: Int) {
        repeat(count - 1) { findViewById<View>(R.id.writeAddNoteButton).performClick(); chip(R.id.writeFretChipGroup, "${it % 9 + 1}").performClick() }
        settle()
    }

    private fun settle() = shadowOf(Looper.getMainLooper()).idle()

    private fun onNewSong(check: (LessonEditorActivity) -> Unit) {
        ActivityScenario.launch<LessonEditorActivity>(LessonEditorActivity.intentForNewSong(application)).use { it.onActivity(check) }
    }

    /** Waits for the sound, which plays on another thread, to get to a note; one step at a time, as here it takes no time. */
    private fun LessonEditorActivity.waitUntilSelected(index: Int): Boolean = (0..3_000).any {
        if (shadowOf(Looper.getMainLooper()).isIdle) Thread.sleep(1)
        shadowOf(Looper.getMainLooper()).runOneTask()
        selectedNoteIndex == index
    }

    @Test
    fun theNotesBeforeStayInSight() = onNewSong { activity ->
        val view = activity.findViewById<TabStaffView>(R.id.lessonEditorTabStaffView)
        for (staff in listOf(false, true)) {
            if (staff) activity.findViewById<View>(R.id.lessonEditorNotationButton).performClick() else activity.writeNotes(9)
            settle()
            saveScreenshot(activity.window.decorView, if (staff) "write_long_staff" else "write_long_tab")

            val spacing = view.xOfSlot(1) - view.xOfSlot(0)
            assertTrue("two notes before the selected one", view.xOfSlot(8 - 2) - spacing / 2 >= view.firstNoteX())
            assertTrue("and the place for the next", view.xOfSlot(9) + spacing / 2 <= view.width)
        }
    }

    @Test
    fun draggingShowsTheFirstNotesAndATapSelectsOne() = onNewSong { activity ->
        activity.writeNotes(9)
        val view = activity.findViewById<TabStaffView>(R.id.lessonEditorTabStaffView)
        saveScreenshot(activity.window.decorView, "write_song_touch")
        fun touch(action: Int, x: Float) = SystemClock.uptimeMillis().let { view.dispatchTouchEvent(MotionEvent.obtain(it, it, action, x, view.height / 2f, 0)) }
        touch(MotionEvent.ACTION_DOWN, 100f)
        touch(MotionEvent.ACTION_MOVE, 3_000f)
        touch(MotionEvent.ACTION_UP, 3_000f)
        assertEquals("a drag selects nothing", 8, activity.selectedNoteIndex)

        assertTrue(view.xOfSlot(0) >= view.firstNoteX())
        touch(MotionEvent.ACTION_DOWN, view.xOfSlot(0))
        touch(MotionEvent.ACTION_UP, view.xOfSlot(0))
        assertEquals(0, activity.selectedNoteIndex)
    }

    @Test
    fun theWholeSongIsHeardFromItsStart() = onNewSong { activity ->
        activity.writeNotes(4)
        val hearAll = activity.findViewById<TextView>(R.id.lessonEditorHearButton)
        val hearFrom = activity.findViewById<View>(R.id.lessonEditorHearFromButton)
        hearAll.performClick()
        assertEquals("Stop", hearAll.text.toString())
        assertFalse("one sound, one Stop", hearFrom.isEnabled)
        assertTrue("it starts at the first note", activity.waitUntilSelected(0))

        activity.findViewById<View>(R.id.writeAddNoteButton).performClick()
        assertEquals("the next note still goes after the last one", 4, activity.selectedNoteIndex)
        assertEquals("Hear it all", hearAll.text.toString())
        assertTrue(hearFrom.isEnabled)
    }

    @Test
    fun whatIsChosenWhileTheSongSoundsIsKept() = onNewSong { activity ->
        activity.writeNotes(4)
        activity.findViewById<View>(R.id.lessonEditorHearButton).performClick()
        assertTrue(activity.waitUntilSelected(0))
        activity.chip(R.id.writeBarChipGroup, "3/4").performClick()
        settle()
        assertEquals(3, activity.lessonToHear().rhythm?.beatsPerBar)
        assertEquals(3, activity.selectedNoteIndex)

        activity.findViewById<View>(R.id.lessonEditorHearButton).performClick()
        assertTrue(activity.waitUntilSelected(0))
        activity.findViewById<View>(R.id.writeChordChip).performClick()
        assertEquals("the chord is built where the player was writing", 3, activity.selectedNoteIndex)
        assertEquals("Hear it all", activity.findViewById<TextView>(R.id.lessonEditorHearButton).text.toString())
    }

    @Test
    fun stoppingStaysAtTheNoteThatSounded() = onNewSong { activity ->
        activity.writeNotes(4)
        val hearAll = activity.findViewById<View>(R.id.lessonEditorHearButton)
        hearAll.performClick()
        assertTrue(activity.waitUntilSelected(0))
        hearAll.performClick()

        assertEquals(0, activity.selectedNoteIndex)
    }

    @Test
    fun theTempoOnTheScreenIsTheOneHeard() = onNewSong { activity ->
        activity.findViewById<EditText>(R.id.lessonEditorTempoEditText).setText("150")

        assertEquals(150, activity.lessonToHear().tempoBpm)
    }

    @Test
    fun aMissingTitleIsShownWhereverTheScreenIs() = onNewSong { activity ->
        activity.findViewById<EditText>(R.id.lessonEditorTitleEditText).setText("")
        activity.findViewById<View>(R.id.lessonEditorSaveButton).performClick()
        settle()

        assertTrue(activity.findViewById<View>(R.id.lessonEditorTitleEditText).isFocused)
        assertFalse(activity.isFinishing)
    }

    @Test
    @Config(qualifiers = "es-rMX-w360dp-h640dp-notnight-xxhdpi")
    fun onASmallPhoneWithTheLargestTextTheControlsAreReachable() {
        AppearancePreferencesStore(application).textSize = TextSize.entries.last()
        onNewSong { activity ->
            settle()
            saveScreenshot(activity.window.decorView, "write_es_largest")
            val list = activity.findViewById<View>(R.id.lessonEditorNotesRecyclerView)
            assertTrue("room to scroll: ${list.height}", list.height >= 240 * application.resources.displayMetrics.density)
        }
    }
}
