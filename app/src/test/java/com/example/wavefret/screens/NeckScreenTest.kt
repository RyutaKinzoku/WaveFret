package com.example.wavefret.screens

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.MainActivity
import com.example.wavefret.R
import com.example.wavefret.common.audio.Chime
import com.example.wavefret.common.audio.ChimePlayer
import com.example.wavefret.common.music.DailyTuningCheck
import com.example.wavefret.common.music.NoteMapper
import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.neck.DailyNeckRound
import com.example.wavefret.practice.neck.NeckActivity
import com.example.wavefret.practice.neck.NeckLevel
import com.example.wavefret.practice.neck.NeckPlaces
import com.example.wavefret.practice.neck.NeckQuestionKind
import com.example.wavefret.practice.neck.NeckStore
import com.example.wavefret.practice.neck.PlaceMemory
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult
import com.example.wavefret.settings.SettingsActivity
import com.example.wavefret.tuner.TunerActivity
import com.google.android.material.materialswitch.MaterialSwitch
import java.time.Duration
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Learning which note is at each fret, on its own and as the first minute of the day. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class NeckScreenTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val container = AppContainer(application)
    private val today = LocalDay.of(System.currentTimeMillis())
    private val chimes = mutableListOf<Chime>()
    private val dailyIntent get() = NeckActivity.dailyIntent(application)

    @Before
    fun getReady() {
        ChimePlayer.onPlay = { chimes += it }
        QuietMicrophone.allowIn(application)
    }

    @After
    fun stopHearingChimes() { ChimePlayer.onPlay = {} }

    private inline fun <reified A : Activity> on(intent: Intent = Intent(application, A::class.java), noinline check: (A) -> Unit) {
        ActivityScenario.launch<A>(intent).use { it.onActivity(check) }
    }

    private fun Activity.text(id: Int) = findViewById<TextView>(id).text.toString()
    private fun Activity.click(id: Int) = findViewById<View>(id).performClick()
    private fun Activity.opened() = generateSequence { shadowOf(this).nextStartedActivity }.map { it.component!!.className }.toList()
    private fun letPass(seconds: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds))
    private fun NeckActivity.play(midi: Int) = repeat(5) { onPitch(NoteMapper.frequencyOf(midi)) }
    private fun NeckActivity.choices() = findViewById<ViewGroup>(R.id.neckAnswerGroup).let { group -> List(group.childCount) { group.getChildAt(it) as TextView } }
    private fun NeckActivity.choose(name: String) = choices().first { it.text.toString().substringBefore('\n') == name }.performClick()
    private fun NeckActivity.answerRight() {
        when (question.kind) {
            NeckQuestionKind.MEET -> click(R.id.neckGotItButton)
            NeckQuestionKind.FIND -> play(NeckPlaces.midiOf(question.place))
            NeckQuestionKind.NAME -> choose(NeckPlaces.nameOf(question.place))
        }
        letPass(4)
    }

    private fun NeckActivity.goTo(kind: NeckQuestionKind) { while (question.kind != kind) answerRight() }

    private fun know(vararg levels: NeckLevel) =
        NeckStore(application).save(levels.flatMap { it.places }.associateWith { PlaceMemory(found = 2, named = 2) })

    @Test
    fun aNewNoteIsShownAndThenAskedByItsPlace() = on<NeckActivity> { activity ->
        letPass(1)
        assertEquals("New note: E\nOpen E string", activity.text(R.id.neckQuestionTextView))
        saveScreenshot(activity.window.decorView, "neck_meet")
        activity.goTo(NeckQuestionKind.NAME)
        assertTrue(activity.text(R.id.neckQuestionTextView).startsWith("Which note is this?\nE string, fret "))
        assertEquals(listOf("C", "D", "E", "F", "G", "A", "B"), activity.choices().map { it.text.toString() })
        saveScreenshot(activity.window.decorView, "neck_name")

        activity.choose(NeckPlaces.nameOf(activity.question.place))
        assertTrue(activity.text(R.id.neckQuestionTextView).startsWith("Yes!"))
        saveScreenshot(activity.window.decorView, "neck_right")
    }

    @Test
    fun aNoteIsFoundByPlayingItAndAWrongOneIsNamed() {
        know(NeckLevel.E_STRING)
        on<NeckActivity> { findANote(it) }
    }

    private fun findANote(activity: NeckActivity) {
        activity.click(R.id.neckListenButton)
        activity.goTo(NeckQuestionKind.FIND)
        val asked = NeckPlaces.midiOf(activity.question.place)
        val name = NeckPlaces.nameOf(asked)
        val string = listOf("E", "A", "D", "G")[activity.question.place.stringIndex]
        assertEquals("Play the note $name on the $string string", activity.text(R.id.neckQuestionTextView))
        saveScreenshot(activity.window.decorView, "neck_find")
        chimes.clear()
        repeat(12) { activity.onPitch(null) }

        activity.play(asked + 1)
        assertEquals("You played ${NeckPlaces.nameOf(asked + 1)}", activity.text(R.id.neckFeedbackTextView))
        activity.play(asked + 12)
        assertTrue(activity.text(R.id.neckFeedbackTextView).contains("not on the $string string"))
        saveScreenshot(activity.window.decorView, "neck_wrong")
        assertEquals("wrong notes are silent", emptyList<Chime>(), chimes)
        activity.play(asked)
        assertEquals(listOf(Chime.RIGHT), chimes)
        assertTrue(activity.text(R.id.neckQuestionTextView).startsWith("Yes! $name"))
        letPass(4)
        assertFalse("the next one comes by itself", activity.text(R.id.neckQuestionTextView).startsWith("Yes!"))
    }

    @Test
    fun showingTheNotesGivesTheAnswerAway() = on<NeckActivity> { activity ->
        activity.goTo(NeckQuestionKind.NAME)
        val place = activity.question.place
        activity.click(R.id.neckShowButton)
        saveScreenshot(activity.window.decorView, "neck_shown")
        activity.choose(NeckPlaces.nameOf(place))
        assertEquals(PlaceMemory(isWeak = true), NeckStore(application).load()[place])
    }

    @Test
    fun whatIsKnownIsThereNextTime() {
        on<NeckActivity> { activity -> repeat(30) { activity.answerRight() } }
        on<NeckActivity> { activity ->
            assertNotEquals(NeckLevel.E_STRING, activity.level)
            letPass(1)
            assertTrue(activity.text(R.id.neckKnownTextView), Regex("[ADG] string: \\d/3 notes known") in activity.text(R.id.neckKnownTextView))
        }
    }

    @Test
    fun theHighFretsAreDrawnAndHonestAboutTheString() {
        know(*NeckLevel.entries.dropLast(1).toTypedArray())
        on<NeckActivity> { activity ->
            letPass(1)
            assertTrue(activity.text(R.id.neckTipTextView), "hears the note, not the string" in activity.text(R.id.neckTipTextView))
            activity.click(R.id.neckShowButton)
            saveScreenshot(activity.window.decorView, "neck_high")
            activity.goTo(NeckQuestionKind.NAME)
            assertEquals(12, activity.choices().size)
            saveScreenshot(activity.window.decorView, "neck_sharps")
        }
    }

    @Test
    @Config(sdk = [35], qualifiers = "es-rCR-w360dp-h740dp-notnight-xxhdpi", fontScale = 1.5f)
    fun bothNamesFitWithLargeText() {
        know(*NeckLevel.entries.dropLast(2).toTypedArray())
        on<NeckActivity> { activity ->
            letPass(1)
            activity.goTo(NeckQuestionKind.NAME)
            assertTrue(activity.choices().any { it.text.toString() == "G\nSol" })
            activity.click(R.id.neckShowButton)
            saveScreenshot(activity.window.decorView, "neck_es_large")
        }
    }

    @Test
    fun theDailyRoundListensByItselfAndLeadsOnAfterEightNotes() = on<NeckActivity>(dailyIntent) { activity ->
        letPass(1)
        saveScreenshot(activity.window.decorView, "neck_daily")
        assertEquals("it listens at once", activity.getString(R.string.reading_stop), activity.text(R.id.neckListenButton))
        repeat(DailyNeckRound.QUESTIONS - 1) { activity.answerRight() }
        assertFalse(activity.isFinishing)
        assertTrue(DailyNeckRound(application).isDue(today))
        activity.answerRight()
        letPass(4)
        assertEquals(Chime.ALL_DONE, chimes.last())
        assertTrue(activity.isFinishing)
        assertFalse(DailyNeckRound(application).isDue(today))
    }

    @Test
    fun theDailyRoundCanBeSkippedAndClosedItComesBack() {
        on<NeckActivity>(dailyIntent) { it.finish() }
        assertTrue(DailyNeckRound(application).isDue(today))
        on<NeckActivity>(dailyIntent) { activity ->
            activity.click(R.id.neckSkipButton)
            assertTrue(activity.isFinishing)
        }
        assertFalse(DailyNeckRound(application).isDue(today))
        on<NeckActivity> { assertFalse(it.findViewById<View>(R.id.neckSkipButton).isVisible) }
    }

    private fun playedYesterday() = container.practiceResultsRepository.record(
        PracticeResult("Open strings", PracticeMode.TEMPO, 100, 11, 0, System.currentTimeMillis() - Duration.ofDays(1).toMillis())
    )

    @Test
    fun theDayStartsWithTheNotesOnceAndOnlyFromItsOwnButton() {
        playedYesterday()
        on<MainActivity> { activity ->
            activity.click(R.id.homeJamStepButton)
            assertFalse("asked for the jam, gets the jam", NeckActivity::class.java.name in activity.opened())
            activity.click(R.id.homeDailyButton)
            assertEquals(
                "from the top: the tuner closes first, then the notes, then the song",
                listOf(TunerActivity::class.java.name, NeckActivity::class.java.name, PracticeActivity::class.java.name), activity.opened()
            )
            DailyTuningCheck(application).markDone(today)
            DailyNeckRound(application).markDone(today)
            activity.click(R.id.homeDailyButton)
            assertEquals(listOf(PracticeActivity::class.java.name), activity.opened())
        }
    }

    /** The very first thing a new player does is play. */
    @Test
    fun theFirstDayStartsWithMusic() = on<MainActivity> { activity ->
        activity.click(R.id.homeDailyButton)
        assertFalse(NeckActivity::class.java.name in activity.opened())
    }

    @Test
    fun settingsCanSwitchItOff() {
        on<SettingsActivity> { activity ->
            val switch = activity.findViewById<MaterialSwitch>(R.id.settingsNeckSwitch)
            assertTrue(switch.isChecked)
            switch.performClick()
        }
        assertFalse(DailyNeckRound(application).isDue(today))
    }

    /** Naming is thinking and finding is playing; "Got it" is neither. */
    @Test
    fun rightAnswersCountForTheDay() = on<NeckActivity> { activity ->
        activity.click(R.id.neckGotItButton)
        assertEquals(0, container.playedNotes.notesOn(today))
        letPass(4)
        activity.goTo(NeckQuestionKind.NAME)
        val before = container.playedNotes.notesOn(today)
        activity.choose(NeckPlaces.nameOf(activity.question.place))
        assertEquals(before + 2, container.playedNotes.notesOn(today))
    }
}
