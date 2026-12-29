package com.example.wavefret.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.R
import com.example.wavefret.common.appearance.AppearancePreferencesStore
import com.example.wavefret.common.appearance.TextSize
import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.LessonEditorActivity
import com.example.wavefret.practice.NotationPreference
import com.example.wavefret.practice.NoteMark
import com.example.wavefret.practice.TabStaffView
import com.example.wavefret.practice.TabTextParser
import com.example.wavefret.practice.share.SheetPainter
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/** One button for everything that can be written on a note, and all of it drawn. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class MarksScreenTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val plain = "title: Marks\ntempo: 80\nA3 A5 D5 D7 A3 A5 D5 D7 E3\nbeats: 1 1 1 1 1 1 1 1 4\nrests: 0 0 0 0 0 0 0 0 0 0\nbar: 4\n"
    private val full = plain + """
        mark: 1 repeat-start chord=F%23m7%2FC%23 lyric=cumplea%C3%B1os
        mark: 2 slap accent lyric=feliz
        mark: 3 dead
        mark: 4 full-bend chord=Am
        mark: 5 pop staccato tempo=95 chord=G lyric=te
        mark: 6 vibrato palm-mute lyric=deseamos
        mark: 7 let-ring
        mark: 8 repeat-end=3 half-bend
        mark: 9 chord=C lyric=a+ti
    """.trimIndent()

    private fun onSong(tab: String, check: (LessonEditorActivity) -> Unit) {
        val song = TabTextParser(BassTunings.STANDARD).parse(tab)
        ActivityScenario.launch<LessonEditorActivity>(LessonEditorActivity.intentFor(application, song, null)).use { it.onActivity(check) }
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun View.rowOf(mark: NoteMark): CheckBox = findViewById<ViewGroup>(R.id.marksList).children.first { it.tag == mark } as CheckBox

    @Test
    fun everythingIsWrittenBehindOneButton() = onSong(plain) { activity ->
        activity.findViewById<View>(R.id.writeMarksButton).performClick()
        idle()
        val dialog = ShadowDialog.getLatestDialog()
        val sheet = requireNotNull(dialog.window).decorView
        saveScreenshot(sheet, "marks_sheet")
        assertTrue("an open string can't be bent, this one can", sheet.rowOf(NoteMark.FULL_BEND).isEnabled)
        assertFalse("no harmonic at fret 3", sheet.rowOf(NoteMark.HARMONIC).isEnabled)
        sheet.rowOf(NoteMark.SLAP).performClick()
        sheet.rowOf(NoteMark.POP).performClick()
        assertFalse("one or the other", sheet.rowOf(NoteMark.SLAP).isChecked)
        sheet.findViewById<View>(R.id.marksRepeatStart).performClick()
        val times = sheet.findViewById<ChipGroup>(R.id.marksRepeatTimes)
        assertFalse(times.isVisible)
        sheet.findViewById<View>(R.id.marksRepeatEnd).performClick()
        assertTrue(times.isVisible)
        (times.children.first { (it as Chip).text == "×3" }).performClick()
        assertFalse("the first bar has the song's tempo", sheet.findViewById<View>(R.id.marksTempoLayout).isVisible)
        sheet.findViewById<EditText>(R.id.marksChordEditText).setText(" Am ")
        sheet.findViewById<EditText>(R.id.marksLyricEditText).setText("la")
        sheet.findViewById<View>(R.id.marksDoneButton).performClick()
        idle()

        val note = activity.lessonToHear().notes.first().notation
        assertEquals(setOf(NoteMark.POP), note.marks)
        assertEquals("Am", note.chordName)
        assertEquals("la", note.lyric)
        assertTrue(note.startsRepeat)
        assertEquals(3, note.repeatTimes)
        activity.findViewById<View>(R.id.writeUndoButton).performClick()
        assertEquals("one step back", TabTextParser(BassTunings.STANDARD).parse(plain).notes, activity.lessonToHear().notes)
    }

    @Test
    fun aBarCanStartANewKey() {
        NotationPreference(application).showsStaff = true
        onSong(plain.replace("bar: 4", "bar: 4\nkey: 2")) { activity ->
            activity.selectNote(4)
            idle()
            activity.findViewById<View>(R.id.writeMarksButton).performClick()
            idle()
            val sheet = requireNotNull(ShadowDialog.getLatestDialog().window).decorView
            val keys = sheet.findViewById<ChipGroup>(R.id.marksKeys)
            assertFalse(keys.isVisible)
            sheet.findViewById<View>(R.id.marksKeyChange).performClick()
            assertTrue(keys.isVisible)
            assertEquals("the key it is in", 2, keys.children.first { (it as Chip).isChecked }.tag)
            keys.children.first { it.tag == 5 }.performClick()
            sheet.measure(View.MeasureSpec.makeMeasureSpec(sheet.width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(sheet.height, View.MeasureSpec.EXACTLY))
            sheet.layout(0, 0, sheet.width, sheet.height)
            saveScreenshot(sheet, "marks_key")
            sheet.findViewById<View>(R.id.marksDoneButton).performClick()
            idle()

            assertEquals(5, activity.lessonToHear().notes[4].notation.keyFifths)
            saveScreenshot(activity.window.decorView, "write_key_change")
        }
        NotationPreference(application).showsStaff = false
    }

    /** Two sharps, five after a repeated part, and none at the end. */
    private val moving = "title: Moving\ntempo: 80\nkey: 2\nA2 A5 D4 A2 E2 A2 A4 E2 A2 D1 A4 A2 A3 A5 D5 A3 E2 A2 A4 E2 A2 D1 A4 A2 E2 A2 A4 E2\nbeats: ${List(28) { "1" }.joinToString(" ")}\n" +
        "rests: ${List(29) { "0" }.joinToString(" ")}\nbar: 4\nmark: 1 repeat-start\nmark: 4 repeat-end=2\nmark: 5 key=5 repeat-start chord=F%23\nmark: 12 repeat-end=2\nmark: 13 key=0\nmark: 17 key=5\nmark: 25 key=-2"

    @Test
    fun theSelectedNoteStaysInSightAroundANewKey() {
        NotationPreference(application).showsStaff = true
        for (size in listOf(TextSize.DEFAULT, TextSize.entries.last())) {
            AppearancePreferencesStore(application).textSize = size
            onSong(moving) { activity ->
                val view = activity.findViewById<TabStaffView>(R.id.lessonEditorTabStaffView)
                for (index in (0..15) + (15 downTo 0)) {
                    activity.selectNote(index)
                    idle()
                    saveScreenshot(activity.window.decorView, "key_${size.name.lowercase()}_$index")
                    assertTrue("note $index", view.xOfSlot(index) > view.firstNoteX() && view.xOfSlot(index) < view.width)
                }
            }
        }
        NotationPreference(application).showsStaff = false
    }

    /** Nothing here fails if a sign is misplaced: the picture is for looking at. */
    @Test
    fun theSheetShowsEveryKey() {
        val painter = SheetPainter(application, TabTextParser(BassTunings.STANDARD).parse(moving))
        val picture = Bitmap.createBitmap(SheetPainter.PAGE_WIDTH * 2, SheetPainter.PAGE_HEIGHT * 2, Bitmap.Config.ARGB_8888)
        picture.eraseColor(Color.WHITE)
        painter.drawPage(Canvas(picture).apply { scale(2f, 2f) }, 0)
        File("build/screenshots").apply { mkdirs() }.resolve("key_pdf.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertEquals(1, painter.pageCount)
    }

    @Test
    fun theFirstBarHasTheKeyOfTheSong() = onSong(plain) { activity ->
        activity.findViewById<View>(R.id.writeMarksButton).performClick()
        idle()
        assertFalse(requireNotNull(ShadowDialog.getLatestDialog().window).decorView.findViewById<View>(R.id.marksKeyChange).isVisible)
    }

    @Test
    fun aChordIsNamedWhileWritingAndOneTapWritesTheName() = onSong("title: Mine\ntempo: 60\nA5+D5+G4 E3\nbeats: 2 2\nrests: 0 0 0\nbar: 4") { activity ->
        val name = activity.findViewById<TextView>(R.id.writeChordNameTextView)
        assertEquals("Chord: G/D", name.text.toString())
        saveScreenshot(activity.window.decorView, "write_chord_name")
        activity.findViewById<View>(R.id.writeMarksButton).performClick()
        idle()
        val sheet = requireNotNull(ShadowDialog.getLatestDialog().window).decorView
        assertEquals("Use G/D", sheet.findViewById<TextView>(R.id.marksUseChordChip).text.toString())
        saveScreenshot(sheet, "marks_use_chord")
        sheet.findViewById<View>(R.id.marksUseChordChip).performClick()
        sheet.findViewById<View>(R.id.marksDoneButton).performClick()
        idle()
        assertEquals("G/D", activity.lessonToHear().notes.first().notation.chordName)

        activity.selectNote(1)
        assertFalse(name.isVisible)
        activity.findViewById<View>(R.id.writeMarksButton).performClick()
        idle()
        assertFalse(requireNotNull(ShadowDialog.getLatestDialog().window).decorView.findViewById<View>(R.id.marksUseChordChip).isVisible)
    }

    @Test
    fun aTempoThatMakesNoSenseIsNotWritten() = onSong(plain) { activity ->
        activity.selectNote(5)
        activity.findViewById<View>(R.id.writeMarksButton).performClick()
        idle()
        val sheet = requireNotNull(ShadowDialog.getLatestDialog().window).decorView
        sheet.findViewById<EditText>(R.id.marksTempoEditText).setText("5")
        sheet.findViewById<View>(R.id.marksDoneButton).performClick()
        idle()
        assertTrue("stays open and says why", ShadowDialog.getLatestDialog().isShowing)
        sheet.findViewById<EditText>(R.id.marksTempoEditText).setText("95")
        sheet.findViewById<View>(R.id.marksDoneButton).performClick()
        idle()

        assertEquals(95, activity.lessonToHear().notes[4].notation.tempoBpm)
    }

    @Test
    fun marksShowOnTabAndStaff() {
        for (size in listOf(TextSize.DEFAULT, TextSize.entries.last())) {
            AppearancePreferencesStore(application).textSize = size
            for (staff in listOf(false, true)) {
                NotationPreference(application).showsStaff = staff
                onSong(full) { saveScreenshot(it.window.decorView, "marks_${if (staff) "staff" else "tab"}_${size.name.lowercase()}") }
            }
        }
        NotationPreference(application).showsStaff = false
    }

    @Test
    fun marksShowOnTheSheet() {
        val painter = SheetPainter(application, TabTextParser(BassTunings.STANDARD).parse(full))
        val picture = Bitmap.createBitmap(SheetPainter.PAGE_WIDTH * 2, SheetPainter.PAGE_HEIGHT * 2, Bitmap.Config.ARGB_8888)
        picture.eraseColor(Color.WHITE)
        painter.drawPage(Canvas(picture).apply { scale(2f, 2f) }, 0)
        File("build/screenshots").apply { mkdirs() }.resolve("marks_sheet_pdf.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertEquals(1, painter.pageCount)
    }

    @Test
    fun theRepeatedPartIsHeardAgainFromTheNoteThatIsWritten() = onSong(full) { activity ->
        assertEquals(8 * 3 + 1, activity.playedOrder().lesson.noteCount)
        assertEquals(0, activity.playedOrder().writtenIndices[8])
    }
}
