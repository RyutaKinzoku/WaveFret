package com.example.wavefret.screens

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Looper
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.MainActivity
import com.example.wavefret.R
import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.common.player.SoreHandsNote
import com.example.wavefret.practice.LessonEditorActivity
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.SongLibraryActivity
import com.example.wavefret.practice.daily.Gig
import com.example.wavefret.practice.jam.MineralsActivity
import com.example.wavefret.practice.neck.NeckActivity
import com.example.wavefret.practice.showpiece.Setlist
import com.example.wavefret.practice.showpiece.SetlistActivity
import com.example.wavefret.practice.showpiece.Showpiece
import com.example.wavefret.tuner.TunerActivity
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The user manuals in `docs/manual`: takes their pictures, and checks that what they name is in the app. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ManualTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()

    private fun take(screen: Class<out Activity>, name: String, intent: Intent = Intent(application, screen)) {
        ActivityScenario.launch<Activity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                shadowOf(Looper.getMainLooper()).idle()
                if (name.endsWith("write")) activity.findViewById<View>(R.id.writeAddNoteButton).performClick()
                shadowOf(Looper.getMainLooper()).idle()
                saveScreenshot(activity.window.decorView, name)
            }
        }
    }

    private fun takePictures(language: String) {
        val container = AppContainer(application)
        val today = LocalDay.of(System.currentTimeMillis())
        SoreHandsNote(application).isShownOn(0L)
        container.setlistRepository.save(
            Setlist(listOf(Showpiece("Ode to Joy", stepsDone = 4, daysFromMemory = 3, lastDayFromMemory = today), Showpiece("Jingle Bells", stepsDone = 1)))
        )
        container.gigRepository.save(Gig(if (language == "es") "Fiesta" else "Party", today + 40, today, listOf("Ode to Joy", "Jingle Bells")))
        take(MainActivity::class.java, "manual_${language}_home")
        take(TunerActivity::class.java, "manual_${language}_tuner")
        take(SetlistActivity::class.java, "manual_${language}_riffs")
        take(PracticeActivity::class.java, "manual_${language}_practice")
        take(MineralsActivity::class.java, "manual_${language}_minerals")
        take(NeckActivity::class.java, "manual_${language}_neck")
        take(SongLibraryActivity::class.java, "manual_${language}_library")
        take(LessonEditorActivity::class.java, "manual_${language}_write", LessonEditorActivity.intentForNewSong(application))
    }

    @Test
    fun picturesInEnglish() = takePictures("en")

    @Test
    @Config(qualifiers = "es-rMX-w411dp-h891dp-xxhdpi")
    fun picturesInSpanish() = takePictures("es")

    /** In the manuals bold is only for words on the screen, so a renamed button shows up here. */
    @Test
    fun everyBoldWordIsOnTheScreen() {
        for ((page, folder) in mapOf("en.html" to "values", "es.html" to "values-es")) {
            val strings = stringsIn("values") + stringsIn(folder)
            val shown = (if (folder == "values") stringsIn(folder) else strings).values.toSet()
            val named = Regex("<b>(.*?)</b>").findAll(File("../docs/manual/$page").readText()).map { it.groupValues[1].replace("&amp;", "&") }.toSet()
            assertTrue("$page names buttons", named.size > 50)
            assertEquals("$page names what the app doesn't show", emptySet<String>(), named - shown)
        }
    }

    private fun stringsIn(folder: String): Map<String, String> {
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/$folder/strings.xml")).getElementsByTagName("string")
        return (0 until nodes.length).associate { index ->
            nodes.item(index).let { it.attributes.getNamedItem("name").nodeValue to it.textContent.replace("\\'", "'").replace("\\\"", "\"") }
        }
    }
}
