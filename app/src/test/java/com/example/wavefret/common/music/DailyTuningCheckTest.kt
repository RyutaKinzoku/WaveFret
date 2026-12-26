package com.example.wavefret.common.music

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The strings are checked once a day, before the first thing played. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DailyTuningCheckTest {

    private val check = DailyTuningCheck(ApplicationProvider.getApplicationContext<Application>())

    @Test
    fun itIsDueOncePerDay() {
        assertTrue(check.isDue(today = 100))
        check.markDone(today = 100)

        assertFalse(check.isDue(today = 100))
        assertTrue(check.isDue(today = 101))
    }

    @Test
    fun itCanBeSwitchedOff() {
        check.isOn = false

        assertFalse(check.isDue(today = 100))
    }
}
