package com.example.wavefret.screens

import android.app.Activity
import android.os.Looper
import android.widget.RadioButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.MainActivity
import com.example.wavefret.R
import com.example.wavefret.common.appearance.AppLanguage
import com.example.wavefret.common.appearance.AppearancePreferencesStore
import com.example.wavefret.common.appearance.TextSize
import com.example.wavefret.common.appearance.applyLanguage
import com.example.wavefret.common.appearance.chosenLanguage
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.SongLibraryActivity
import com.example.wavefret.practice.jam.JamActivity
import com.example.wavefret.practice.reminder.HabitActivity
import com.example.wavefret.practice.showpiece.Setlist
import com.example.wavefret.practice.showpiece.SetlistActivity
import com.example.wavefret.practice.showpiece.Showpiece
import com.example.wavefret.eartraining.EarTrainingActivity
import com.example.wavefret.recording.RecorderActivity
import com.example.wavefret.settings.SettingsActivity
import com.example.wavefret.tuner.TunerActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The app in Spanish: following the phone, and chosen inside the app on old and new Android. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class LanguageScreenTest {

    @After
    fun followThePhoneAgain() = applyLanguage(AppLanguage.SYSTEM)

    @Test
    @Config(qualifiers = "es-rMX-w411dp-h891dp-night-xxhdpi")
    fun aSpanishPhoneGetsTheAppInSpanish() {
        AppContainer(ApplicationProvider.getApplicationContext()).setlistRepository
            .save(Setlist().add("Jingle Bells").update(Showpiece("Ode to Joy", stepsDone = 4)))
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { assertEquals("Que entre la banda", it.findViewById<TextView>(R.id.homeJamButton).text) }
        }
        val screens: List<Class<out Activity>> = listOf(
            MainActivity::class.java, SetlistActivity::class.java, PracticeActivity::class.java, SongLibraryActivity::class.java,
            JamActivity::class.java, HabitActivity::class.java, EarTrainingActivity::class.java, SettingsActivity::class.java,
            TunerActivity::class.java, RecorderActivity::class.java
        )
        screens.forEach { screen ->
            ActivityScenario.launch(screen).use { scenario ->
                scenario.onActivity { saveScreenshot(it.window.decorView, "es_${screen.simpleName}") }
            }
        }
    }

    @Test
    @Config(qualifiers = "fr-rFR-w411dp-h891dp-night-xxhdpi")
    fun aPhoneInALanguageWeDoNotSpeakGetsEnglish() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { assertEquals("Start the band", it.findViewById<TextView>(R.id.homeJamButton).text) }
        }
    }

    @Test
    @Config(sdk = [30])
    fun spanishCanBeChosenOnOlderAndroidAndKeepsTheTextSize() {
        AppearancePreferencesStore(ApplicationProvider.getApplicationContext()).textSize = TextSize.LARGE
        chooseSpanish()
        checkSpanishWithLargeText()
    }

    /** Robolectric's newer Android remembers the choice but, unlike a phone, does not apply it. */
    @Test
    fun spanishCanBeChosenOnNewAndroid() = chooseSpanish()

    @Test
    @Config(qualifiers = "es-rMX-w411dp-h891dp-night-xxhdpi")
    fun aNewAndroidThatAppliedSpanishKeepsTheTextSize() {
        AppearancePreferencesStore(ApplicationProvider.getApplicationContext()).textSize = TextSize.LARGE
        chooseSpanish()
        checkSpanishWithLargeText()
    }

    @Test
    fun aLanguagePickedInThePhonesSettingsIsNotUndoneBySettings() = languagePickedOutsideSurvives()

    @Test
    @Config(sdk = [30])
    fun aLanguageAppliedWhileSettingsIsOpenIsNotUndoneOnOlderAndroid() = languagePickedOutsideSurvives()

    private fun languagePickedOutsideSurvives() {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { applyLanguage(AppLanguage.SPANISH) }
            shadowOf(Looper.getMainLooper()).idle()
            scenario.recreate()
            shadowOf(Looper.getMainLooper()).idle()

            assertEquals(AppLanguage.SPANISH, chosenLanguage())
            scenario.onActivity { assertTrue(it.findViewById<RadioButton>(R.id.settingsLanguageSpanishRadioButton).isChecked) }
        }
    }

    @Test
    @Config(qualifiers = "es-rMX-w360dp-h740dp-notnight-xxhdpi")
    fun theLargestSpanishTextFitsTheMainScreens() {
        AppearancePreferencesStore(ApplicationProvider.getApplicationContext()).textSize = TextSize.entries.last()
        val screens: List<Class<out Activity>> = listOf(
            MainActivity::class.java, SetlistActivity::class.java, PracticeActivity::class.java, JamActivity::class.java, SettingsActivity::class.java
        )
        screens.forEach { screen ->
            ActivityScenario.launch(screen).use { scenario ->
                scenario.onActivity { saveScreenshot(it.window.decorView, "es_large_${screen.simpleName}") }
            }
        }
    }

    private fun chooseSpanish() {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertTrue(activity.findViewById<RadioButton>(R.id.settingsLanguageSystemRadioButton).isChecked)
                activity.findViewById<RadioButton>(R.id.settingsLanguageSpanishRadioButton).performClick()
            }
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(AppLanguage.SPANISH, chosenLanguage())
        }
    }

    private fun checkSpanishWithLargeText() {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals("Idioma", activity.getString(R.string.settings_language_heading))
                assertTrue(activity.findViewById<RadioButton>(R.id.settingsLanguageSpanishRadioButton).isChecked)
                assertEquals(TextSize.LARGE.fontScaleFor(1f), activity.resources.configuration.fontScale, 0.001f)
            }
        }
    }

    @Test
    @Config(qualifiers = "es-rMX-w411dp-h891dp-night-xxhdpi")
    fun theLibraryFindsAnExerciseByItsSpanishTitle() {
        ActivityScenario.launch(SongLibraryActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<TextView>(R.id.songLibrarySearchEditText).text = "contar"
                shadowOf(Looper.getMainLooper()).idle()
                assertEquals(1, activity.findViewById<RecyclerView>(R.id.songLibraryRecyclerView).adapter?.itemCount)
            }
        }
    }
}
