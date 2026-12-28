package com.example.wavefret.practice.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.example.wavefret.AppContainer
import com.example.wavefret.R
import com.example.wavefret.practice.daily.DailyTexts
import com.example.wavefret.practice.daily.DayState
import com.example.wavefret.practice.daily.Today
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * The home screen widget: the streak, whether today counts, and what is
 * next. Touching it opens that. It is drawn again when the player leaves a
 * screen of the app and just after midnight, when what it said is over.
 *
 * Android framework glue around [Today].
 */
class TodayWidget : AppWidgetProvider() {

    /**
     * @param context Context the news arrives in. Type: Context
     * @param intent The widget's own events, midnight, or the system's news of a restart, clock or language change. Type: Intent
     * @return Unit
     */
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action in REASONS_TO_DRAW) refresh(context)
    }

    /**
     * @param context Any context. Type: Context
     * @param appWidgetManager Draws widgets. Type: AppWidgetManager
     * @param appWidgetIds The widgets to draw. Type: IntArray
     * @return Unit
     */
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) = draw(context, appWidgetManager, appWidgetIds)

    companion object {
        private const val ACTION_NEW_DAY = "com.example.wavefret.action.NEW_DAY"
        private const val OPEN_REQUEST = 1
        private const val MIDNIGHT = 0
        private val WINDOW_MILLIS = TimeUnit.MINUTES.toMillis(10)
        private val REASONS_TO_DRAW = setOf(
            ACTION_NEW_DAY, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_LOCALE_CHANGED
        )

        /**
         * Draws the widget again, if the player has put it anywhere.
         *
         * @param context Any context. Type: Context
         * @return Unit
         */
        fun refresh(context: Context) {
            // Not every device has widgets
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidget::class.java))
            if (ids.isNotEmpty()) draw(context, manager, ids)
        }

        /**
         * @param context Any context. Type: Context
         * @param manager Draws widgets. Type: AppWidgetManager
         * @param ids The widgets to draw. Type: IntArray
         * @return Unit
         */
        private fun draw(context: Context, manager: AppWidgetManager, ids: IntArray) {
            manager.updateAppWidget(ids, viewsFor(context, AppContainer(context).today()))
            val newDay = PendingIntent.getBroadcast(
                context, 0, Intent(context, TodayWidget::class.java).setAction(ACTION_NEW_DAY),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val midnightMillis = ReminderPlanner.nextTimeMillis(System.currentTimeMillis(), MIDNIGHT, TimeZone.getDefault())
            // Nobody looks at a widget while the phone sleeps, so it doesn't wake it
            context.getSystemService(AlarmManager::class.java).setWindow(AlarmManager.RTC, midnightMillis, WINDOW_MILLIS, newDay)
        }

        /**
         * @param context Any context. Type: Context
         * @param today Today at a glance. Type: Today
         * @return The widget. Type: RemoteViews
         */
        private fun viewsFor(context: Context, today: Today): RemoteViews {
            // Before Android 13 only screens know the language chosen in the app
            val resources = ContextCompat.getContextForLanguage(context).resources
            val stats = today.stats
            val hasStreak = stats.currentStreakDays > 0
            val title = when {
                today.state == DayState.FULL -> R.string.widget_full_day
                today.state == DayState.COUNTED -> R.string.widget_today_counts
                stats.isLastChance && stats.currentStreakDays > 1 -> R.string.widget_last_chance
                else -> R.string.widget_play_today
            }
            val detail = today.set.next?.let { resources.getString(R.string.daily_next, DailyTexts.nameOf(resources, today.set, it)) }
                ?: resources.getString(R.string.widget_see_you)
            return RemoteViews(context.packageName, R.layout.widget_today).apply {
                // A streak that ended is not shown as a zero: the days played are never lost
                setViewVisibility(R.id.widgetStreakGroup, if (stats.daysPlayed > 0) View.VISIBLE else View.GONE)
                setTextViewText(R.id.widgetStreakTextView, (if (hasStreak) stats.currentStreakDays else stats.daysPlayed).toString())
                setTextViewText(R.id.widgetStreakLabelTextView, resources.getString(if (hasStreak) R.string.home_stat_streak else R.string.home_stat_days_played))
                setTextViewText(R.id.widgetTitleTextView, resources.getString(title))
                setTextViewText(R.id.widgetDetailTextView, detail)
                setOnClickPendingIntent(R.id.widgetRoot, DailyTexts.openNext(context, today.set, OPEN_REQUEST))
            }
        }
    }
}
