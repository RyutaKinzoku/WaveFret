package com.example.wavefret.screens

import org.junit.Assert.assertFalse
import androidx.core.view.isVisible
import android.view.View
import android.app.Application
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.R
import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.LetterMemory
import com.example.wavefret.practice.Arrival
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.HitConfirmer
import com.example.wavefret.practice.LessonRhythm
import com.example.wavefret.practice.Notation
import com.example.wavefret.practice.NotationPreference
import com.example.wavefret.practice.NoteMatcher
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.PracticeDisplayFormatter
import com.example.wavefret.practice.TabNote
import com.example.wavefret.practice.TabStaffView
import com.example.wavefret.practice.TabTextParser
import com.example.wavefret.practice.WaitModePracticeSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The same lesson as tab or as notes on the staff, one tap apart. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class StaffScreenTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()

    @Before
    fun allowTheMicrophone() = QuietMicrophone.allowIn(application)

    private fun onLesson(title: String, check: (PracticeActivity) -> Unit) =
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentFor(application, title)).use { it.onActivity(check) }

    private fun PracticeActivity.text(id: Int) = findViewById<TextView>(id).text.toString()

    /** To look at: longer notes take more room, and none touch. */
    @Test
    fun notesAreAsFarApartAsTheyLast() {
        onLesson("Happy Birthday") { activity ->
            val staff = activity.findViewById<TabStaffView>(R.id.practiceTabStaffView)
            for (view in listOf("tab", "staff")) {
                staff.playheadPositionProvider = { 5.0 }
                saveScreenshot(activity.window.decorView, "in_time_$view")
                activity.findViewById<TextView>(R.id.practiceNotationButton).performClick()
            }
        }
    }

    /** To look at: signs, words and slides on short notes. */
    @Test
    fun shortNotesWithSignsDoNotTouch() {
        val notes = List(8) { TabNote(2, it, notation = Notation(chordName = "Em".takeIf { _ -> it == 1 }, lyric = "la".takeIf { _ -> it in 2..4 }), arrival = Arrival.SLIDE.takeIf { _ -> it == 6 }) }
        val lesson = Exercise("Busy", BassTunings.STANDARD, 90, notes, rhythm = LessonRhythm(List(8) { if (it == 0) 4.0 else 0.5 }, List(8) { 0.0 }))
        onLesson("Happy Birthday") { activity ->
            val staff = activity.findViewById<TabStaffView>(R.id.practiceTabStaffView)
            val state = PracticeDisplayFormatter().format(lesson, WaitModePracticeSession(lesson, NoteMatcher(), HitConfirmer()).currentProgress())
            for (inTime in listOf(true, false)) for (view in listOf("tab", "staff")) {
                staff.render(lesson, state)
                staff.playheadPositionProvider = if (inTime) ({ 1.0 }) else null
                saveScreenshot(staff, "busy_${view}_$inTime")
                staff.showsStaff = !staff.showsStaff
            }
        }
    }

    @Test
    fun theButtonSwitchesAndIsRemembered() {
        onLesson("Happy Birthday") { activity ->
            assertEquals("Show the staff", activity.text(R.id.practiceNotationButton))
            activity.findViewById<TextView>(R.id.practiceNotationButton).performClick()

            assertTrue(activity.findViewById<TabStaffView>(R.id.practiceTabStaffView).showsStaff)
            assertEquals("Show the tab", activity.text(R.id.practiceNotationButton))
            saveScreenshot(activity.window.decorView, "staff_practice_dark")
        }
        onLesson("Habanera") { assertTrue(it.findViewById<TabStaffView>(R.id.practiceTabStaffView).showsStaff) }
    }

    /** Reading is finding the note, so the screen must not say where it is before being asked. */
    @Test
    fun theStaffDoesNotGiveThePlaceAwayUntilAsked() {
        NotationPreference(application).showsStaff = true
        onLesson("Happy Birthday") { activity ->
            assertEquals("Where is it?", activity.text(R.id.practiceCurrentNoteTextView))
            assertEquals(null, activity.findViewById<TextView>(R.id.practiceCurrentNoteTextView).contentDescription)
            assertFalse("nor which string to pluck", activity.findViewById<View>(R.id.practicePluckTextView).isVisible)

            activity.findViewById<TextView>(R.id.practiceCurrentNoteTextView).performClick()
            assertEquals("G", activity.text(R.id.practiceCurrentNoteTextView))
            assertEquals("Pluck only the E string, fret 3", activity.text(R.id.practicePluckTextView))
            assertTrue(activity.findViewById<View>(R.id.practicePluckTextView).isVisible)
        }
    }

    /** Someone who grew up with Do, Re, Mi sees both names; the English one is the one to learn. */
    @Test
    @Config(sdk = [35], qualifiers = "es-w411dp-h891dp-night-xxhdpi")
    fun aSpanishSpeakerSeesBothNames() {
        onLesson("Happy Birthday") { activity ->
            assertEquals("G  Sol", activity.text(R.id.practiceCurrentNoteTextView))
            assertEquals("Toca solo la cuerda E/Mi, traste 3", activity.text(R.id.practicePluckTextView))
            assertEquals("G, Sol. Cuerda E/Mi, traste 3", activity.findViewById<TextView>(R.id.practiceCurrentNoteTextView).contentDescription)
            saveScreenshot(activity.window.decorView, "note_names_es")
        }
    }

    @Test
    @Config(sdk = [35], qualifiers = "es-w411dp-h891dp-night-xxhdpi")
    fun bothNamesStayForALetterThePlayerKnows() {
        LetterMemory(application).apply { onRight("G", today = 1); onRight("G", today = 2) }
        onLesson("Happy Birthday") { activity ->
            assertEquals("G  Sol", activity.text(R.id.practiceCurrentNoteTextView))
        }
    }

    @Test
    @Config(sdk = [35], qualifiers = "es-w411dp-h891dp-night-xxhdpi")
    fun aChordWrittenInDoReMiIsShownOnce() {
        val song = TabTextParser(BassTunings.STANDARD).parse("title: Mine\ntempo: 60\nE3+A5 E3\nbeats: 4 4\nrests: 0 0 0\nbar: 4")
        val first = song.notes.first()
        val named = song.copy(notes = listOf(first.copy(notation = first.notation.copy(chordName = "Lam"))) + song.notes.drop(1))
        AppContainer(application).importedExercisesRepository.save(named)
        onLesson("Mine") { assertEquals("Lam", it.text(R.id.practiceChordNameTextView)) }
    }

    /** A chord's name is worth knowing while reading; where to play it stays the question. */
    @Test
    fun aChordIsNamedOnTheStaffAndOnTheTab() {
        val chords = TabTextParser(BassTunings.STANDARD).parse("title: Mine\ntempo: 60\nA5+D5+G4 E0+A3+D5 E3\nbeats: 2 2 4\nrests: 0 0 0 0\nbar: 4")
        AppContainer(application).importedExercisesRepository.save(chords)
        NotationPreference(application).showsStaff = true
        onLesson("Mine") { activity ->
            assertEquals("G/D", activity.text(R.id.practiceChordNameTextView))
            assertEquals("Where is it?", activity.text(R.id.practiceCurrentNoteTextView))
            saveScreenshot(activity.window.decorView, "practice_chord_staff")
        }
        NotationPreference(application).showsStaff = false
        onLesson("Mine") { activity ->
            assertEquals("G/D", activity.text(R.id.practiceChordNameTextView))
            assertEquals("D + G + B", activity.text(R.id.practiceCurrentNoteTextView))
            saveScreenshot(activity.window.decorView, "practice_chord_tab")
        }
        onLesson("Habanera") { assertFalse("no chords, no room kept", it.findViewById<View>(R.id.practiceChordNameTextView).isVisible) }
    }

    @Test
    fun everyKindOfNoteAndRestIsDrawn() {
        NotationPreference(application).showsStaff = true
        val beats = listOf(4.0, 3.0, 1.5, 1.0, 0.5, 0.25, 0.75, 2.5, 1.0 / 3, 1.0)
        val lesson = Exercise(
            "Everything", BassTunings.STANDARD, 80,
            listOf(
                TabNote(0, 0), TabNote(0, 2), TabNote(1, 1), TabNote(2, 0), TabNote(3, 0), TabNote(3, 6), TabNote(0, 1), TabNote(1, 4), TabNote(3, 12),
                TabNote(0, 3, chordTones = listOf(TabNote(2, 0), TabNote(3, 4)))
            ),
            rhythm = LessonRhythm(beats, listOf(0.0, 1.0, 0.0, 0.5, 0.0, 0.0, 0.25, 2.0, 0.0, 0.0), beatsPerBar = 4)
        )
        AppContainer(application).importedExercisesRepository.save(lesson)
        onLesson(lesson.title) { activity ->
            val view = activity.findViewById<TabStaffView>(R.id.practiceTabStaffView)
            for (position in listOf(0, 5, 9)) {
                view.playheadPositionProvider = { position.toDouble() }
                saveScreenshot(view, "staff_everything_$position")
            }
            view.playheadPositionProvider = null
        }
    }

    @Test
    fun theTabSaysWhichStringsToPluck() {
        onLesson("Two-note chords") { activity ->
            assertEquals("Pluck E (fret 3) and A (fret 5) together, thumb on the lowest. Keep D and G quiet with a spare finger.", activity.text(R.id.practicePluckTextView))
            saveScreenshot(activity.window.decorView, "practice_pluck")
        }
    }
}
