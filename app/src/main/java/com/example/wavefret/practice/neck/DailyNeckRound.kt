package com.example.wavefret.practice.neck

import android.content.Context
import androidx.core.content.edit
import com.example.wavefret.practice.neck.NeckStore.Companion.PREFERENCES_NAME

/**
 * Whether the day's practice starts with a few notes of the neck: once a
 * day, as long as the player hasn't switched it off.
 *
 * @param context Any context. Type: Context
 */
class DailyNeckRound(context: Context) {

    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    /** Whether the player wants it. Type: Boolean */
    var isOn: Boolean
        get() = preferences.getBoolean(IS_ON_KEY, true)
        set(value) = preferences.edit { putBoolean(IS_ON_KEY, value) }

    /**
     * @param today Local day number. Type: Long
     * @return Whether it comes before today's practice. Type: Boolean
     */
    fun isDue(today: Long): Boolean = isOn && preferences.getLong(LAST_DAY_KEY, NEVER) != today

    /**
     * @param today Local day number on which it was played or skipped. Type: Long
     * @return Unit
     */
    fun markDone(today: Long) = preferences.edit { putLong(LAST_DAY_KEY, today) }

    companion object {
        /** About a minute, so that the song still gets the time. Type: Int */
        const val QUESTIONS = 8
        private const val IS_ON_KEY = "is_on"
        private const val LAST_DAY_KEY = "last_day"
        private const val NEVER = -1L
    }
}
