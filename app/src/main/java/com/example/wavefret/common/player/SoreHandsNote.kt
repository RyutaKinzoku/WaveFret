package com.example.wavefret.common.player

import android.content.Context
import androidx.core.content.edit

/**
 * When to say which pain is normal: on one day only, the first one after
 * the player gets the app or this version of it. There is no limit on
 * playing, because nobody knows a number that is right for every hand.
 *
 * @param context Any context. Type: Context
 */
class SoreHandsNote(context: Context) {

    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    /**
     * Remembers the first day it is asked about.
     *
     * @param today Local day number. Type: Long
     * @return Whether to say it today. Type: Boolean
     */
    fun isShownOn(today: Long): Boolean {
        if (!preferences.contains(DAY_KEY)) preferences.edit { putLong(DAY_KEY, today) }
        return preferences.getLong(DAY_KEY, today) == today
    }

    private companion object {
        const val PREFERENCES_NAME = "sore_hands"
        const val DAY_KEY = "shown_on"
    }
}
