package com.example.wavefret.screens

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.children
import androidx.test.core.app.ActivityScenario
import com.example.wavefret.R
import com.example.wavefret.eartraining.EarTrainingActivity
import com.example.wavefret.practice.chords.ChordsActivity
import com.example.wavefret.practice.chords.NameChordActivity
import com.example.wavefret.practice.jam.JamActivity
import com.example.wavefret.practice.reading.ReadingActivity
import com.example.wavefret.settings.SettingsActivity
import com.example.wavefret.skills.SkillsActivity
import com.example.wavefret.tuner.TunerActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Someone who says Do, Re, Mi sees the letter and their own name together wherever a note is named. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "es-w411dp-h891dp-night-xxhdpi")
class BothNoteNamesScreenTest {

    @Test
    fun theTunerNamesItsStringsBothWays() = on<TunerActivity>("both_names_tuner") { texts ->
        assertTrue(texts.toString(), texts.containsAll(listOf("E\nMi", "A\nLa", "D\nRe", "G\nSol")))
    }

    @Test
    fun theEarTrainingOffersBothNames() = on<EarTrainingActivity>("both_names_ear") { texts ->
        assertTrue(texts.toString(), texts.any { it.contains("cuerda E/Mi al aire") })
        assertTrue(texts.toString(), texts.any { it == "Nivel 1 · de E/Mi a A/La" })
    }

    @Test
    fun readingSaysWhereTheNotesAreBothWays() = on<ReadingActivity>("both_names_reading") { texts ->
        assertTrue(texts.toString(), texts.any { it.contains("E/Mi está en la rayita") })
    }

    @Test
    fun chordsAreChosenByBothNames() = on<ChordsActivity>("both_names_chords") { texts ->
        assertTrue(texts.toString(), texts.contains("G/Sol"))
        assertTrue(texts.toString(), texts.any { it.startsWith("Toca E/Mi y A/La") })
    }

    @Test
    fun aHeardChordIsNamedBothWays() {
        ActivityScenario.launch(NameChordActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.showChord(listOf(45, 52, 60))
                assertEquals("Am  Lam", activity.findViewById<TextView>(R.id.nameChordNameTextView).text.toString())
                assertTrue(activity.findViewById<TextView>(R.id.nameChordNotesTextView).text.contains("A/La, E/Mi, C/Do"))
                saveScreenshot(activity.window.decorView, "both_names_name_chord")
            }
        }
    }

    @Test
    fun theJamAsksForTheOpenStringByBothNames() = on<JamActivity>("both_names_jam") { texts ->
        assertTrue(texts.toString(), texts.contains("Toca la cuerda E/Mi al aire"))
    }

    @Test
    fun theOtherScreensDoToo() {
        on<SettingsActivity>("both_names_settings") { texts -> assertTrue(texts.toString(), texts.any { it.contains("para tocar G/Sol") }) }
        on<SkillsActivity>("both_names_skills") { texts -> assertTrue(texts.toString(), texts.any { it.contains("cuerda E/Mi") }) }
    }

    /**
     * @param screenshotName Name of the picture kept for looking at. Type: String
     * @param check Gets every text on the screen. Type: (List<String>) -> Unit
     * @return Unit
     */
    private inline fun <reified A : Activity> on(screenshotName: String, crossinline check: (List<String>) -> Unit) {
        ActivityScenario.launch(A::class.java).use { scenario ->
            scenario.onActivity { activity ->
                saveScreenshot(activity.window.decorView, screenshotName)
                check(textsIn(activity.window.decorView))
            }
        }
    }

    /**
     * @param view Root to look under. Type: View
     * @return Its texts. Type: List<String>
     */
    private fun textsIn(view: View): List<String> = when (view) {
        is TextView -> listOf(view.text.toString())
        is ViewGroup -> view.children.flatMap { textsIn(it) }.toList()
        else -> emptyList()
    }
}
