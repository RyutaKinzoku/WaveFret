package com.example.wavefret.practice

import android.content.Context
import androidx.core.content.edit
import com.example.wavefret.common.audio.OutputRoute

/**
 * Remembers the delay [ClickDelay] learned for the speaker and for each kind of headphones.
 *
 * @param context Context used to open the preferences. Type: Context
 */
class ClickDelayStore(context: Context) {

    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    /**
     * @param route How the player hears the click. Type: OutputRoute
     * @return Its delay in milliseconds, or null if it is not known yet. Type: Long?
     */
    fun load(route: OutputRoute): Long? = if (preferences.contains(route.key)) preferences.getLong(route.key, 0) else null

    /**
     * @param route How the player hears the click. Type: OutputRoute
     * @param delayMillis Its delay in milliseconds. Type: Long
     * @return Unit
     */
    fun save(route: OutputRoute, delayMillis: Long) = preferences.edit { putLong(route.key, delayMillis) }

    private companion object {
        const val PREFERENCES_NAME = "click_delay"
    }
}
