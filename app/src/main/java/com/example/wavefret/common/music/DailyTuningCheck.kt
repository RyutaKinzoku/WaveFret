package com.example.wavefret.common.music

import android.content.Context
import android.content.Intent
import androidx.core.content.edit

/**
 * Whether the open strings should be checked before playing: once a day, as
 * long as the player hasn't switched it off.
 *
 * @param context Any context. Type: Context
 */
class DailyTuningCheck(context: Context) {

    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    /** Whether the player wants the check. Type: Boolean */
    var isOn: Boolean
        get() = preferences.getBoolean(IS_ON_KEY, true)
        set(value) = preferences.edit { putBoolean(IS_ON_KEY, value) }

    /**
     * @param today Local day number. Type: Long
     * @return Whether to check before the next thing played. Type: Boolean
     */
    fun isDue(today: Long): Boolean = isOn && preferences.getLong(LAST_DAY_KEY, NEVER) != today

    /**
     * @param today Local day number of a check that was done or skipped. Type: Long
     * @return Unit
     */
    fun markDone(today: Long) = preferences.edit { putLong(LAST_DAY_KEY, today) }

    companion object {
        /** Tells the tuner that it is the day's check and should lead on by itself. Type: String */
        const val EXTRA_IS_DAILY_CHECK = "com.example.wavefret.tuner.IS_DAILY_CHECK"

        /** The tuner by name, since shared code doesn't know the screens. Type: String */
        const val TUNER_ACTIVITY = "com.example.wavefret.tuner.TunerActivity"
        private const val PREFERENCES_NAME = "tuning_check"
        private const val IS_ON_KEY = "is_on"
        private const val LAST_DAY_KEY = "last_day"
        private const val NEVER = -1L

        /**
         * @param context Any context. Type: Context
         * @return Opens the tuner for the day's check, on top of the screen to play on. Type: Intent
         */
        fun tunerIntent(context: Context): Intent = Intent().setClassName(context, TUNER_ACTIVITY).putExtra(EXTRA_IS_DAILY_CHECK, true)
    }
}
