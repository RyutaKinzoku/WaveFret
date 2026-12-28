package com.example.wavefret.screens

import android.app.Activity
import android.app.AlarmManager
import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.MainActivity
import com.example.wavefret.R
import com.example.wavefret.common.music.DailyTuningCheck
import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.practice.daily.DailySet
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult
import com.example.wavefret.practice.reminder.HabitActivity
import com.example.wavefret.practice.reminder.ReminderPreferencesStore
import com.example.wavefret.practice.reminder.TodayWidget
import com.example.wavefret.settings.SettingsActivity
import com.example.wavefret.tuner.TunerActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** The reminder can be found, and the widget says the same as Home. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class RemindersScreenTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val container = AppContainer(application)
    private val today = LocalDay.of(System.currentTimeMillis())
    private val widgets = shadowOf(AppWidgetManager.getInstance(application))
    private val alarms = shadowOf(application.getSystemService(AlarmManager::class.java))

    private inline fun <reified A : Activity> on(noinline check: (A) -> Unit) {
        ActivityScenario.launch(A::class.java).use { it.onActivity(check) }
    }

    private fun record(title: String, daysAgo: Int = 0) = container.practiceResultsRepository.record(
        PracticeResult(title, PracticeMode.TEMPO, 100, 11, 0, System.currentTimeMillis() - TimeUnit.DAYS.toMillis(daysAgo.toLong()))
    )

    private fun addWidget(): Int = widgets.createWidget(TodayWidget::class.java, R.layout.widget_today)
    private fun View.says(id: Int) = findViewById<TextView>(id).text.toString()
    private fun Int.assertShows(streak: String, title: String, detail: String) = widgets.getViewFor(this).let {
        assertEquals(listOf(streak, title, detail), listOf(it.says(R.id.widgetStreakTextView), it.says(R.id.widgetTitleTextView), it.says(R.id.widgetDetailTextView)))
    }

    @Test
    fun homeAndSettingsLeadToTheReminderAndTheWidget() {
        on<MainActivity> { activity ->
            activity.findViewById<View>(R.id.homeHabitCard).performClick()
            assertEquals(HabitActivity::class.java.name, shadowOf(activity).nextStartedActivity.component?.className)
        }
        on<SettingsActivity> { activity ->
            activity.findViewById<View>(R.id.settingsReminderButton).performClick()
            assertEquals(HabitActivity::class.java.name, shadowOf(activity).nextStartedActivity.component?.className)
        }
        on<HabitActivity> { activity ->
            assertTrue(activity.findViewById<View>(R.id.habitWidgetButton).isShown)
            saveScreenshot(activity.window.decorView, "reminder_and_widget_dark")
        }
    }

    @Test
    fun theReminderIsOfferedOnceAfterADayThatCounts() {
        fun offer(activity: Activity): TextView? = activity.window.decorView.findViewById(com.google.android.material.R.id.snackbar_text)
        on<MainActivity> { assertEquals("not before playing", null, offer(it)) }
        record("Open strings")
        on<MainActivity> { activity ->
            assertEquals("Want a reminder tomorrow?", offer(activity)?.text)
            shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(500))
            saveScreenshot(activity.window.decorView, "home_reminder_offer_dark")
            val bottomOfOffer = IntArray(2).also { place -> offer(activity)?.getLocationInWindow(place) }[1] + (offer(activity)?.height ?: 0)
            val topOfDay = IntArray(2).also(activity.findViewById<View>(R.id.homeDailyContainer)::getLocationInWindow)[1]
            assertTrue("it never covers what starts the day: $bottomOfOffer, $topOfDay", bottomOfOffer <= topOfDay)
            activity.findViewById<View>(com.google.android.material.R.id.snackbar_action).performClick()
            assertEquals(HabitActivity::class.java.name, shadowOf(activity).nextStartedActivity.component?.className)
        }
        on<MainActivity> { assertEquals("only once", null, offer(it)) }
    }

    @Test
    fun nobodyWithAReminderIsOfferedOne() {
        ReminderPreferencesStore(application).isOn = true
        record("Open strings")
        on<MainActivity> { assertEquals(null, it.window.decorView.findViewById<View>(com.google.android.material.R.id.snackbar_text)) }
    }

    @Test
    fun theWidgetFollowsTheDay() {
        listOf(1, 2).forEach { record("Open strings", daysAgo = it) }
        val id = addWidget()
        id.assertShows("2", "Play a little today", "Next: Counting rests")

        container.playedNotes.add(today, 30)
        TodayWidget.refresh(application)
        id.assertShows("3", "Today counts", "Next: Counting rests")

        repeat(3) { record("Jingle Bells (part)") }
        record(DailySet.JAM_TITLE)
        TodayWidget.refresh(application)
        id.assertShows("3", "Full day", "See you tomorrow")
    }

    @Test
    fun theWidgetSaysWhenTheStreakWouldEndAndNeverShowsAZero() {
        val id = addWidget()
        assertFalse("nothing to count yet", widgets.getViewFor(id).findViewById<View>(R.id.widgetStreakGroup).isVisible)
        listOf(9, 10).forEach { record("Open strings", daysAgo = it) }
        TodayWidget.refresh(application)
        id.assertShows("2", "Play a little today", "Next: Counting rests")
        assertEquals("Days played", widgets.getViewFor(id).says(R.id.widgetStreakLabelTextView))

        listOf(1, 3, 4).forEach { record("Open strings", daysAgo = it) }
        TodayWidget.refresh(application)
        assertEquals("Play today to keep your streak", widgets.getViewFor(id).says(R.id.widgetTitleTextView))
    }

    /** Otherwise it would say "Today counts" all of the next morning. */
    @Test
    fun theWidgetIsDrawnAgainAfterMidnight() {
        addWidget()

        val alarm = alarms.scheduledAlarms.single()
        val midnight = Calendar.getInstance().apply { timeInMillis = alarm.triggerAtMs }
        assertEquals(listOf(0, 0), listOf(midnight.get(Calendar.HOUR_OF_DAY), midnight.get(Calendar.MINUTE)))
        assertEquals(today + 1, LocalDay.of(alarm.triggerAtMs))
        assertEquals("it doesn't wake the phone", AlarmManager.RTC, alarm.getType())
    }

    @Test
    fun leavingAnyScreenUpdatesTheWidget() {
        val id = addWidget()
        on<SettingsActivity> { container.playedNotes.add(today, 30) }
        id.assertShows("1", "Today counts", "Next: Counting rests")
    }

    @Test
    fun withoutAWidgetNothingIsScheduled() {
        TodayWidget.refresh(application)
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }

    /** The first practice of the day starts by checking the strings, from the widget too. */
    @Test
    fun touchingTheWidgetOpensTheNextPartWithTheTunerFirst() {
        val id = addWidget()
        widgets.getViewFor(id).findViewById<View>(R.id.widgetRoot).performClick()
        assertEquals(TunerActivity::class.java.name, shadowOf(application).nextStartedActivity.component?.className)

        DailyTuningCheck(application).markDone(today)
        record("Open strings")
        TodayWidget.refresh(application)
        while (shadowOf(application).nextStartedActivity != null) Unit
        widgets.getViewFor(id).findViewById<View>(R.id.widgetRoot).performClick()
        val opened = generateSequence { shadowOf(application).nextStartedActivity }.map { it.component?.className }.toList()
        assertFalse(TunerActivity::class.java.name in opened)
        assertEquals("the next part, and nothing under it", 1, opened.size)
        assertNotNull(opened.firstOrNull())
    }

    /** Whoever leaves a song half written and touches the widget finds it again on the way back. */
    @Test
    fun theWidgetNeverClosesWhatWasOpen() {
        val id = addWidget()
        val started = mutableListOf<Int>()
        for (isDayFull in listOf(false, true)) {
            if (isDayFull) {
                repeat(3) { record("Jingle Bells (part)") }
                record("Open strings")
                record(DailySet.JAM_TITLE)
                TodayWidget.refresh(application)
            }
            widgets.getViewFor(id).findViewById<View>(R.id.widgetRoot).performClick()
            started += generateSequence { shadowOf(application).nextStartedActivity }.map { it.flags }.toList()
        }
        assertTrue(started.isNotEmpty())
        assertTrue("the open task comes to the front", started.any { it and Intent.FLAG_ACTIVITY_NEW_TASK != 0 })
        assertTrue(started.all { it and (Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP) == 0 })
    }

    /** One row of a home screen, dark, light and in Spanish. */
    @Test
    fun theWidgetIsNeverCutOff() = theWidgetFitsOneRow("widget_dark")

    @Test
    @Config(qualifiers = "es-w411dp-h891dp-notnight-xxhdpi")
    fun theWidgetIsNeverCutOffInSpanish() = theWidgetFitsOneRow("widget_light_es")

    private fun theWidgetFitsOneRow(name: String) {
        listOf(1, 2).forEach { record("Open strings", daysAgo = it) }
        val id = addWidget()
        on<HabitActivity> { activity ->
            val density = activity.resources.displayMetrics.density
            val view = widgets.getViewFor(id)
            view.measure(View.MeasureSpec.makeMeasureSpec((320 * density).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec((60 * density).toInt(), View.MeasureSpec.EXACTLY))
            view.layout(0, 0, view.measuredWidth, view.measuredHeight)
            val label = view.findViewById<TextView>(R.id.widgetStreakLabelTextView)
            assertTrue("the whole label shows", label.bottom <= (label.parent as View).height && label.height >= label.lineHeight)
            assertTrue((label.parent as View).let { it.top >= 0 && it.bottom <= view.height })
            saveScreenshot(view, name)
        }
    }
}
