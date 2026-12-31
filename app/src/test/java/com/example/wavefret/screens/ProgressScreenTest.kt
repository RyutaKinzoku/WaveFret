package com.example.wavefret.screens

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.MainActivity
import com.example.wavefret.R
import com.example.wavefret.settings.SettingsActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File

/** Progress is saved and restored from Settings, and the player always knows what happened. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class ProgressScreenTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val container = AppContainer(application)
    private val file by lazy { File(folder.root, "progress.zip") }

    private fun addSong(title: String) = container.importedExercisesRepository.save(container.tabTextParser.parse("title: $title\ntempo: 90\nE0 E3"))
    private fun songs() = container.importedExercisesRepository.listExercises().map { it.title }
    private fun dialog() = ShadowDialog.getLatestDialog() as AlertDialog
    private fun AlertDialog.text(): String = findViewById<TextView>(android.R.id.message)!!.text.toString()

    /** Runs what is waiting on the main thread until it holds. */
    private fun waitFor(what: String, isTrue: () -> Boolean) {
        repeat(300) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            if (isTrue()) return
            Thread.sleep(10)
        }
        throw AssertionError("Never: $what")
    }

    private fun waitForDialog(title: Int) = waitFor(application.getString(title)) {
        (ShadowDialog.getLatestDialog() as? AlertDialog)?.takeIf { it.isShowing }
            ?.findViewById<TextView>(androidx.appcompat.R.id.alertTitle)?.text == application.getString(title)
    }

    /** Presses a button and answers the phone's own file screen with [file]. */
    private fun choose(activity: SettingsActivity, button: Int, uri: Uri? = Uri.fromFile(file)): Intent {
        activity.findViewById<View>(button).performClick()
        val request = shadowOf(activity).nextStartedActivityForResult
        shadowOf(activity).receiveResult(request.intent, if (uri == null) Activity.RESULT_CANCELED else Activity.RESULT_OK, Intent().setData(uri))
        return request.intent
    }

    private fun onSettings(check: (SettingsActivity) -> Unit) {
        ActivityScenario.launch(SettingsActivity::class.java).use { it.onActivity(check) }
    }

    @Test
    fun savingSaysWhatIsInTheFileOnceItHasReadItBack() = onSettings { activity ->
        addSong("My song")

        val request = choose(activity, R.id.settingsSaveProgressButton)
        waitForDialog(R.string.progress_saved_title)

        assertEquals(Intent.ACTION_CREATE_DOCUMENT, request.action)
        assertTrue(request.getStringExtra(Intent.EXTRA_TITLE)!!.matches(Regex("WaveFret \\d{4}-\\d{2}-\\d{2}\\.zip")))
        assertTrue(dialog().text(), application.getString(R.string.progress_contents, 1, 0) in dialog().text())
        assertTrue(file.length() > 0)
        saveScreenshot(dialog().window!!.decorView, "progress_saved_dark")
    }

    @Test
    fun restoringAsksFirstAndThenStartsAgainFromHome() = onSettings { activity ->
        addSong("Saved song")
        choose(activity, R.id.settingsSaveProgressButton)
        waitForDialog(R.string.progress_saved_title)
        container.importedExercisesRepository.delete("Saved song")
        addSong("Later song")

        choose(activity, R.id.settingsRestoreProgressButton)
        waitForDialog(R.string.progress_restore_question)
        assertEquals("Nothing changes before the answer", listOf("Later song"), songs())
        saveScreenshot(dialog().window!!.decorView, "progress_restore_dark")
        dialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        waitFor("restored") { songs() == listOf("Saved song") && activity.isFinishing }

        val home = shadowOf(application).nextStartedActivity ?: shadowOf(activity).nextStartedActivity
        assertEquals(MainActivity::class.java.name, home.component?.className)
        assertTrue(home.flags and Intent.FLAG_ACTIVITY_CLEAR_TASK != 0)
    }

    @Test
    fun sayingNoKeepsEverything() = onSettings { activity ->
        choose(activity, R.id.settingsSaveProgressButton)
        waitForDialog(R.string.progress_saved_title)
        addSong("Later song")

        choose(activity, R.id.settingsRestoreProgressButton)
        waitForDialog(R.string.progress_restore_question)
        dialog().getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
        shadowOf(android.os.Looper.getMainLooper()).idle()

        assertEquals(listOf("Later song"), songs())
        assertTrue(!activity.isFinishing)
    }

    @Test
    fun anotherFileIsExplainedAndNothingChanges() = onSettings { activity ->
        addSong("My song")
        file.writeText("A photo")

        choose(activity, R.id.settingsRestoreProgressButton)
        waitForDialog(R.string.progress_failed_title)

        assertEquals(application.getString(R.string.progress_not_ours), dialog().text())
        assertEquals(listOf("My song"), songs())
    }

    @Test
    fun aFileThatCannotBeWrittenIsNeverCalledSaved() = onSettings { activity ->
        choose(activity, R.id.settingsSaveProgressButton, Uri.fromFile(File(folder.root, "missing/progress.zip")))
        waitForDialog(R.string.progress_failed_title)

        assertEquals(application.getString(R.string.progress_save_failed), dialog().text())
    }

    @Test
    fun leavingTheFileScreenDoesNothing() = onSettings { activity ->
        choose(activity, R.id.settingsSaveProgressButton, uri = null)
        choose(activity, R.id.settingsRestoreProgressButton, uri = null)
        shadowOf(android.os.Looper.getMainLooper()).idle()

        assertNull(ShadowDialog.getLatestDialog())
    }

    @Test
    fun aRestoreThePhoneInterruptedIsUndoneAtTheNextStart() {
        val root = File(container.appStorageDirectoryProvider.baseDirectoryPath())
        addSong("My song")
        File(root, "restore/leaving/files").mkdirs()
        assertTrue(File(root, "imported_tabs").renameTo(File(root, "restore/leaving/files/imported_tabs")))

        com.example.wavefret.WaveFretApplication.undoUnfinishedRestore(application)

        assertEquals(listOf("My song"), songs())
        assertNotNull(root.listFiles())
    }

    @Test
    fun bothButtonsAreInSettings() = showSection("progress_settings_dark")

    @Test
    @Config(qualifiers = "es-rMX-w360dp-h640dp-night-xhdpi", fontScale = 1.5f)
    fun theyFitASmallPhoneInSpanishWithLargeText() = showSection("progress_settings_es_small")

    private fun showSection(screenshot: String) = onSettings { activity ->
        val save = activity.findViewById<View>(R.id.settingsSaveProgressButton)
        val restore = activity.findViewById<View>(R.id.settingsRestoreProgressButton)
        activity.findViewById<View>(R.id.settingsScrollView).scrollTo(0, restore.bottom)
        saveScreenshot(activity.window.decorView, screenshot)
        for (button in listOf(save, restore)) {
            assertTrue(button.height >= 48 * activity.resources.displayMetrics.density)
            assertEquals("Cut off", 0, (button as TextView).layout.let { layout -> (0 until layout.lineCount).sumOf(layout::getEllipsisCount) })
        }
    }
}
