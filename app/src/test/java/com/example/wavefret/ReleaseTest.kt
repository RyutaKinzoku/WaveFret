package com.example.wavefret

import android.app.Application
import android.content.Intent
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.settings.SettingsActivity
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

/** What Google Play needs from the app and its page. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReleaseTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun theAppHasAnIdGooglePlayAccepts() {
        assertEquals("io.github.ryutakinzoku.wavefret", application.packageName)
    }

    @Test
    fun theJamShortcutOpensThisApp() {
        val shortcuts = application.resources.getXml(R.xml.shortcuts)
        val targets = generateSequence { shortcuts.next().takeIf { it != XmlPullParser.END_DOCUMENT } }
            .filter { it == XmlPullParser.START_TAG && shortcuts.name == "intent" }
            .map { shortcuts.getAttributeValue("http://schemas.android.com/apk/res/android", "targetPackage") }.toList()

        assertEquals(listOf(application.packageName), targets)
    }

    @Test
    fun settingsOpensThePrivacyPolicy() {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<View>(R.id.settingsPrivacyButton).performClick()

                val opened = shadowOf(activity).nextStartedActivity
                assertEquals(Intent.ACTION_VIEW, opened.action)
                assertEquals("https://ryutakinzoku.github.io/WaveFret/privacy/", opened.dataString)
            }
        }
    }

    @Test
    fun theStorePageFitsGooglesLimitsInBothLanguages() {
        val page = File("../docs/store/store-page.md").readText()
        val limits = mapOf("Name" to 30, "Short description" to 80, "Full description" to 4_000)
        val languages = page.split(Regex("(?m)^## (?:English|Español)\n")).drop(1)

        assertEquals(2, languages.size)
        for (language in languages) for ((name, limit) in limits) {
            val text = language.substringAfter("### $name\n").substringBefore("\n#").trim()
            assertTrue("$name has ${text.length}", text.length in 1..limit)
        }
    }
}
