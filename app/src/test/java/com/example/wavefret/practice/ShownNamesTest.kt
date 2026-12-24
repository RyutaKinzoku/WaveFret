package com.example.wavefret.practice

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.practice.showpiece.PartyRiffs
import com.example.wavefret.practice.songsearch.SongsToLearn
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Names stored in English are only translated when shown, so progress survives a change of language. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ShownNamesTest {

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val storedNames = AppContainer(app).allExercises().map { it.title } +
        PartyRiffs.all.flatMap { listOf(it.title, it.artist) } + SongsToLearn.all.flatMap { listOf(it.title, it.artist) }

    @Test
    fun inEnglishEveryNameIsShownAsStored() {
        storedNames.forEach { assertEquals(it, ShownNames.of(app.resources, it)) }
    }

    @Test
    @Config(qualifiers = "es-rMX")
    fun inSpanishTheAppsOwnNamesAreTranslated() {
        assertEquals("Contar silencios", ShownNames.of(app.resources, "Counting rests"))
        assertEquals("Himno a la alegría", ShownNames.of(app.resources, "Ode to Joy"))
        assertEquals("Tradicional", ShownNames.of(app.resources, "Traditional"))
    }

    @Test
    @Config(qualifiers = "es-rMX")
    fun songsAndThePlayersOwnTitlesStayAsTheyAre() {
        assertEquals("Billie Jean", ShownNames.of(app.resources, "Billie Jean"))
        assertEquals("My riff", ShownNames.of(app.resources, "My riff"))
    }
}
