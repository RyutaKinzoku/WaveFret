package com.example.wavefret.practice.reminder

import android.content.Context
import androidx.core.content.edit

/**
 * Remembers whether the player wants the daily reminder, and when. It is
 * off until they ask for it.
 *
 * Thin wrapper over SharedPreferences.
 *
 * @param context Any context. Type: Context
 */
class ReminderPreferencesStore(context: Context) {

    private val preferences = context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    /** Whether to remind. Type: Boolean */
    var isOn: Boolean
        get() = preferences.getBoolean(IS_ON, false)
        set(value) = preferences.edit { putBoolean(IS_ON, value) }

    /** When, in minutes after midnight. Type: Int */
    var minuteOfDay: Int
        get() = preferences.getInt(MINUTE_OF_DAY, DEFAULT_MINUTE_OF_DAY)
        set(value) = preferences.edit { putInt(MINUTE_OF_DAY, value) }

    private companion object {
        const val FILE_NAME = "reminder"
        const val IS_ON = "is_on"
        const val MINUTE_OF_DAY = "minute_of_day"
        const val DEFAULT_MINUTE_OF_DAY = 21 * 60
    }
}
