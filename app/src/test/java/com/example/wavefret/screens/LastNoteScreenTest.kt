package com.example.wavefret.screens

import android.app.Application
import android.os.Looper
import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.R
import com.example.wavefret.practice.PitchReading
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.PracticeProgress
import com.example.wavefret.practice.TabNoteStatus
import com.example.wavefret.practice.TabStaffView
import com.example.wavefret.practice.memorize.MemorizeActivity
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.showpiece.Setlist
import com.example.wavefret.practice.showpiece.Showpiece
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.time.Duration

/** The last note is seen right or wrong before the result covers it, and no result is lost meanwhile. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class LastNoteScreenTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val container = AppContainer(application)
    private val riff = container.allExercises().first { it.title == "Jingle Bells" }
    private val last = riff.noteCount - 1

    private fun onRiff(check: (ActivityScenario<PracticeActivity>) -> Unit) {
        QuietMicrophone.allowIn(application)
        container.setlistRepository.save(Setlist(listOf(Showpiece(riff.title, stepsDone = 1))))
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentToShow(application, riff.title)).use(check)
    }

    private fun PracticeActivity.endRun(isLastRight: Boolean, mode: PracticeMode = PracticeMode.TEMPO) {
        val missed = if (isLastRight) emptySet() else setOf(last)
        val end = PracticeProgress(
            riff.noteCount, riff.noteCount, riff.noteCount - missed.size, missed.size, PitchReading.SILENT,
            playheadPosition = if (mode == PracticeMode.TEMPO) last + 0.5 else riff.noteCount.toDouble(), missedNoteIndices = missed
        )
        onProgress(riff, end)
        onRunEnded(riff, mode, end)
    }

    private fun PracticeActivity.lastNote() = findViewById<TabStaffView>(R.id.practiceTabStaffView).displayState?.noteStatuses?.last()

    private fun pass(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))

    private fun savedRuns() = container.practiceResultsRepository.listResults().size

    @Test
    fun theLastNoteIsSeenBeforeTheResult() = onRiff { scenario ->
        scenario.onActivity { activity ->
            for ((isRight, mode, name) in listOf(Triple(true, PracticeMode.WAIT, "right"), Triple(false, PracticeMode.TEMPO, "missed"))) {
                ShadowDialog.reset()
                activity.endRun(isRight, mode)
                assertEquals(if (isRight) TabNoteStatus.HIT else TabNoteStatus.MISSED, activity.lastNote())
                val position = activity.findViewById<TabStaffView>(R.id.practiceTabStaffView).displayState?.playheadPosition ?: -1.0
                assertEquals("it stays on the line", last.toDouble(), position, 0.0)
                assertNull("the result waits", ShadowDialog.getLatestDialog())
                saveScreenshot(activity.window.decorView, "last_note_$name")
                pass(2_000)
                assertNotNull(ShadowDialog.getLatestDialog())
                ShadowDialog.getLatestDialog().dismiss()
            }
        }
        assertEquals(2, savedRuns())
    }

    @Test
    fun stoppingMeanwhileGoesStraightToTheResult() = onRiff { scenario ->
        scenario.onActivity { activity ->
            activity.endRun(isLastRight = true)
            activity.findViewById<View>(R.id.practiceStartButton).performClick()
            assertNotNull(ShadowDialog.getLatestDialog())
            pass(2_000)
        }
        assertEquals("saved once", 1, savedRuns())
    }

    @Test
    fun leavingMeanwhileStillSavesTheRun() = onRiff { scenario ->
        scenario.onActivity { it.endRun(isLastRight = true) }
        scenario.moveToState(Lifecycle.State.CREATED)
        pass(2_000)
        assertEquals("saved once", 1, savedRuns())
    }

    /** While memorizing, a phrase is read once with the tab, which ends with its last note too. */
    @Test
    fun theLastNoteOfAPhraseReadWithTheTabIsColoredToo() {
        container.setlistRepository.save(Setlist(listOf(Showpiece(riff.title, stepsDone = 3))))
        ActivityScenario.launch<MemorizeActivity>(MemorizeActivity.intentFor(application, riff.title)).use { scenario ->
            scenario.onActivity { activity ->
                fun play(isHelped: Boolean) {
                    activity.beginListening(nowMillis = 0)
                    activity.onProgress(PracticeProgress(0, ENOUGH_NOTES, 0, 0, PitchReading.SILENT), if (isHelped) 5_000 else 100)
                    activity.onProgress(PracticeProgress(ENOUGH_NOTES, ENOUGH_NOTES, ENOUGH_NOTES, 0, PitchReading.SILENT), 6_000)
                }
                activity.onHeard()
                play(isHelped = true)
                activity.showRound()
                play(isHelped = false)
                assertEquals(TabNoteStatus.HIT, activity.findViewById<TabStaffView>(R.id.memorizeTabStaffView).displayState?.noteStatuses?.last())
            }
        }
    }

    private companion object {
        /** As long as any phrase. */
        const val ENOUGH_NOTES = 50
    }
}
