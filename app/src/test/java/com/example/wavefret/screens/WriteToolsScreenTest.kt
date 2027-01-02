package com.example.wavefret.screens

import android.app.Application
import android.os.Looper
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.R
import com.example.wavefret.common.appearance.AppearancePreferencesStore
import com.example.wavefret.common.appearance.TextSize
import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.Arrival
import com.example.wavefret.practice.LessonEditorActivity
import com.example.wavefret.practice.NotationPreference
import com.example.wavefret.practice.NotePlaceTexts
import com.example.wavefret.practice.TabTextParser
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
import org.robolectric.shadows.ShadowToast

/** Slides, repeated bars, triplets and key signatures while writing a song. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class WriteToolsScreenTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val parser = TabTextParser(BassTunings.STANDARD)

    private fun onNewSong(check: (LessonEditorActivity) -> Unit) {
        ActivityScenario.launch<LessonEditorActivity>(LessonEditorActivity.intentForNewSong(application)).use { it.onActivity(check) }
    }

    private fun onSong(tab: String, check: (LessonEditorActivity) -> Unit) {
        ActivityScenario.launch<LessonEditorActivity>(LessonEditorActivity.intentFor(application, parser.parse(tab), null)).use { it.onActivity(check) }
    }

    private fun LessonEditorActivity.click(id: Int) {
        findViewById<View>(id).performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun LessonEditorActivity.chip(groupId: Int, label: String): Chip {
        val group = findViewById<ChipGroup>(groupId)
        return (0 until group.childCount).map { group.getChildAt(it) as Chip }.first { it.text == label }
    }

    @Test
    fun aSlideIsOneTap() = onNewSong { activity ->
        assertFalse("nothing to slide from", activity.findViewById<View>(R.id.writeSlideChip).isVisible)
        activity.chip(R.id.writeFretChipGroup, "3").performClick()
        activity.click(R.id.writeAddNoteButton)
        val slide = activity.findViewById<Chip>(R.id.writeSlideChip)
        activity.click(R.id.writeSlideChip)
        assertFalse("the same fret", slide.isChecked)
        assertTrue("other frets" in activity.findViewById<TextView>(com.google.android.material.R.id.snackbar_text).text)

        activity.chip(R.id.writeFretChipGroup, "5").performClick()
        activity.click(R.id.writeSlideChip)
        saveScreenshot(activity.window.decorView, "write_slide_tab")
        assertTrue(slide.isChecked)
        assertEquals(Arrival.SLIDE, activity.lessonToHear().arrivalAt(1))
        activity.click(R.id.writeHammerChip)
        assertFalse(slide.isChecked)
        assertEquals(Arrival.HAMMER, activity.lessonToHear().arrivalAt(1))
    }

    @Test
    fun aBarIsRepeatedAndTheScreenSaysWhere() = onNewSong { activity ->
        val copyButton = activity.findViewById<android.view.View>(R.id.writeCopyBarButton)
        assertFalse("nothing to repeat yet, so one button less", copyButton.isVisible)
        repeat(3) { activity.click(R.id.writeAddNoteButton) }
        assertTrue(copyButton.isVisible)
        activity.click(R.id.writeCopyBarButton)

        assertEquals(8, activity.lessonToHear().noteCount)
        assertEquals("Copied to the end as bar 2.", ShadowToast.getTextOfLatestToast())
        assertEquals(4, activity.selectedNoteIndex)
    }

    @Test
    fun aForgottenBarIsAddedAndFilledInItsPlace() = onSong("title: Mine\ntempo: 60\nA3 A5 D3 D5\nbeats: 2 2 2 2\nrests: 0 0 0 0 0\nbar: 4") { activity ->
        activity.click(R.id.lessonEditorNotationButton)
        activity.click(R.id.writeBarAfterButton)
        assertEquals(listOf(4.0), activity.lessonToHear().rhythm!!.rests[2])
        val help = activity.findViewById<TextView>(R.id.writeHelpTextView).text.toString()
        assertTrue(help, "empty bar" in help)
        saveScreenshot(activity.window.decorView, "write_empty_bar")

        activity.click(R.id.writeAddNoteButton)
        assertEquals(listOf(2.0), activity.lessonToHear().rhythm!!.rests[3])
        saveScreenshot(activity.window.decorView, "write_empty_bar_half_full")
        activity.click(R.id.writeUndoButton)
        activity.click(R.id.writeUndoButton)
        activity.click(R.id.writeBarBeforeButton)
        assertEquals(listOf(4.0), activity.lessonToHear().rhythm!!.rests[0])
        assertFalse("the bar is what is filled", activity.findViewById<View>(R.id.writeFirstNoteButton).isVisible)
    }

    @Test
    fun theEmptyBarIsStillFilledAfterTurningThePhone() {
        val song = parser.parse("title: Mine\ntempo: 60\nA3 D3\nbeats: 4 4\nrests: 0 0 0\nbar: 4")
        ActivityScenario.launch<LessonEditorActivity>(LessonEditorActivity.intentFor(application, song, null)).use { scenario ->
            scenario.onActivity { it.click(R.id.writeBarAfterButton) }
            scenario.recreate()
            scenario.onActivity { activity ->
                activity.click(R.id.writeAddNoteButton)
                assertEquals(3, activity.lessonToHear().noteCount)
                assertEquals("the last bar stays in place", 8.0, com.example.wavefret.practice.LessonTimeline(activity.lessonToHear()).noteStartBeat(2), 1e-6)
            }
        }
    }

    @Test
    fun aNoteGoesBeforeTheFirst() = onNewSong { activity ->
        activity.click(R.id.writeFirstNoteButton)

        assertEquals(2, activity.lessonToHear().noteCount)
        assertEquals(0, activity.selectedNoteIndex)
    }

    @Test
    fun aTripletIsASwitchBesideTheLengths() = onNewSong { activity ->
        val triplet = activity.findViewById<Chip>(R.id.writeTripletChip)
        activity.chip(R.id.writeLengthChipGroup, "Eighth").performClick()
        activity.click(R.id.writeTripletChip)
        assertTrue(triplet.isChecked)
        assertTrue("the length stays chosen", activity.chip(R.id.writeLengthChipGroup, "Eighth").isChecked)
        assertEquals(1.0 / 3, activity.lessonToHear().rhythm!!.noteBeats.single(), 1e-9)

        activity.chip(R.id.writeLengthChipGroup, "Half").performClick()
        assertFalse(triplet.isEnabled)
        assertFalse(triplet.isChecked)
    }

    @Test
    fun whatIsChosenOnceIsFoldedAway() = onNewSong { activity ->
        val settings = activity.findViewById<View>(R.id.writeSettingsPanel)
        assertFalse(settings.isVisible)
        assertEquals("My song · 4/4 · 80 BPM", activity.findViewById<TextView>(R.id.writeSettingsButton).text.toString())
        activity.click(R.id.writeSettingsButton)
        assertTrue(settings.isVisible)
        activity.chip(R.id.writeKeyChipGroup, "1 ♯").performClick()
        assertEquals(1, activity.lessonToHear().keyFifths)
        saveScreenshot(activity.window.decorView, "write_settings")
        activity.click(R.id.writeSettingsButton)
        assertFalse(settings.isVisible)

        activity.findViewById<EditText>(R.id.lessonEditorTempoEditText).setText("")
        activity.click(R.id.lessonEditorSaveButton)
        assertTrue("it opens to show what is wrong", settings.isVisible)
    }

    /** The bars a player couldn't copy before: rests in a row, and a chord that slides twelve frets up in G. */
    @Test
    fun theBarsFromPaperAreDrawn() {
        val songs = mapOf(
            "rests" to "E0 G6 E0\nbeats: 1 0.5 1\nrests: 0 0.5 1+2 0\nbar: 4",
            "chord_slide" to "key: 1\nA5+D5+G4 /A17+D17+G16 A5 ^A7 /A3\nbeats: 4 3 1 0.5 0.5\nrests: 0 0 0 0 0 0\nbar: 4",
            "triplets" to "key: -3\nA1 A3 A5 A6 A5 A3 A1\nbeats: ${List(6) { 1.0 / 3 }.joinToString(" ")} 6\nrests: 0 0 0 0 0 0 0 0\nbar: 4"
        )
        for (staff in listOf(false, true)) {
            NotationPreference(application).showsStaff = staff
            for ((name, tab) in songs) onSong(tab) { activity ->
                saveScreenshot(activity.findViewById(R.id.lessonEditorTabStaffView), "paper_${name}_${if (staff) "staff" else "tab"}")
            }
        }
    }

    @Test
    fun thePlayerIsToldNotToPluck() {
        fun said(tab: String) = parser.parse(tab).let { NotePlaceTexts.howToPlay(application.resources, it, 1) }

        assertEquals("Slide to fret 7 without plucking again.", said("A5 /A7"))
        assertEquals("Slide to A17 + D17 + G16 without plucking again.", said("A5+D5+G4 /A17+D17+G16"))
        assertEquals("Hammer a finger down on fret 2 without plucking.", said("A0 ^A2"))
        assertEquals("Pull the finger off without plucking, so that fret 3 sounds.", said("A5 ^A3"))
        assertEquals("Pull the finger off without plucking, so that the open string sounds.", said("A2 ^A0"))
        assertEquals("Pluck only the A string, fret 7", said("A5 A7"))
        assertEquals("Pluck only the open D string", said("A5 D0"))
    }

    @Test
    @Config(qualifiers = "es-rMX-w360dp-h640dp-notnight-xxhdpi")
    fun theToolsFitInSpanishWithTheLargestText() {
        AppearancePreferencesStore(application).textSize = TextSize.entries.last()
        onSong("A5 /A7\nbeats: 1 1\nrests: 0 0 0\nbar: 4") { activity ->
            activity.click(R.id.writeAddNoteButton)
            val list = activity.findViewById<View>(R.id.lessonEditorNotesRecyclerView)
            list.scrollBy(0, 700)
            saveScreenshot(activity.window.decorView, "write_tools_es_largest")
        }
    }
}
