package com.example.wavefret.screens

import com.example.wavefret.common.player.ExperiencePreference
import com.example.wavefret.common.player.PlayerExperience
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.ColorDrawable
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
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
import com.example.wavefret.practice.jam.JamProfile
import com.example.wavefret.practice.jam.JamRecap
import com.example.wavefret.practice.jam.JamSkill
import com.example.wavefret.practice.jam.MineralsActivity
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

    private val profiles = AppContainer(ApplicationProvider.getApplicationContext()).jamProfileRepository

    /** Opens the jam for someone it already knows. */
    private fun onJam(check: (JamActivity) -> Unit) {
        profiles.save(JamProfile(level = 4.4, setsPlayed = 6))
        openJam(check)
    }

    private fun openJam(check: (JamActivity) -> Unit) {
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
        assertTrue(activity.findViewById<View>(R.id.homeDailyButton).isShown)
        assertEquals("Salt · level 1 of 15", activity.findViewById<TextView>(R.id.homeJamTitleTextView).text.toString())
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
        assertEquals("Coal is yours! New: The 3rd fret", activity.text(R.id.jamRecapUnlockedTextView))
        assertEquals("Iron · level 3 of 15", activity.text(R.id.jamRecapLevelTextView))
        assertEquals("Next mineral: Copper · The 2nd fret", activity.text(R.id.jamRecapNextTextView))
        screenshot(activity, "jam_recap_dark")

        activity.findViewById<ViewGroup>(R.id.jamRecapRiffsGroup).getChildAt(1).performClick()
        val kept = AppContainer(activity).importedExercisesRepository.listExercises().single()
        assertEquals("Rusty Comet", kept.title)
        assertEquals(84, kept.tempoBpm)
    }

    @Test
    fun aRecapAfterTheJamEasedOffSaysNothingWasLost() = onJam { activity ->
        activity.showRecap(JamRecap(50, 8, false, 20, 40, emptyList(), 4.4, 4.4, isAbandoned = false, levelNow = 3.8))

        assertEquals("Copper · level 4 of 15", activity.text(R.id.jamRecapLevelTextView))
        assertEquals(activity.getString(R.string.minerals_eased_off), activity.text(R.id.jamRecapNextTextView))
    }

    @Test
    fun finishingTheLastLevelIsCelebrated() = onJam { activity ->
        activity.showRecap(JamRecap(97, 90, true, 70, 80, emptyList(), 15.9, 16.0, isAbandoned = false))

        assertEquals("Diamond is yours!", activity.text(R.id.jamRecapUnlockedTextView))
        assertEquals(activity.getString(R.string.minerals_mastered), activity.text(R.id.jamRecapLevelTextView))
        assertFalse(activity.findViewById<View>(R.id.jamRecapNextTextView).isShown)
        screenshot(activity, "jam_recap_diamond_dark")
    }

    private fun onMinerals(profile: JamProfile, check: (MineralsActivity) -> Unit) {
        AppContainer(ApplicationProvider.getApplicationContext()).jamProfileRepository.save(profile)
        ActivityScenario.launch(MineralsActivity::class.java).use { it.onActivity(check) }
    }

    private fun MineralsActivity.row(index: Int): View = findViewById<ViewGroup>(R.id.mineralsList).getChildAt(index)

    private fun View.text(id: Int) = findViewById<TextView>(id).text.toString()

    @Test
    fun theMapShowsWhatIsYoursWhatIsNextAndWhatItTakes() = onMinerals(JamProfile(level = 4.4, setsPlayed = 6)) { activity ->
        assertEquals(15, activity.findViewById<ViewGroup>(R.id.mineralsList).childCount)
        assertEquals("3 of 15 minerals are yours", activity.findViewById<TextView>(R.id.mineralsCountTextView).text.toString())
        assertEquals("Iron", activity.row(2).text(R.id.mineralNameTextView))
        assertEquals("Yours", activity.row(2).text(R.id.mineralStateTextView))
        assertEquals("Level 4 · The 2nd fret", activity.row(3).text(R.id.mineralSkillTextView))
        assertEquals("40%", activity.row(3).text(R.id.mineralStateTextView))
        assertEquals("", activity.row(4).text(R.id.mineralStateTextView))
        screenshot(activity, "minerals_dark")
    }

    @Test
    @Config(qualifiers = "es-w411dp-h2000dp-notnight-xhdpi")
    fun theWholeMapInSpanishAndLightTheme() = onMinerals(JamProfile(level = 9.7, bestLevel = 10.6, setsPlayed = 30)) { activity ->
        assertTrue(activity.findViewById<View>(R.id.mineralsNoteTextView).isShown)
        screenshot(activity, "minerals_es_light")
    }

    @Test
    fun homeShowsTheMineralYouAreWorkingOn() {
        AppContainer(ApplicationProvider.getApplicationContext()).jamProfileRepository.save(JamProfile(level = 4.4, setsPlayed = 6))
        onHome { activity ->
            assertEquals("Copper · level 4 of 15", activity.findViewById<TextView>(R.id.homeJamTitleTextView).text.toString())
            assertEquals("40% done · The 2nd fret", activity.findViewById<TextView>(R.id.homeJamDetailTextView).text.toString())
            activity.findViewById<View>(R.id.homeMineralRow).performClick()
            assertEquals(MineralsActivity::class.java.name, shadowOf(activity).nextStartedActivity.component!!.className)
            screenshot(activity, "home_mineral_dark")
        }
    }

    /** In Spanish "A" is also a word, and only a note call has notes in its label. */
    @Test
    @Config(qualifiers = "es-w411dp-h891dp-night-xxhdpi")
    fun aSkillsNameIsNotTakenForANote() = onJam { activity ->
        val fast = turn(TurnLabel.NEW_SKILL, TurnPhase.PLAY).let { it.copy(riff = it.riff.copy(skill = com.example.wavefret.practice.jam.JamSkill.FULL_SPEED)) }
        activity.showFrame(JamFrame(fast, step = 0.0, notes = fast.riff.notes.map { null }, run = 1))

        assertTrue(activity.text(R.id.jamLabelTextView), activity.text(R.id.jamLabelTextView).endsWith("A toda velocidad"))
    }

    /** The place on the neck is the question, so both names can be read. */
    @Test
    @Config(qualifiers = "es-w411dp-h891dp-night-xxhdpi")
    fun aNoteCallNamesItsNotesBothWays() = onJam { activity ->
        val call = com.example.wavefret.practice.jam.RiffComposer(kotlin.random.Random(2)).noteCall(level = 4)
        activity.showFrame(JamFrame(turn(TurnLabel.NOTE_CALL, TurnPhase.PLAY).copy(riff = call), step = 4.3, notes = listOf(true, null, null, null), run = 1))

        assertTrue(activity.text(R.id.jamLabelTextView), activity.text(R.id.jamLabelTextView).count { it == '/' } == 2)
        screenshot(activity, "jam_note_call_es")
    }

    @Test
    fun aNoteCallShowsNamesAndNoPlaces() = onJam { activity ->
        val call = com.example.wavefret.practice.jam.RiffComposer(kotlin.random.Random(2)).noteCall(level = 4)
        activity.showFrame(JamFrame(turn(TurnLabel.NOTE_CALL, TurnPhase.PLAY).copy(riff = call), step = 4.3, notes = listOf(true, null, null, null), run = 1))

        assertEquals("Find the notes: ${call.name}", activity.text(R.id.jamLabelTextView))
        assertEquals(activity.getString(R.string.jam_hint_note_call), activity.text(R.id.jamTipTextView))
        screenshot(activity, "jam_note_call_dark")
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

    @Test
    fun theFirstJamAsksWhereToStartOnceAndPlayingWaits() {
        openJam { activity ->
            assertTrue(activity.findViewById<View>(R.id.jamPlacementGroup).isShown)
            assertFalse(activity.findViewById<View>(R.id.jamStartGroup).isShown)
            activity.onTuneUp(TuneUp.Ready)
            assertFalse("a string doesn't answer the question", activity.findViewById<View>(R.id.jamPlayGroup).isShown)
            screenshot(activity, "jam_placement_dark")

            activity.findViewById<View>(R.id.jamPlacementYearsButton).performClick()

            assertTrue(activity.findViewById<View>(R.id.jamStartGroup).isShown)
            assertEquals(activity.getString(R.string.jam_start_placing), activity.text(R.id.jamStartHowTextView))
            screenshot(activity, "jam_start_placing_dark")
        }
        assertEquals(JamProfile.startingFor(PlayerExperience.PLAYED_FOR_YEARS), profiles.load())
        assertEquals(PlayerExperience.PLAYED_FOR_YEARS, ExperiencePreference(ApplicationProvider.getApplicationContext()).experience)
        openJam { assertFalse("asked once", it.findViewById<View>(R.id.jamPlacementGroup).isShown) }
    }

    @Test
    @Config(qualifiers = "es-w411dp-h891dp-notnight-xxhdpi")
    fun someoneNewStartsAsAlways() {
        openJam { activity ->
            screenshot(activity, "jam_placement_es_light")
            activity.findViewById<View>(R.id.jamPlacementNewButton).performClick()
            assertEquals(activity.getString(R.string.jam_start_how), activity.text(R.id.jamStartHowTextView))
        }
        assertEquals(JamProfile(), profiles.load())
    }

    @Test
    fun aPlayerFromBeforeTheQuestionIsNeverAsked() = onJam { assertTrue(it.findViewById<View>(R.id.jamStartGroup).isShown) }

    @Test
    fun afterASetThePlayerCanSayItWasTooEasyOrTooHard() = onJam { activity ->
        activity.showRecap(JamRecap(97, 40, false, 30, 40, emptyList(), 4.4, 4.4, isAbandoned = false))
        screenshot(activity, "jam_recap_adjust_dark")

        activity.findViewById<View>(R.id.jamRecapTooEasyButton).performClick()

        assertEquals(5.0, profiles.load().level, 0.0)
        assertEquals("From the next set: Off the beat · level 5", activity.text(R.id.jamRecapAdjustedTextView))
        assertFalse("one step per set", activity.findViewById<View>(R.id.jamRecapTooHardButton).isShown)
        screenshot(activity, "jam_recap_adjusted_dark")
    }

    @Test
    fun tooHardWorksEvenWhenTheBandGaveUp() = onJam { activity ->
        activity.showRecap(JamRecap(0, 0, false, 0, 0, emptyList(), 4.4, 4.4, isAbandoned = true, isHeard = true))

        activity.findViewById<View>(R.id.jamRecapTooHardButton).performClick()

        assertEquals(3.4, profiles.load().level, 1e-9)
        activity.showRecap(JamRecap(0, 0, false, 0, 0, emptyList(), 4.4, 4.4, isAbandoned = true, isHeard = false))
        assertFalse("nobody played", activity.findViewById<View>(R.id.jamRecapTooHardButton).isShown)
    }

    @Test
    fun theSetThatFindsTheLevelSaysSo() = onJam { activity ->
        val found = JamProfile.startingFor(PlayerExperience.PLAYED_FOR_YEARS).after(14.0, isFinished = true)
        activity.showRecap(JamRecap(97, 40, true, 30, 40, emptyList(), 10.0, 14.0, false, 14.0, found.minerals, newMineral = null, foundTheLevel = true))

        assertEquals("Your jam starts here.", activity.text(R.id.jamRecapUnlockedTextView))
        assertEquals("Ruby · level 14 of 15", activity.text(R.id.jamRecapLevelTextView))
        screenshot(activity, "jam_recap_placed_dark")
    }

    @Test
    fun anyMineralCanBeChosenToStartFrom() {
        onMinerals(JamProfile(level = 4.4, setsPlayed = 6)) { activity ->
            activity.row(13).performClick()
            shadowOf(Looper.getMainLooper()).idle()
            val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog() as androidx.appcompat.app.AlertDialog
            assertEquals(4.4, profiles.load().level, 0.0)
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick()
            shadowOf(Looper.getMainLooper()).idle()

            assertEquals("40%", activity.row(3).text(R.id.mineralStateTextView))
            assertEquals("Not played yet", activity.row(4).text(R.id.mineralStateTextView))
            assertEquals("3 of 15 minerals are yours", activity.findViewById<TextView>(R.id.mineralsCountTextView).text.toString())
            screenshot(activity, "minerals_expert_dark")
        }
        assertEquals(14.0, profiles.load().level, 0.0)
    }
}
