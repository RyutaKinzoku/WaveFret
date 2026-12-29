package com.example.wavefret.screens

import android.widget.TextView
import androidx.core.view.isVisible
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.MainActivity
import com.example.wavefret.R
import com.example.wavefret.common.player.SoreHandsNote
import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.settings.SettingsActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Which pain is normal: said on one day before playing, and always there in Settings. Nobody is ever stopped. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class SoreHandsScreenTest {

    private val note = SoreHandsNote(ApplicationProvider.getApplicationContext())
    private val today = LocalDay.of(System.currentTimeMillis())

    private fun isShownAtHome(screenshot: String): Boolean {
        var isShown = false
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity {
                isShown = it.findViewById<TextView>(R.id.homeSoreHandsTextView).isVisible
                saveScreenshot(it.window.decorView, screenshot)
            }
        }
        return isShown
    }

    @Test
    fun itIsSaidAllThroughTheFirstDay() {
        assertTrue(isShownAtHome("sore_hands_home_dark"))
        assertTrue(isShownAtHome("sore_hands_home_dark"))
    }

    @Test
    fun itIsNotSaidOnAnotherDay() {
        note.isShownOn(today - 1)

        assertFalse(isShownAtHome("sore_hands_later_dark"))
    }

    @Test
    @Config(qualifiers = "es-rMX-w360dp-h640dp-night-xhdpi")
    fun itFitsASmallPhoneInSpanish() = assertTrue(isShownAtHome("sore_hands_home_es_small"))

    @Test
    fun itStaysInSettings() {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity {
                val text = it.findViewById<TextView>(R.id.settingsSoreHandsTextView)
                assertEquals(it.getString(R.string.sore_hands_settings, it.getString(R.string.sore_hands)), text.text.toString())
                (text.parent.parent as android.view.View).scrollTo(0, text.top)
                saveScreenshot(it.window.decorView, "sore_hands_settings_dark")
            }
        }
    }
}
