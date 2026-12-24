package com.example.wavefret.practice.reminder

import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.os.Looper
import androidx.core.app.LocaleManagerCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.common.appearance.AppLanguage
import com.example.wavefret.common.appearance.applyLanguage
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult
import com.example.wavefret.settings.SettingsActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Sends the reminder's alarm for real, under Robolectric. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DailyReminderTest {

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
    private val notifications = shadowOf(app.getSystemService(NotificationManager::class.java))

    @Before
    fun turnItOn() {
        ReminderPreferencesStore(app).isOn = true
    }

    /** What the alarm itself delivers. */
    @Suppress("DEPRECATION")
    private fun alarmGoesOff() {
        DailyReminder.schedule(app)
        val alarm = shadowOf(alarms.peekNextScheduledAlarm()!!.operation).savedIntent
        DailyReminder().onReceive(app, alarm)
    }

    @Test
    fun itRemindsAndSetsTheNextOne() {
        alarmGoesOff()

        assertEquals(1, notifications.size())
        assertEquals(1, alarms.scheduledAlarms.size)
    }

    @Test
    fun itStaysQuietOnADayAlreadyPlayed() {
        val container = AppContainer(app)
        container.practiceResultsRepository.record(PracticeResult("Jam", PracticeMode.TEMPO, 90, 9, 1, container.clock.currentTimeMillis()))

        alarmGoesOff()

        assertEquals(0, notifications.size())
        assertEquals(1, alarms.scheduledAlarms.size)
    }

    @Test
    fun restartingThePhoneSetsItAgainWithoutReminding() {
        DailyReminder().onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED))

        assertEquals(0, notifications.size())
        assertEquals(1, alarms.scheduledAlarms.size)
    }

    @Test
    fun turnedOffItLeavesNothingBehind() {
        DailyReminder.schedule(app)
        ReminderPreferencesStore(app).isOn = false

        DailyReminder.schedule(app)

        assertNull(alarms.peekNextScheduledAlarm())
    }

    @Test
    @Config(sdk = [30])
    fun itSpeaksTheLanguageChosenInTheApp() {
        ActivityScenario.launch(SettingsActivity::class.java).use {
            applyLanguage(AppLanguage.SPANISH)
            // AppCompat stores the choice on a thread of its own.
            val deadline = System.nanoTime() + 5_000_000_000
            while (LocaleManagerCompat.getApplicationLocales(app).isEmpty && System.nanoTime() < deadline) {
                shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(10)
            }

            alarmGoesOff()
        }

        val title = notifications.allNotifications.single().extras.getString(Notification.EXTRA_TITLE)
        assertEquals("¿Un riff antes del scroll?", title)
        applyLanguage(AppLanguage.SYSTEM)
    }
}
