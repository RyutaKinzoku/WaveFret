package com.example.wavefret.screens

import android.app.Application
import android.os.Looper
import android.view.View
import androidx.core.view.isVisible
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.R
import com.example.wavefret.practice.PracticeActivity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Which finger to use, under the tab. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class FingersScreenTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()

    private fun practice(title: String, check: (PracticeActivity) -> Unit) {
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentFor(application, title)).use { scenario ->
            scenario.onActivity {
                shadowOf(Looper.getMainLooper()).idle()
                check(it)
            }
        }
    }

    private fun PracticeActivity.legend(): View = findViewById(R.id.practiceFingersTextView)

    @Test
    fun aTabWithFingersSaysWhatTheSmallNumbersAre() = practice("E minor pentatonic") { screen ->
        assertTrue(screen.legend().isVisible)
        saveScreenshot(screen.window.decorView, "fingers_on_the_tab")
    }

    @Test
    fun theLegendIsGoneWhereNoFingerIsSuggested() {
        practice("Open strings") { assertFalse(it.legend().isVisible) }
        practice("E minor pentatonic") { screen ->
            screen.findViewById<View>(R.id.practiceNotationButton).performClick()
            assertFalse("a staff has no numbers to mistake for frets", screen.legend().isVisible)
        }
    }
}
