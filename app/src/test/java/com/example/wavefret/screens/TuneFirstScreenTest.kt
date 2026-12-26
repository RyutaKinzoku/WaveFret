package com.example.wavefret.screens

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.R
import com.example.wavefret.common.audio.Chime
import com.example.wavefret.common.audio.ChimePlayer
import com.example.wavefret.common.music.DailyTuningCheck
import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.practice.chords.ChordsActivity
import com.example.wavefret.settings.SettingsActivity
import com.example.wavefret.skills.SkillsActivity
import com.example.wavefret.tuner.TunerActivity
import com.google.android.material.materialswitch.MaterialSwitch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The first thing played each day starts with a look at the four open strings. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class TuneFirstScreenTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val chimes = mutableListOf<Chime>()
    private val today = LocalDay.of(System.currentTimeMillis())

    @Before
    fun hearChimes() { ChimePlayer.onPlay = { chimes += it } }

    @After
    fun stopHearingChimes() { ChimePlayer.onPlay = {} }

    private inline fun <reified A : Activity> on(intent: Intent = Intent(application, A::class.java), noinline check: (A) -> Unit) {
        ActivityScenario.launch<A>(intent).use { it.onActivity(check) }
    }

    private fun Activity.opened(): List<String> = generateSequence { shadowOf(this).nextStartedActivity }.map { it.component!!.className }.toList()

    private val firstCheck = Intent(application, TunerActivity::class.java).putExtra(DailyTuningCheck.EXTRA_IS_DAILY_CHECK, true)

    @Test
    fun theTunerComesBeforeTheFirstScreenOfTheDayOnly() = on<SkillsActivity> { activity ->
        activity.findViewById<View>(R.id.skillChords).performClick()
        assertEquals(setOf(ChordsActivity::class.java.name, TunerActivity::class.java.name), activity.opened().toSet())

        DailyTuningCheck(application).markDone(today)
        activity.findViewById<View>(R.id.skillChords).performClick()
        assertEquals(listOf(ChordsActivity::class.java.name), activity.opened())
    }

    @Test
    fun closingTheCheckLeavesItForTheNextPractice() {
        on<SkillsActivity> { activity ->
            activity.findViewById<View>(R.id.skillChords).performClick()
            assertTrue(TunerActivity::class.java.name in activity.opened())
        }
        on<TunerActivity>(firstCheck) { it.finish() }
        assertTrue("closed, it is not done", DailyTuningCheck(application).isDue(today))

        on<TunerActivity>(firstCheck) { it.findViewById<View>(R.id.tunerSkipButton).performClick() }
        assertFalse("skipped, it is done for today", DailyTuningCheck(application).isDue(today))
    }

    @Test
    fun fourGoodStringsLeadStraightOn() = on<TunerActivity>(firstCheck) { activity ->
        assertTrue(activity.findViewById<View>(R.id.tunerSkipButton).isVisible)
        saveScreenshot(activity.window.decorView, "tune_first")
        var millis = 0L
        for (frequencyHz in listOf(41.2, 55.0, 73.4, 98.0)) repeat(100) {
            activity.onReading(frequencyHz, millis)
            millis += 25
        }

        assertEquals(List(3) { Chime.RIGHT } + Chime.ALL_DONE, chimes)
        assertFalse("the last chime is heard to its end", activity.isFinishing)
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(3))
        assertTrue(activity.isFinishing)
    }

    @Test
    fun whenNothingIsHeardItSaysSo() = on<TunerActivity>(firstCheck) { activity ->
        val before = activity.findViewById<TextView>(R.id.tunerModeTextView).text.toString()
        for (millis in 0L..21_000L step 25) activity.onReading(null, millis)

        assertFalse(before == activity.findViewById<TextView>(R.id.tunerModeTextView).text.toString())
        activity.findViewById<View>(R.id.tunerSkipButton).performClick()
        assertTrue(activity.isFinishing)
    }

    @Test
    fun theTunerOpenedOnItsOwnStaysOpen() = on<TunerActivity> { activity ->
        assertFalse(activity.findViewById<View>(R.id.tunerSkipButton).isVisible)
    }

    @Test
    fun settingsCanSwitchItOff() {
        on<SettingsActivity> { activity ->
            val switch = activity.findViewById<MaterialSwitch>(R.id.settingsTuningSwitch)
            assertTrue(switch.isChecked)
            switch.performClick()
        }
        on<SkillsActivity> { activity ->
            activity.findViewById<View>(R.id.skillChords).performClick()
            assertEquals(listOf(ChordsActivity::class.java.name), activity.opened())
            assertNull(shadowOf(activity).nextStartedActivity)
        }
    }
}
