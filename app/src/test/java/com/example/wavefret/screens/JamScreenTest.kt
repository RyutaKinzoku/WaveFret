package com.example.wavefret.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.ColorDrawable
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import com.example.wavefret.AppContainer
import com.example.wavefret.MainActivity
import com.example.wavefret.R
import com.example.wavefret.practice.TabNote
import com.example.wavefret.practice.jam.BandCue
import com.example.wavefret.practice.jam.Chord
import com.example.wavefret.practice.jam.ChordQuality
import com.example.wavefret.practice.jam.Groove
import com.example.wavefret.practice.jam.JamActivity
import com.example.wavefret.practice.jam.JamFrame
import com.example.wavefret.practice.jam.JamRecap
import com.example.wavefret.practice.jam.JamSkill
import com.example.wavefret.practice.jam.Pulse
import com.example.wavefret.practice.jam.Riff
import com.example.wavefret.practice.jam.RiffNote
import com.example.wavefret.practice.jam.TuneUp
import com.example.wavefret.practice.jam.Turn
import com.example.wavefret.practice.jam.TurnLabel
import com.example.wavefret.practice.jam.TurnPhase
import com.example.wavefret.practice.reminder.HabitActivity
import com.google.android.material.materialswitch.MaterialSwitch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

/** Shows every state of the jam under Robolectric and renders it to `app/build/screenshots/`; no sound is made. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class JamScreenTest {

    private val riff = Riff(
        "Velvet Elevator", JamSkill.THIRD_FRET, List(2) { Chord(28, ChordQuality.MINOR_SEVENTH) },
        listOf(
            RiffNote(0, 2, TabNote(0, 0)), RiffNote(3, 1, TabNote(0, 3)), RiffNote(4, 2, TabNote(1, 0)), RiffNote(6, 1, TabNote(1, 0)),
            RiffNote(8, 2, TabNote(0, 0)), RiffNote(11, 1, TabNote(0, 3)), RiffNote(12, 2, TabNote(1, 3))
        )
    )

    private fun turn(label: TurnLabel, phase: TurnPhase) =
        Turn(label, riff, Groove.FUNK, Pulse(84, 0.52), BandCue(layers = 3, phase = phase), card = 4)

    private fun JamActivity.text(id: Int) = findViewById<TextView>(id).text.toString()

    private fun onJam(check: (JamActivity) -> Unit) {
        ActivityScenario.launch(JamActivity::class.java).use { it.onActivity(check) }
    }

    private fun onHome(check: (MainActivity) -> Unit) {
        ActivityScenario.launch(MainActivity::class.java).use { it.onActivity(check) }
    }

    private fun screenshot(activity: android.app.Activity, name: String) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        val decor = activity.window.decorView
        decor.measure(View.MeasureSpec.makeMeasureSpec(decor.width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(decor.height, View.MeasureSpec.EXACTLY))
        decor.layout(0, 0, decor.width, decor.height)
        val bitmap = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
        decor.draw(Canvas(bitmap))
        File("build/screenshots").apply { mkdirs() }.resolve("$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun homeIsOneTapFromMusic() = onHome { activity ->
        assertTrue(activity.findViewById<View>(R.id.homeJamButton).isShown)
        assertEquals("Level 1 · Open strings", activity.findViewById<TextView>(R.id.homeJamTitleTextView).text.toString())
        screenshot(activity, "home_jam_dark")
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-notnight-xxhdpi")
    fun homeInLightTheme() = onHome { screenshot(it, "home_jam_light") }

    @Test
    fun aJamStartsFromTheBassNotTheScreen() = onJam { activity ->
        assertTrue(activity.findViewById<View>(R.id.jamStartGroup).isShown)
        assertFalse(activity.findViewById<View>(R.id.jamPlayGroup).isShown)
        screenshot(activity, "jam_start_dark")

        activity.showTuneUp(TuneUp.OutOfTune(isLow = true))
        assertEquals(activity.getString(R.string.jam_start_low), activity.text(R.id.jamStartBodyTextView))
    }

    @Test
    fun oneWordSaysWhetherToListenOrPlay() = onJam { activity ->
        activity.showFrame(JamFrame(turn(TurnLabel.NEW_SKILL, TurnPhase.LISTEN), step = 4.3, notes = List(7) { null }, run = 0))
        assertEquals("Listen", activity.text(R.id.jamPromptTextView))
        assertEquals("New: The 3rd fret", activity.text(R.id.jamLabelTextView))
        assertEquals(activity.getString(R.string.jam_tip_third_fret), activity.text(R.id.jamTipTextView))
        screenshot(activity, "jam_listen_dark")

        activity.showFrame(JamFrame(turn(TurnLabel.NEW_SKILL, TurnPhase.GET_READY), step = -5.9, notes = List(7) { null }, run = 0))
        assertEquals("3", activity.text(R.id.jamPromptTextView))
        assertEquals("Get ready. You play it once.", activity.text(R.id.jamTipTextView))
        screenshot(activity, "jam_ready_dark")

        activity.showFrame(JamFrame(turn(TurnLabel.NEW_RIFF, TurnPhase.PLAY), step = 8.4, notes = listOf(true, true, false, true, true, null, null), run = 14))
        assertEquals("You!", activity.text(R.id.jamPromptTextView))
        assertEquals("14 notes in a row", activity.text(R.id.jamRunTextView))
        screenshot(activity, "jam_play_dark")
    }

    @Test
    fun youAreToldWhenTheRiffIsNotTheOneYouJustPlayed() = onJam { activity ->
        activity.showFrame(JamFrame(turn(TurnLabel.SIMPLER, TurnPhase.LISTEN), 0.0, List(7) { null }, run = 0))
        assertEquals("Fewer notes this time. Listen first.", activity.text(R.id.jamTipTextView))

        activity.showFrame(JamFrame(turn(TurnLabel.AGAIN, TurnPhase.LISTEN), 0.0, List(7) { null }, run = 0))
        assertEquals("The same riff again. Listen first.", activity.text(R.id.jamTipTextView))
    }

    @Test
    @Config(qualifiers = "es-w411dp-h891dp-notnight-xxhdpi")
    fun gettingReadyInSpanishAndLightTheme() = onJam { activity ->
        activity.showFrame(JamFrame(turn(TurnLabel.NEW_RIFF, TurnPhase.GET_READY), -7.9, List(7) { null }, run = 3))
        screenshot(activity, "jam_ready_es_light")
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-notnight-xxhdpi")
    fun yourTurnInLightTheme() = onJam { activity ->
        activity.showFrame(JamFrame(turn(TurnLabel.NEW_RIFF, TurnPhase.PLAY), 8.4, listOf(true, true, false, true, true, null, null), run = 14))
        screenshot(activity, "jam_play_light")
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-night-xxhdpi")
    fun onItsSideThePhoneShowsTheRiffInOneLine() = onJam { activity ->
        activity.showFrame(JamFrame(turn(TurnLabel.NEW_RIFF, TurnPhase.PLAY), 8.4, listOf(true, true, false, true, true, null, null), run = 14))
        screenshot(activity, "jam_play_land")
        assertTrue(activity.findViewById<View>(R.id.jamRiffView).height > 150 * activity.resources.displayMetrics.density)
    }

    @Test
    fun theRecapEndsOnWhatWentWellAndLetsYouKeepARiff() = onJam { activity ->
        val nailed = listOf(turn(TurnLabel.NEW_RIFF, TurnPhase.PLAY), turn(TurnLabel.NEW_RIFF, TurnPhase.PLAY).copy(riff = riff.copy(name = "Rusty Comet")))
        activity.showRecap(JamRecap(91, 38, isRecordRun = true, inThePocket = 60, hits = 80, nailed = nailed, levelBefore = 2.6, levelAfter = 3.2, isAbandoned = false))

        assertEquals(activity.getString(R.string.jam_recap_tight), activity.text(R.id.jamRecapHeadlineTextView))
        assertEquals("Unlocked: The 3rd fret", activity.text(R.id.jamRecapUnlockedTextView))
        screenshot(activity, "jam_recap_dark")

        activity.findViewById<ViewGroup>(R.id.jamRecapRiffsGroup).getChildAt(1).performClick()
        val kept = AppContainer(activity).importedExercisesRepository.listExercises().single()
        assertEquals("Rusty Comet", kept.title)
        assertEquals(84, kept.tempoBpm)
    }

    @Test
    fun aBandThatHeardNothingSaysWhatToDoAboutIt() = onJam { activity ->
        activity.showRecap(JamRecap(0, 0, false, 0, 0, emptyList(), 1.0, 1.0, isAbandoned = true))

        assertEquals(activity.getString(R.string.jam_recap_lost_you), activity.text(R.id.jamRecapHeadlineTextView))
        assertFalse(activity.findViewById<View>(R.id.jamRecapStatsGroup).isShown)
        screenshot(activity, "jam_lost_dark")
    }

    @Test
    fun theWholeScreenChangesColourWhenItIsYourTurn() = onJam { activity ->
        fun stage(phase: TurnPhase): Int {
            activity.showFrame(JamFrame(turn(TurnLabel.NEW_RIFF, phase), 0.5, List(7) { null }, run = 0))
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
            return (activity.findViewById<View>(R.id.jamRoot).background as ColorDrawable).color
        }

        assertEquals("listening, getting ready and playing all look different", 3, TurnPhase.entries.map(::stage).distinct().size)
    }

    @Test
    fun theFirstSetOffersToTakeTheFeedsPlace() = onJam { activity ->
        val recap = JamRecap(91, 38, true, 60, 80, emptyList(), 1.0, 1.4, isAbandoned = false)

        activity.showRecap(recap, setsPlayed = 1)
        assertTrue(activity.findViewById<View>(R.id.jamRecapHabitButton).isShown)

        activity.showRecap(recap, setsPlayed = 2)
        assertFalse(activity.findViewById<View>(R.id.jamRecapHabitButton).isShown)
    }

    @Test
    fun theHabitScreenPutsTheJamWhereTheFeedIs() {
        ActivityScenario.launch(HabitActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertTrue(activity.findViewById<View>(R.id.habitPinButton).isShown)
                assertFalse("no reminder unless asked for", activity.findViewById<MaterialSwitch>(R.id.habitReminderSwitch).isChecked)
                assertFalse(activity.findViewById<View>(R.id.habitTimeButton).isEnabled)
                screenshot(activity, "habit_dark")
            }
        }
    }

    @Test
    fun changingYourMindAboutARiffNeverRemovesAnOlderOne() = onJam { activity ->
        val repository = AppContainer(activity).importedExercisesRepository
        repository.save(riff.toLesson(tempoBpm = 70))
        activity.showRecap(JamRecap(91, 38, false, 60, 80, listOf(turn(TurnLabel.NEW_RIFF, TurnPhase.PLAY)), 2.6, 2.7, isAbandoned = false))
        val chip = activity.findViewById<ViewGroup>(R.id.jamRecapRiffsGroup).getChildAt(0)

        chip.performClick()
        assertEquals(setOf("Velvet Elevator", "Velvet Elevator 2"), repository.listExercises().map { it.title }.toSet())

        chip.performClick()
        assertEquals(listOf(70), repository.listExercises().map { it.tempoBpm })
    }
}
