package com.example.wavefret.practice.memorize

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.BuiltInExercises
import com.example.wavefret.practice.TabTextParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Helping with the next note, and only that one, when nothing comes. */
class StuckWatchTest {

    /** 90 BPM: a beat is 667 ms. The first two notes last half a beat, the sixth two beats. */
    private val phrase = BuiltInExercises(TabTextParser(BassTunings.STANDARD)).all().first { it.title == "Happy Birthday" }.excerpt(0..11)

    @Test
    fun aNoteIsShownFourSecondsAfterItWasDue() {
        val watch = StuckWatch(phrase, startMillis = 1_000)
        assertNull(watch.onProgress(noteIndex = 0, nowMillis = 4_900))
        assertEquals(0, watch.onProgress(noteIndex = 0, nowMillis = 5_000))
        assertTrue(watch.hasHelped)
    }

    @Test
    fun eachNoteThatComesStartsTheWaitAgain() {
        val watch = StuckWatch(phrase, startMillis = 0)
        assertNull(watch.onProgress(noteIndex = 1, nowMillis = 3_900))
        assertNull(watch.onProgress(noteIndex = 1, nowMillis = 8_200))
        assertEquals(1, watch.onProgress(noteIndex = 1, nowMillis = 8_240))
        assertNull("only that one note", watch.onProgress(noteIndex = 2, nowMillis = 8_300))
    }

    @Test
    fun aLongNoteIsLeftToRingFirst() {
        val watch = StuckWatch(phrase, startMillis = 0)
        assertNull(watch.onProgress(noteIndex = 6, nowMillis = 1_000))
        assertNull(watch.onProgress(noteIndex = 6, nowMillis = 6_300))
        assertEquals(6, watch.onProgress(noteIndex = 6, nowMillis = 6_340))
    }

    @Test
    fun aPlayerWhoKnowsItSeesNothing() {
        val watch = StuckWatch(phrase, startMillis = 0)
        for (note in 0..11) assertNull(watch.onProgress(note, nowMillis = note * 1_500L))
        assertFalse(watch.hasHelped)
    }
}
