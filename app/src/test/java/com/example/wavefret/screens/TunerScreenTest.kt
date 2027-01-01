package com.example.wavefret.screens

import android.content.Intent
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.children
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.R
import com.example.wavefret.tuner.TunerActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The tuner's words: what it hears, and every string's whole name. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "es-rCR-w360dp-h740dp-night-xxhdpi")
class TunerScreenTest {

    private fun onTuner(check: (TunerActivity) -> Unit) {
        val intent = Intent(ApplicationProvider.getApplicationContext(), TunerActivity::class.java)
        ActivityScenario.launch<TunerActivity>(intent).use { it.onActivity(check) }
    }

    private fun settle() = shadowOf(android.os.Looper.getMainLooper()).idle()

    private fun tuneAllAndCheckTheNames(screenshotName: String) = onTuner { activity ->
        var millis = 0L
        for (frequencyHz in listOf(41.2, 55.0, 73.4, 98.0)) repeat(100) {
            activity.onReading(frequencyHz, millis)
            millis += 25
        }
        settle()
        saveScreenshot(activity.window.decorView, screenshotName)
        val buttons = activity.findViewById<ViewGroup>(R.id.tunerStringsRow).children.map { it as TextView }.toList()
        assertEquals(listOf("E\nMi", "A\nLa", "D\nRe", "G\nSol"), buttons.map { it.text.toString() })
        for (button in buttons) {
            val layout = button.layout
            assertEquals("${button.text} keeps its lines", 2, layout.lineCount)
            for (line in 0 until 2) assertTrue("${button.text} is not cut", layout.getLineWidth(line) <= button.width - button.compoundPaddingLeft - button.compoundPaddingRight)
            assertTrue("${button.text} fits its height", layout.height <= button.height - button.compoundPaddingTop - button.compoundPaddingBottom)
        }
    }

    @Test
    fun everyTunedStringKeepsItsWholeName() = tuneAllAndCheckTheNames("tuner_names")

    @Test
    @Config(fontScale = 1.5f)
    fun withLargeTextToo() = tuneAllAndCheckTheNames("tuner_names_large")

    /** So it can be compared with any other tuner. */
    @Test
    fun aStringFarOffIsToldWhichNoteItIs() = onTuner { activity ->
        repeat(60) { activity.onReading(36.7, it * 25L) }
        settle()
        saveScreenshot(activity.window.decorView, "tuner_far")
        val status = activity.findViewById<TextView>(R.id.tunerStatusTextView).text.toString()
        assertEquals("Oigo D/Re, más grave que E/Mi. Aprieta despacio solo esta cuerda.", status)
        val detail = activity.findViewById<TextView>(R.id.tunerCentsOffsetTextView).text.toString()
        assertTrue(detail, detail.contains("36.7 Hz") || detail.contains("36,7 Hz"))
    }

    @Test
    fun anotherStringGetsNoOrderToTurnAPeg() = onTuner { activity ->
        repeat(60) { activity.onReading(55.0, it * 25L) }
        settle()
        saveScreenshot(activity.window.decorView, "tuner_other")
        val status = activity.findViewById<TextView>(R.id.tunerStatusTextView).text.toString()
        assertEquals("Suena como la cuerda A/La. Toca solo la cuerda E/Mi.", status)
    }

    @Test
    @Config(qualifiers = "en-rUS-w360dp-h740dp-night-xxhdpi")
    fun inEnglishToo() = onTuner { activity ->
        repeat(60) { activity.onReading(55.0, it * 25L) }
        settle()
        assertEquals("That sounds like the A string. Pluck only the E string.", activity.findViewById<TextView>(R.id.tunerStatusTextView).text.toString())
    }
}
