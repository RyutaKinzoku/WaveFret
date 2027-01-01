package com.example.wavefret.screens

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.MainActivity
import com.example.wavefret.R
import com.example.wavefret.common.audio.PluckedStringSynthesizer
import com.example.wavefret.common.music.DailyTuningCheck
import com.example.wavefret.common.music.NoteMapper
import com.example.wavefret.common.player.SoreHandsNote
import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.eartraining.EarTrainingActivity
import com.example.wavefret.practice.PitchReading
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.PracticeProgress
import com.example.wavefret.practice.chords.ChordsActivity
import com.example.wavefret.practice.daily.DayState
import com.example.wavefret.practice.reading.ReadingActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast

/** The bass was played today, whichever screen it was played on. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class DayCountsScreenTest {

    /** The note about sore hands is only said on the first day. */
    @Before
    fun afterTheFirstDay() {
        SoreHandsNote(ApplicationProvider.getApplicationContext()).isShownOn(0L)
    }

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val container = AppContainer(application)
    private val today = LocalDay.of(System.currentTimeMillis())

    @Before
    fun getReady() {
        QuietMicrophone.allowIn(application)
        DailyTuningCheck(application).markDone(today)
        com.example.wavefret.practice.neck.DailyNeckRound(application).markDone(today)
    }

    private inline fun <reified A : Activity> on(intent: Intent = Intent(application, A::class.java), noinline check: (A) -> Unit) {
        ActivityScenario.launch<A>(intent).use { it.onActivity(check) }
    }

    private fun notesToday(): Int = container.playedNotes.notesOn(today)

    @Test
    fun aNoteReadRightCounts() = on<ReadingActivity> { activity ->
        val midi = activity.shownNote.let { it.notes.single().expectedFrequencyHz(it.tuning) }
        repeat(8) { activity.onPitch(midi) }
        assertEquals(2, notesToday())
    }

    @Test
    fun aNoteRecognizedByEarCountsAndAWrongOneDoesNot() = on<EarTrainingActivity> { activity ->
        repeat(6) {
            val before = notesToday()
            activity.findViewById<ViewGroup>(R.id.earTrainingChoiceGroup).getChildAt(0).performClick()
            val isRight = activity.findViewById<TextView>(R.id.earTrainingFeedbackTextView).text.startsWith("Right")
            assertEquals(before + if (isRight) 2 else 0, notesToday())
            activity.findViewById<View>(R.id.earTrainingNextButton).performClick()
        }
    }

    @Test
    fun aRightChordCountsOnce() = on<ChordsActivity> { activity ->
        val sound = PluckedStringSynthesizer().pluckTogether(listOf(31, 38).map(NoteMapper::frequencyOf), 8192, 44100)
        repeat(6) { activity.onSound(sound.copyOfRange(4096, 8192).map { it * 0.3f }.toFloatArray(), 44100) }
        assertEquals(2, notesToday())
    }

    @Test
    fun aRunStoppedEarlyCountsItsRightNotesAndSaysWhenTheDayCounts() = on<PracticeActivity>(PracticeActivity.intentFor(application, "Habanera")) { activity ->
        val lesson = container.allExercises().first { it.title == "Habanera" }
        activity.findViewById<View>(R.id.practiceStartButton).performClick()
        for (hits in 1..12) activity.onProgress(lesson, PracticeProgress(hits, lesson.noteCount, hits, 0, PitchReading.SILENT))
        activity.findViewById<View>(R.id.practiceStartButton).performClick()
        assertEquals(12, notesToday())
        assertNull(ShadowToast.getTextOfLatestToast())

        activity.findViewById<View>(R.id.practiceStartButton).performClick()
        for (hits in 1..9) activity.onProgress(lesson, PracticeProgress(hits, lesson.noteCount, hits, 0, PitchReading.SILENT))
        activity.findViewById<View>(R.id.practiceStartButton).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("Today counts for your streak.", ShadowToast.getTextOfLatestToast())
        assertEquals(DayState.COUNTED, container.today().state)
        assertEquals("no run was finished", emptyList<Any>(), container.practiceResultsRepository.listResults())
    }

    /** Playing nothing until the end is not practice, however short the lesson. */
    @Test
    fun aRunWithoutOneRightNoteDoesNotCount() = on<PracticeActivity>(PracticeActivity.intentFor(application, "Habanera")) { activity ->
        val lesson = container.allExercises().first { it.title == "Habanera" }
        activity.onPracticeCompleted(
            lesson, com.example.wavefret.practice.progression.PracticeMode.TEMPO,
            PracticeProgress(lesson.noteCount, lesson.noteCount, 0, lesson.noteCount, PitchReading.SILENT)
        )
        assertEquals(DayState.NOTHING_YET, container.today().state)
    }

    @Test
    fun aDayOfSkillsKeepsTheStreakAndHomeSaysSo() {
        container.playedNotes.add(today - 1, 30)
        container.playedNotes.add(today, 30)
        on<MainActivity> { activity ->
            assertEquals("2", activity.findViewById<TextView>(R.id.homeStreakValueTextView).text)
            assertEquals("Streak safe today. Next: Counting rests.", activity.findViewById<TextView>(R.id.homeDailyDetailTextView).text)
            saveScreenshot(activity.window.decorView, "home_counted_dark")
        }
    }

    /** The full day is remembered, since the plan of a past day can't be made again. */
    @Test
    fun theRunThatEndsTheDayMakesItAFullOne() {
        val before = container.dailySet()
        for (title in listOf("Open strings", "Jingle Bells (part)", "Jingle Bells (part)", "Jingle Bells (part)")) record(title)
        assertEquals(false, container.dailyStepSince(before).isDayDone)
        assertEquals(emptySet<Long>(), container.playedNotes.fullDays)

        record(com.example.wavefret.practice.daily.DailySet.JAM_TITLE)
        assertEquals(true, container.dailyStepSince(before).isDayDone)
        assertEquals(setOf(today), container.playedNotes.fullDays)
        assertEquals(1, container.today().fullDays)
    }

    /** The rule is where a worried player looks: on the number itself. */
    @Test
    fun touchingTheStreakExplainsHowToKeepIt() {
        record("Open strings", daysAgo = 1)
        record("Open strings", daysAgo = 3)
        on<MainActivity> { activity ->
            assertEquals("One lesson keeps your streak. First: Counting rests.", activity.findViewById<TextView>(R.id.homeDailyDetailTextView).text)
            val streak = activity.findViewById<View>(R.id.homeStreakStat)
            assertEquals("2-day streak. How to keep it", streak.contentDescription)
            org.junit.Assert.assertTrue("easy to touch", streak.height >= 48 * activity.resources.displayMetrics.density)
            streak.performClick()
            val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog() as androidx.appcompat.app.AlertDialog
            shadowOf(Looper.getMainLooper()).idle()
            val text = dialog.findViewById<TextView>(android.R.id.message)?.text.toString()
            for (part in listOf("one lesson or jam", "about 20 right notes", "A warm-up is enough", "one day in any seven", "You've used it", "tuner")) {
                org.junit.Assert.assertTrue("$part in $text", part in text)
            }
            saveScreenshot(dialog.window!!.decorView, "streak_rule_dark")
            saveScreenshot(activity.window.decorView, "home_streak_help_dark")
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick()
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(PracticeActivity::class.java.name, shadowOf(activity).nextStartedActivity.component?.className)
        }
    }

    @Test
    fun theRuleSaysWhenTheDayOffIsLeft() {
        record("Open strings", daysAgo = 1)
        on<MainActivity> { activity ->
            activity.findViewById<View>(R.id.homeStreakStat).performClick()
            val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog() as androidx.appcompat.app.AlertDialog
            org.junit.Assert.assertTrue("You still have it" in dialog.findViewById<TextView>(android.R.id.message)?.text.toString())
        }
    }

    private fun record(title: String, daysAgo: Int = 0) = container.practiceResultsRepository.record(
        com.example.wavefret.practice.progression.PracticeResult(
            title, com.example.wavefret.practice.progression.PracticeMode.TEMPO, 100, 11, 0,
            System.currentTimeMillis() - java.util.concurrent.TimeUnit.DAYS.toMillis(daysAgo.toLong())
        )
    )
}
