package com.example.wavefret.practice.reminder

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.wavefret.R
import com.example.wavefret.common.ui.WaveFretActivity
import com.example.wavefret.common.ui.applySystemBarPadding
import com.example.wavefret.practice.jam.JamActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import java.util.Calendar

/**
 * Makes playing easier to start than a feed: one reminder a day at the time
 * the player usually starts scrolling, a widget with the day's practice, and
 * an icon for the spot where the feed's icon is.
 *
 * Android framework glue; verified in rendered screens and on-device.
 */
class HabitActivity : WaveFretActivity() {

    private val reminderPreferencesStore by lazy { ReminderPreferencesStore(this) }
    private lateinit var reminderSwitch: MaterialSwitch
    private lateinit var timeButton: MaterialButton

    private val requestNotificationPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) turnReminder(isOn = true) else {
            reminderSwitch.isChecked = false
            Snackbar.make(reminderSwitch, R.string.habit_notifications_needed, Snackbar.LENGTH_LONG).show()
        }
    }

    /**
     * @param savedInstanceState Previously saved state, or null on first creation. Type: Bundle?
     * @return Unit
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_habit)
        findViewById<View>(R.id.habitRoot).applySystemBarPadding(applyTop = true, applyBottom = true)
        findViewById<MaterialToolbar>(R.id.topAppBar).apply {
            setTitle(R.string.habit_title)
            setNavigationOnClickListener { finish() }
        }
        findViewById<View>(R.id.habitWidgetButton).setOnClickListener { addWidget() }
        findViewById<View>(R.id.habitPinButton).setOnClickListener { addToHomeScreen() }
        reminderSwitch = findViewById(R.id.habitReminderSwitch)
        timeButton = findViewById(R.id.habitTimeButton)
        reminderSwitch.isChecked = reminderPreferencesStore.isOn
        reminderSwitch.setOnCheckedChangeListener { _, isChecked -> if (isChecked) askThenTurnOn() else turnReminder(isOn = false) }
        timeButton.setOnClickListener { chooseTime() }
        showTime()
    }

    /**
     * @return Unit
     */
    private fun addWidget() {
        val hasAsked = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            AppWidgetManager.getInstance(this)?.requestPinAppWidget(ComponentName(this, TodayWidget::class.java), null, null) == true
        if (!hasAsked) Snackbar.make(timeButton, R.string.habit_widget_unsupported, Snackbar.LENGTH_LONG).show()
    }

    /**
     * @return Unit
     */
    private fun addToHomeScreen() {
        val shortcut = ShortcutInfoCompat.Builder(this, SHORTCUT_ID)
            .setShortLabel(getString(R.string.jam_title))
            .setIcon(IconCompat.createWithResource(this, R.mipmap.ic_launcher))
            .setIntent(Intent(this, JamActivity::class.java).setAction(Intent.ACTION_VIEW))
            .build()
        if (!ShortcutManagerCompat.requestPinShortcut(this, shortcut, null)) {
            Snackbar.make(timeButton, R.string.habit_pin_unsupported, Snackbar.LENGTH_LONG).show()
        }
    }

    /**
     * @return Unit
     */
    private fun askThenTurnOn() {
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else turnReminder(isOn = true)
    }

    /**
     * @param isOn Whether to remind. Type: Boolean
     * @return Unit
     */
    private fun turnReminder(isOn: Boolean) {
        reminderPreferencesStore.isOn = isOn
        DailyReminder.schedule(this)
        showTime()
    }

    /**
     * @return Unit
     */
    private fun chooseTime() {
        val minuteOfDay = reminderPreferencesStore.minuteOfDay
        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(if (DateFormat.is24HourFormat(this)) TimeFormat.CLOCK_24H else TimeFormat.CLOCK_12H)
            .setHour(minuteOfDay / MINUTES_PER_HOUR)
            .setMinute(minuteOfDay % MINUTES_PER_HOUR)
            .setTitleText(R.string.habit_reminder_time_title)
            .build()
        picker.addOnPositiveButtonClickListener {
            reminderPreferencesStore.minuteOfDay = picker.hour * MINUTES_PER_HOUR + picker.minute
            turnReminder(isOn = true)
        }
        picker.show(supportFragmentManager, TIME_PICKER_TAG)
    }

    /**
     * @return Unit
     */
    private fun showTime() {
        val minuteOfDay = reminderPreferencesStore.minuteOfDay
        val time = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, minuteOfDay / MINUTES_PER_HOUR)
            set(Calendar.MINUTE, minuteOfDay % MINUTES_PER_HOUR)
        }.time
        timeButton.text = getString(R.string.habit_reminder_time, DateFormat.getTimeFormat(this).format(time))
        timeButton.isEnabled = reminderPreferencesStore.isOn
    }

    private companion object {
        const val SHORTCUT_ID = "jam_pinned"
        const val TIME_PICKER_TAG = "time"
        const val MINUTES_PER_HOUR = 60
    }
}
