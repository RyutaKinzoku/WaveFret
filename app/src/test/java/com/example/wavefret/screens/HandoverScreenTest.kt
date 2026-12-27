package com.example.wavefret.screens

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.webkit.WebView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.R
import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.LessonEditorActivity
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.TabNote
import com.example.wavefret.practice.playalong.ListenActivity
import com.example.wavefret.practice.playalong.YouTubePlayAlongPlayer
import com.example.wavefret.recording.CameraXVideoRecorder
import com.example.wavefret.recording.RecorderActivity
import com.google.common.util.concurrent.ListenableFuture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.time.Duration
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit

/** What finishes late never undoes what came after it. The orders come from the models in docs/tla. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
class HandoverScreenTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun allowTheMicrophone() = QuietMicrophone.allowIn(context as Application)

    private fun settle() = shadowOf(Looper.getMainLooper()).idle()

    /**
     * Lets a stopped sound end. Notes take no time here, so a whole lesson could
     * go by on a busy computer: only the first steps run, fewer than any lesson here takes.
     */
    private fun letStoppedSoundsEnd() {
        Thread.sleep(300)
        val mainLooper = shadowOf(Looper.getMainLooper())
        repeat(30) { if (!mainLooper.isIdle) mainLooper.runOneTask() }
    }

    private fun <T : Activity> on(intent: Intent, check: (T) -> Unit) {
        ActivityScenario.launch<T>(intent).use { scenario ->
            scenario.onActivity {
                settle()
                check(it)
            }
        }
    }

    private fun Activity.view(id: Int): View = findViewById(id)
    private fun Activity.text(id: Int): String = findViewById<TextView>(id).text.toString()

    // Hearing a lesson: docs/tla/HearLesson.tla

    private fun checkRestartedSoundCanBeStopped(activity: Activity, hearButtonId: Int) {
        val hearButton = activity.view(hearButtonId)
        repeat(3) { hearButton.performClick() }
        letStoppedSoundsEnd()
        assertEquals("the second sound still plays", context.getString(R.string.hear_lesson_stop), activity.text(hearButtonId))
        hearButton.performClick()
    }

    @Test
    fun aLessonHeardAgainAtOnceCanStillBeStopped() {
        // A long one: here notes take no time, so a short one could be over by itself
        on<PracticeActivity>(PracticeActivity.intentFor(context, "Las Mañanitas")) { checkRestartedSoundCanBeStopped(it, R.id.practiceHearButton) }
    }

    @Test
    fun soCanOneInTheEditor() {
        val lesson = Exercise("My riff", BassTunings.STANDARD, 60, List(32) { TabNote(1, it % 4) })
        on<LessonEditorActivity>(LessonEditorActivity.intentFor(context, lesson, null)) {
            checkRestartedSoundCanBeStopped(it, R.id.lessonEditorHearButton)
        }
    }

    @Test
    fun choosingAnotherLessonWhileOneSoundsShowsTheNewOne() {
        on<PracticeActivity>(PracticeActivity.intentFor(context, null)) { activity ->
            fun shownNoteCount() = activity.text(R.id.practiceNoteProgressTextView)
            val before = shownNoteCount()
            activity.view(R.id.practiceExerciseCard).performClick()
            settle()
            val sheet = ShadowDialog.getLatestDialog()
            val lessons = sheet.findViewById<RecyclerView>(R.id.exercisePickerRecyclerView)
            lessons.measure(View.MeasureSpec.makeMeasureSpec(1_000, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(9_000, View.MeasureSpec.EXACTLY))
            lessons.layout(0, 0, 1_000, 9_000)
            activity.view(R.id.practiceHearButton).performClick()
            assertEquals(context.getString(R.string.hear_lesson_stop), activity.text(R.id.practiceHearButton))
            val chosen = (0 until lessons.childCount).map(lessons::getChildAt).firstNotNullOf { row ->
                row.performClick()
                shownNoteCount().takeIf { it != before }
            }
            letStoppedSoundsEnd()

            assertEquals("the old lesson doesn't come back", chosen, shownNoteCount())
        }
    }

    // Listening to a song: docs/tla/ListenStart.tla

    /** Approves hearing the phone, whose sound then never comes, so the screen is left waiting for it. */
    private fun approveHearingThePhone(activity: Activity) {
        val webView = activity.findViewById<WebView>(R.id.songMediaWebView)
        val bridge = shadowOf(webView).getJavascriptInterface("WaveFret")
        bridge.javaClass.getMethod("onReady").apply { isAccessible = true }.invoke(bridge)
        settle()
        activity.view(R.id.listenToggleButton).performClick()
        settle()
        (ShadowDialog.getLatestDialog() as AlertDialog).getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        settle()
        val request = shadowOf(activity).nextStartedActivityForResult
        shadowOf(activity).receiveResult(request.intent, Activity.RESULT_OK, Intent())
        settle()
    }

    private fun waitForThePhone() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))
        settle()
    }

    private fun Activity.isListening() =
        window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0

    @Test
    fun nothingStartsListeningAfterThePlayerLeft() {
        val controller = Robolectric.buildActivity(ListenActivity::class.java, ListenActivity.intentFor(context, "rY0WxgSXdEE")).setup()
        approveHearingThePhone(controller.get())
        controller.pause()
        waitForThePhone()

        assertFalse(controller.get().isListening())
        controller.stop().destroy()
    }

    @Test
    fun startDoesNothingWhileThePhonesSoundIsOnItsWay() {
        on<ListenActivity>(ListenActivity.intentFor(context, "rY0WxgSXdEE")) { activity ->
            approveHearingThePhone(activity)
            val approvalDialog = ShadowDialog.getLatestDialog()
            activity.view(R.id.listenToggleButton).performClick()
            settle()
            assertTrue("no second question", approvalDialog === ShadowDialog.getLatestDialog())

            waitForThePhone()
            assertTrue("the microphone takes over", activity.isListening())
        }
    }

    // A YouTube song: docs/tla/VideoPlayer.tla

    private fun WebView.playersBridge(): Any = shadowOf(this).getJavascriptInterface("WaveFret")
    private fun Any.says(event: String) = javaClass.getMethod(event).apply { isAccessible = true }.invoke(this)

    private fun player(webView: WebView, heard: MutableList<String>) = YouTubePlayAlongPlayer(
        webView, View(context), "rY0WxgSXdEE",
        onLoading = { heard += "loading" }, onLoadFailed = { heard += "failed" }, onReady = { heard += "ready" }, onError = { heard += "error" }
    )

    @Test
    fun aSongThatLoadsAsThePlayerLeavesStaysQuiet() {
        val webView = WebView(context)
        val heard = mutableListOf<String>()
        val player = player(webView, heard)
        webView.playersBridge().says("onReady")
        player.release()
        settle()

        assertEquals(listOf("loading"), heard)
    }

    @Test
    fun whatAnOldLoadSaysIsNotTakenForTheNewOne() {
        val webView = WebView(context)
        val heard = mutableListOf<String>()
        val retryButton = View(context)
        YouTubePlayAlongPlayer(
            webView, retryButton, "rY0WxgSXdEE",
            onLoading = { heard += "loading" }, onLoadFailed = { heard += "failed" }, onReady = { heard += "ready" }, onError = { heard += "error" }
        )
        val oldBridge = webView.playersBridge()
        oldBridge.says("onLoadFailed")
        settle()
        oldBridge.says("onReady")
        retryButton.performClick()
        settle()
        assertEquals("the old player is gone", listOf("loading", "failed", "loading"), heard)

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(1))
        assertEquals("the new one still has a time limit", "failed", heard.last())
    }

    // The camera: docs/tla/CameraTakes.tla

    /** The camera's answer, which comes when the test says so. */
    private class LateCamera : ListenableFuture<ProcessCameraProvider> {
        private val listeners = mutableListOf<Runnable>()
        var isUsed = false

        fun answer() = listeners.toList().forEach(Runnable::run)

        override fun addListener(listener: Runnable, executor: Executor) {
            listeners += Runnable { executor.execute(listener) }
        }

        override fun get(): ProcessCameraProvider {
            isUsed = true
            throw IllegalStateException("no camera in tests")
        }

        override fun get(timeout: Long, unit: TimeUnit) = get()
        override fun cancel(mayInterruptIfRunning: Boolean) = false
        override fun isCancelled() = false
        override fun isDone() = true
    }

    @Test
    fun aCameraTurnedOffBeforeItWasReadyStaysOff() {
        on<RecorderActivity>(Intent(context, RecorderActivity::class.java)) { activity ->
            val camera = LateCamera()
            val recorder = CameraXVideoRecorder(context) { camera }
            recorder.startPreview(activity as LifecycleOwner, PreviewView(context), useFrontCamera = true)
            recorder.release()
            camera.answer()
            settle()

            assertFalse(camera.isUsed)
        }
    }

    @Test
    fun theCameraCannotBeFlippedDuringATake() {
        on<RecorderActivity>(Intent(context, RecorderActivity::class.java)) { activity ->
            val flipButton = activity.view(R.id.recorderFlipCameraButton)
            assertTrue(flipButton.isEnabled)
            activity.view(R.id.recorderToggleButton).performClick()
            settle()
            assertFalse(flipButton.isEnabled)

            activity.view(R.id.recorderToggleButton).performClick()
            settle()
            assertTrue(flipButton.isEnabled)
        }
    }

    @Test
    fun aTakeThatEndsByItselfIsNotShownAsStillRecording() {
        on<RecorderActivity>(Intent(context, RecorderActivity::class.java)) { activity ->
            activity.view(R.id.recorderToggleButton).performClick()
            settle()
            assertEquals(context.getString(R.string.recorder_status_recording), activity.text(R.id.recorderStatusTextView))

            activity.onVideoTakeFinished(isSaved = false, wasNewest = true)
            assertEquals(context.getString(R.string.recorder_status_idle), activity.text(R.id.recorderStatusTextView))
        }
    }

    @Test
    fun aVideoSavedLateDoesNotHideTheSoundTakeAfterIt() {
        on<RecorderActivity>(Intent(context, RecorderActivity::class.java)) { activity ->
            activity.view(R.id.recorderToggleButton).performClick()
            settle()

            activity.onVideoTakeFinished(isSaved = true, wasNewest = false)
            assertEquals(context.getString(R.string.recorder_status_recording), activity.text(R.id.recorderStatusTextView))
        }
    }
}
