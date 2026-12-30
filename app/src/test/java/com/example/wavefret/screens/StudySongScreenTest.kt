package com.example.wavefret.screens

import android.app.Application
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.R
import com.example.wavefret.common.music.DailyTuningCheck
import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.TabStaffView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Looking through a song by hand, without playing it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class StudySongScreenTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()

    @Before
    fun tuneFirst() = DailyTuningCheck(application).markDone(LocalDay.of(System.currentTimeMillis()))

    private fun onSong(check: (PracticeActivity) -> Unit) {
        QuietMicrophone.allowIn(application)
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentToShow(application, "Happy Birthday")).use { scenario ->
            scenario.onActivity {
                saveScreenshot(it.window.decorView, "study_song_touch")
                check(it)
            }
        }
    }

    private val PracticeActivity.tab get() = findViewById<TabStaffView>(R.id.practiceTabStaffView)
    private val PracticeActivity.place get() = findViewById<TextView>(R.id.practiceNoteProgressTextView).text.toString()

    /** Moves a finger in steps, as a real one does. */
    private fun PracticeActivity.drag(byPx: Float) {
        val start = SystemClock.uptimeMillis()
        fun touch(action: Int, x: Float, at: Long) = tab.dispatchTouchEvent(MotionEvent.obtain(start, start + at, action, x, tab.height / 2f, 0))
        touch(MotionEvent.ACTION_DOWN, 0f, 0)
        for (step in 1..10) touch(MotionEvent.ACTION_MOVE, byPx * step / 10, step * 100L)
        // Held still at the end, so that it doesn't go on by itself
        touch(MotionEvent.ACTION_MOVE, byPx, 1500)
        touch(MotionEvent.ACTION_UP, byPx, 1600)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun slidingTheTabShowsLaterNotesAndNamesThem() = onSong { activity ->
        val firstNote = activity.findViewById<TextView>(R.id.practiceCurrentNoteTextView).text.toString()
        assertEquals(activity.getString(R.string.practice_note_progress, 1, 25), activity.place)

        activity.drag(-5 * activity.tab.widthOfASlot())

        assertEquals(activity.getString(R.string.practice_note_progress, 6, 25), activity.place)
        val shown = activity.findViewById<TextView>(R.id.practiceCurrentNoteTextView).text.toString()
        assertTrue("$firstNote -> $shown", shown != firstNote)
        saveScreenshot(activity.window.decorView, "study_song_dark")
    }

    @Test
    fun aFingerScrollingThePageLeavesTheSongAlone() = onSong { activity ->
        val start = SystemClock.uptimeMillis()
        val slot = activity.tab.widthOfASlot()
        fun touch(action: Int, along: Float, at: Long) =
            activity.tab.dispatchTouchEvent(MotionEvent.obtain(start, start + at, action, 500f - 2 * slot * along, 500f - 4 * slot * along, 0))
        touch(MotionEvent.ACTION_DOWN, 0f, 0)
        for (step in 1..10) touch(MotionEvent.ACTION_MOVE, step / 10f, step * 100L)
        touch(MotionEvent.ACTION_UP, 1f, 1600)

        assertEquals(activity.getString(R.string.practice_note_progress, 1, 25), activity.place)
    }

    @Test
    fun theStaffSlidesToo() = onSong { activity ->
        activity.findViewById<View>(R.id.practiceNotationButton).performClick()
        activity.tab.showsStaff = true
        saveScreenshot(activity.window.decorView, "study_staff_touch")

        activity.drag(-5 * activity.tab.widthOfASlot())

        assertEquals(activity.getString(R.string.practice_note_progress, 6, 25), activity.place)
        saveScreenshot(activity.window.decorView, "study_staff_dark")
    }

    @Test
    fun itStopsAtBothEnds() = onSong { activity ->
        activity.drag(-100 * activity.tab.widthOfASlot())
        assertEquals(activity.getString(R.string.practice_note_progress, 25, 25), activity.place)

        activity.drag(100 * activity.tab.widthOfASlot())
        assertEquals(activity.getString(R.string.practice_note_progress, 1, 25), activity.place)
    }

    @Test
    fun aQuickFlickGoesOnByItself() = onSong { activity ->
        val start = SystemClock.uptimeMillis()
        fun touch(action: Int, x: Float, at: Long) = activity.tab.dispatchTouchEvent(MotionEvent.obtain(start, start + at, action, x, 100f, 0))
        touch(MotionEvent.ACTION_DOWN, 900f, 0)
        for (step in 1..5) touch(MotionEvent.ACTION_MOVE, 900f - 120f * step, step * 10L)
        val whenLetGo = activity.place
        touch(MotionEvent.ACTION_UP, 300f, 52)
        repeat(60) {
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(16))
            activity.tab.computeScroll()
        }

        assertTrue("$whenLetGo -> ${activity.place}", activity.place != whenLetGo)
    }

    @Test
    fun aSongBeingPlayedDoesNotMoveByHandAndStartsAtItsStart() = onSong { activity ->
        activity.drag(-5 * activity.tab.widthOfASlot())

        activity.findViewById<View>(R.id.practiceStartButton).performClick()
        assertEquals(activity.getString(R.string.practice_note_progress, 1, 25), activity.place)

        activity.drag(-5 * activity.tab.widthOfASlot())
        assertEquals(activity.getString(R.string.practice_note_progress, 1, 25), activity.place)
    }

    @Test
    fun aScreenReaderCanMoveThroughItToo() = onSong { activity ->
        assertTrue(activity.tab.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, null))
        assertEquals(activity.getString(R.string.practice_note_progress, 2, 25), activity.place)
        assertTrue(activity.tab.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD, null))
        assertEquals(activity.getString(R.string.practice_note_progress, 1, 25), activity.place)
    }
}
