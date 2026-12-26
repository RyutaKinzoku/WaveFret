package com.example.wavefret.practice.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.TaskStackBuilder
import androidx.core.content.ContextCompat
import com.example.wavefret.AppContainer
import com.example.wavefret.R
import com.example.wavefret.practice.daily.DailyPart
import com.example.wavefret.practice.daily.DailyTexts
import com.example.wavefret.practice.progression.PracticeStatsCalculator
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Sets and receives the daily alarm behind the reminder. Each alarm sets
 * the next one, and restarting the phone or changing its clock sets it
 * again. It is approximate on purpose: nobody needs it to the second, and
 * exact alarms cost battery and a permission.
 *
 * Android framework glue around the tested [ReminderPlanner]; verified on-device.
 */
class DailyReminder : BroadcastReceiver() {

    /**
     * @param context Context the alarm arrives in. Type: Context
     * @param intent The alarm, or the system's news of a restart or clock change. Type: Intent
     * @return Unit
     */
    override fun onReceive(context: Context, intent: Intent) {
        if (!ReminderPreferencesStore(context).isOn) return
        if (intent.action == ACTION_REMIND) remindIfNeeded(context)
        schedule(context)
    }

    /**
     * @param context Any context. Type: Context
     * @return Unit
     */
    private fun remindIfNeeded(context: Context) {
        val appContainer = AppContainer(context)
        val results = appContainer.practiceResultsRepository.listResults()
        val nowMillis = appContainer.clock.currentTimeMillis()
        val timeZone = TimeZone.getDefault()
        if (!ReminderPlanner.isNeeded(results.map { it.completedAtMillis }, nowMillis, timeZone)) return
        val utcOffsetMillis = timeZone.getOffset(nowMillis)
        val streakDays = PracticeStatsCalculator()
            .calculate(results, nowMillis, utcOffsetMillis).currentStreakDays
        val message = ReminderPlanner.messageFor(TimeUnit.MILLISECONDS.toDays(nowMillis + utcOffsetMillis), streakDays)
        // Before Android 13 only screens know the language chosen in the app.
        val localized = ContextCompat.getContextForLanguage(context)
        show(localized, textOf(localized, message, streakDays))
    }

    /**
     * @param context Any context. Type: Context
     * @param message What to say. Type: ReminderMessage
     * @param streakDays Days in a row. Type: Int
     * @return It in words. Type: String
     */
    private fun textOf(context: Context, message: ReminderMessage, streakDays: Int): String = when (message) {
        ReminderMessage.BAND_IS_READY -> context.getString(R.string.reminder_band_is_ready)
        ReminderMessage.NEVER_PLAYED_RIFF -> context.getString(R.string.reminder_never_played)
        ReminderMessage.THREE_MINUTES -> context.getString(R.string.reminder_three_minutes)
        ReminderMessage.FINGERS_REMEMBER -> context.getString(R.string.reminder_fingers_remember)
        ReminderMessage.STREAK -> context.resources.getQuantityString(R.plurals.reminder_streak, streakDays, streakDays)
    }

    /**
     * @param context Any context. Type: Context
     * @param text What to say. Type: String
     * @return Unit
     */
    private fun show(context: Context, text: String) {
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notificationManager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val day = AppContainer(context).dailySet()
        val openToday = TaskStackBuilder.create(context).addNextIntentWithParentStack(DailyTexts.intentFor(context, day, day.next ?: DailyPart.JAM))
            .getPendingIntent(0, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_music_note)
            .setContentTitle(context.getString(R.string.reminder_title))
            .setContentText(text)
            .setContentIntent(openToday)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        private const val ACTION_REMIND = "com.example.wavefret.action.REMIND"
        private const val CHANNEL_ID = "daily_reminder"
        private const val NOTIFICATION_ID = 21
        private val WINDOW_MILLIS = TimeUnit.MINUTES.toMillis(10)

        /**
         * Sets the next reminder, or removes it if the player turned it off.
         *
         * @param context Any context. Type: Context
         * @return Unit
         */
        fun schedule(context: Context) {
            val preferences = ReminderPreferencesStore(context)
            val alarmManager = context.getSystemService(AlarmManager::class.java)
            val alarm = PendingIntent.getBroadcast(
                context, 0, Intent(context, DailyReminder::class.java).setAction(ACTION_REMIND),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            if (!preferences.isOn) return alarmManager.cancel(alarm)
            val nextMillis = ReminderPlanner.nextTimeMillis(AppContainer(context).clock.currentTimeMillis(), preferences.minuteOfDay, TimeZone.getDefault())
            alarmManager.setWindow(AlarmManager.RTC_WAKEUP, nextMillis, WINDOW_MILLIS, alarm)
        }
    }
}
