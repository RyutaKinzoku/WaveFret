package com.example.wavefret.screens

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.R
import com.example.wavefret.eartraining.EarTrainingActivity
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.chords.ChordsActivity
import com.example.wavefret.practice.neck.NeckActivity
import com.example.wavefret.practice.neck.NeckQuestionKind
import com.example.wavefret.practice.reading.ReadingActivity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** A screen says it listens only while the microphone is on. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class MicrophoneOffScreenTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()

    @Before
    fun allowTheMicrophone() = QuietMicrophone.allowIn(application)

    private inline fun <reified A : Activity> on(intent: Intent = Intent(application, A::class.java), noinline check: (A) -> Unit) {
        ActivityScenario.launch<A>(intent).use { it.onActivity(check) }
    }

    private fun Activity.assertSays(id: Int, message: Int) = assertEquals(getString(message), findViewById<TextView>(id).text.toString())
    private fun Activity.click(id: Int) = findViewById<View>(id).performClick()

    @Test
    fun theChordCheckStopsSayingItListens() = on<ChordsActivity> { activity ->
        for (stop in listOf(R.id.chordsCheckButton, R.id.chordsHearButton)) {
            activity.click(R.id.chordsCheckButton)
            activity.assertSays(R.id.chordsResultTextView, R.string.chords_listening)
            activity.click(stop)
            activity.assertSays(R.id.chordsResultTextView, R.string.chords_check_hint)
        }
    }

    @Test
    fun readingStopsAskingForTheNote() = on<ReadingActivity> { activity ->
        activity.click(R.id.readingListenButton)
        activity.assertSays(R.id.readingFeedbackTextView, R.string.reading_play_it)
        activity.click(R.id.readingListenButton)
        activity.assertSays(R.id.readingFeedbackTextView, R.string.reading_start_hint)
    }

    @Test
    fun theNeckAsksForNothingToBePlayedWhileItDoesNotListen() = on<NeckActivity> { activity ->
        activity.click(R.id.neckListenButton)
        assertEquals(activity.getString(R.string.reading_stop), activity.findViewById<TextView>(R.id.neckListenButton).text.toString())
        activity.click(R.id.neckListenButton)
        assertEquals(activity.getString(R.string.reading_start), activity.findViewById<TextView>(R.id.neckListenButton).text.toString())
        repeat(20) {
            org.junit.Assert.assertNotEquals(NeckQuestionKind.FIND, activity.question.kind)
            activity.showNext()
        }
    }

    @Test
    fun earTrainingStopsSayingItListensWhenTheNotesPlayAgain() = on<EarTrainingActivity> { activity ->
        activity.click(R.id.earTrainingPlayBackModeButton)
        activity.click(R.id.earTrainingPlayButton)
        runBlocking { activity.onQuestionHeard() }
        activity.assertSays(R.id.earTrainingListeningTextView, R.string.ear_training_listening)
        activity.click(R.id.earTrainingPlayButton)
        activity.assertSays(R.id.earTrainingListeningTextView, R.string.ear_training_tap_play)
    }

    @Test
    fun hearingALessonIsNotListeningToThePlayer() = on<PracticeActivity>(PracticeActivity.intentFor(application, "Las Mañanitas")) { activity ->
        val mainLooper = shadowOf(Looper.getMainLooper())
        mainLooper.idle()
        activity.click(R.id.practiceHearButton)
        val hearButton = activity.findViewById<android.widget.TextView>(R.id.practiceHearButton)
        // Sound takes no time here, so the lesson may end before all the steps are taken
        repeat(200) {
            if (hearButton.text != activity.getString(R.string.hear_lesson_stop)) return@repeat
            activity.assertSays(R.id.practiceFeedbackTextView, R.string.practice_feedback_hearing)
            if (mainLooper.isIdle) Thread.sleep(2) else mainLooper.runOneTask()
        }
    }
}
