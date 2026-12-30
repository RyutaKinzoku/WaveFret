package com.example.wavefret.practice

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Which letters the player can do without Do-Re-Mi. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LetterMemoryTest {

    private val memory = LetterMemory(ApplicationProvider.getApplicationContext<Application>())

    @Test
    fun aLetterIsKnownOnceItWasPlayedOnTwoDays() {
        memory.onRight("G", today = 10)
        memory.onRight("G", today = 10)
        assertFalse("twice in one day proves little", memory.isKnown("G"))
        memory.onRight("G", today = 13)
        assertTrue(memory.isKnown("G"))
        assertFalse(memory.isKnown("F♯"))
    }

    @Test
    fun needingHelpBringsTheNameBack() {
        memory.onRight("G", today = 10)
        memory.onRight("G", today = 13)
        memory.onHelped("G")
        assertFalse(memory.isKnown("G"))
    }

    @Test
    fun aFewOfTheSongsOwnLettersAreAskedTheClosestToKnownFirst() {
        memory.onRight("A", today = 10)
        assertEquals(listOf("A", "G"), memory.toAsk(listOf("G", "G", "A", "C", "B"), today = 11))
        assertEquals("not again the same day", listOf("G", "C"), memory.toAsk(listOf("G", "G", "A", "C", "B"), today = 10))
        memory.onRight("A", today = 11)
        assertEquals(listOf("C"), memory.toAsk(listOf("A", "C"), today = 12))
    }
}
