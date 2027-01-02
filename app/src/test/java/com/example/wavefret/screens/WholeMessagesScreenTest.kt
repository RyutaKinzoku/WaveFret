package com.example.wavefret.screens

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.graphics.Rect
import android.os.Looper
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.R
import com.example.wavefret.common.appearance.AppearancePreferencesStore
import com.example.wavefret.common.appearance.TextSize
import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.LessonEditorActivity
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.TabTextParser
import com.google.android.material.textfield.TextInputLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/** What went wrong can be read to the last word, also on a small phone, in Spanish, with the largest text. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "es-rMX-w320dp-h640dp-night-xhdpi")
class WholeMessagesScreenTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val parser = TabTextParser(BassTunings.STANDARD)
    private val twoNotes = "title: Mine\ntempo: 60\nA3 D5\nbeats: 4 4\nrests: 0 0 0\nbar: 4"

    @Before
    fun withTheLargestText() {
        AppearancePreferencesStore(application).textSize = TextSize.entries.last()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun <A : Activity> on(intent: Intent, check: (A) -> Unit) {
        ActivityScenario.launch<A>(intent).use { it.onActivity(check) }
    }

    private fun onEditor(check: (LessonEditorActivity) -> Unit) =
        on(LessonEditorActivity.intentFor(application, parser.parse(twoNotes), null), check)

    /** Checks that all of a view is on the screen, not behind another part of it or past its edge. */
    private fun assertWhole(view: View) {
        val visible = Rect()
        assertTrue("on screen", view.getGlobalVisibleRect(visible))
        assertEquals("height shown", view.height, visible.height())
    }

    private fun Activity.assertMessage(expected: Int, screenshotName: String) {
        idle()
        saveScreenshot(window.decorView, screenshotName)
        val message = findViewById<TextView>(com.google.android.material.R.id.snackbar_text)
        assertNotNull("a message the phone doesn't shorten", message)
        assertEquals(getString(expected), message.text.toString())
        val lines = message.layout
        assertEquals("cut", 0, lines.getEllipsisCount(lines.lineCount - 1))
        assertEquals("cut", message.text.length, lines.getLineEnd(lines.lineCount - 1))
        assertTrue("every line fits", lines.height <= message.height)
        assertWhole(message)
    }

    private fun Activity.assertError(layout: TextInputLayout, expected: String, screenshotName: String) {
        idle()
        saveScreenshot(window.decorView, screenshotName)
        assertEquals(expected, layout.error.toString())
        assertWhole(layout)
    }

    @Test
    fun whyNotesCannotBeTied() = onEditor { activity ->
        activity.findViewById<View>(R.id.writeTieButton).performClick()
        activity.assertMessage(R.string.write_tie_impossible, "message_tie")
    }

    @Test
    fun whyANoteCannotBeSlidTo() = onEditor { activity ->
        activity.findViewById<View>(R.id.writeSlideChip).performClick()
        activity.assertMessage(R.string.write_slide_impossible, "message_slide")
    }

    @Test
    fun whyANoteCannotBeHammered() = onEditor { activity ->
        activity.findViewById<View>(R.id.writeHammerChip).performClick()
        activity.assertMessage(R.string.write_hammer_impossible, "message_hammer")
    }

    @Test
    fun aMissingTitle() = onEditor { activity ->
        activity.findViewById<EditText>(R.id.lessonEditorTitleEditText).setText("")
        activity.findViewById<View>(R.id.lessonEditorSaveButton).performClick()
        activity.assertError(activity.findViewById(R.id.lessonEditorTitleLayout), activity.getString(R.string.lesson_editor_title_required), "message_title")
    }

    @Test
    fun aTempoOutOfRange() = onEditor { activity ->
        activity.findViewById<EditText>(R.id.lessonEditorTempoEditText).setText("5")
        activity.findViewById<View>(R.id.lessonEditorSaveButton).performClick()
        activity.assertError(activity.findViewById(R.id.lessonEditorTempoLayout), activity.getString(R.string.lesson_editor_tempo_invalid), "message_tempo")
    }

    @Test
    fun whyASongOfDeadNotesCannotBePractised() {
        shadowOf(application).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
        val song = parser.parse("title: Muted\ntempo: 60\nA3 D5\nbeats: 2 2\nrests: 0 0 0\nbar: 4\nmark: 1 dead\nmark: 2 dead")
        AppContainer(application).importedExercisesRepository.save(song)
        on<PracticeActivity>(PracticeActivity.intentFor(application, "Muted")) { activity ->
            activity.findViewById<View>(R.id.practiceStartButton).performClick()
            activity.assertMessage(R.string.practice_only_dead_notes, "message_dead_notes")
        }
    }

    @Test
    fun aTempoChangeOutOfRange() = onEditor { activity ->
        activity.selectNote(1)
        activity.findViewById<View>(R.id.writeMarksButton).performClick()
        idle()
        val sheet = requireNotNull(ShadowDialog.getLatestDialog().window).decorView
        sheet.findViewById<EditText>(R.id.marksTempoEditText).setText("5")
        sheet.findViewById<View>(R.id.marksDoneButton).performClick()
        idle()
        saveScreenshot(sheet, "message_marks_tempo")
        val layout = sheet.findViewById<TextInputLayout>(R.id.marksTempoLayout)
        assertEquals(activity.getString(R.string.marks_tempo_error, 20, 300), layout.error.toString())
        assertWhole(layout)
    }

    /** The keyboard takes half the screen, and the wrong field is the one being typed in. */
    @Test
    @Config(qualifiers = "es-rMX-w360dp-h480dp-night-xhdpi")
    fun anErrorInTheFieldBeingTypedIn() {
        for ((field, layout, typed) in listOf(
            Triple(R.id.lessonEditorTitleEditText, R.id.lessonEditorTitleLayout, ""),
            Triple(R.id.lessonEditorTempoEditText, R.id.lessonEditorTempoLayout, "5")
        )) onEditor { activity ->
            activity.findViewById<View>(R.id.writeSettingsPanel).visibility = View.VISIBLE
            idle()
            activity.findViewById<EditText>(field).requestFocus()
            activity.findViewById<EditText>(field).setText(typed)
            idle()
            activity.findViewById<View>(R.id.lessonEditorSaveButton).performClick()
            val message = if (typed.isEmpty()) R.string.lesson_editor_title_required else R.string.lesson_editor_tempo_invalid
            activity.assertError(activity.findViewById(layout), activity.getString(message), "message_keyboard_$layout")
        }
    }
}
