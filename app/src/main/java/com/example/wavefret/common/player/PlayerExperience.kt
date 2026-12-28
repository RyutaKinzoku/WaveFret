package com.example.wavefret.common.player

import android.content.Context
import androidx.core.content.edit

/** How long the player has played, in their own words. */
enum class PlayerExperience {
    NEW, KNOWS_SONGS, PLAYED_FOR_YEARS;

    /** Whether lessons open at full speed and one clean run passes them. Type: Boolean */
    val isExperienced: Boolean get() = this == PLAYED_FOR_YEARS
}

/**
 * Remembers how long the player says they have played.
 *
 * @param context Context used to open the preferences. Type: Context
 */
class ExperiencePreference(context: Context) {

    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    /** What they said; new until they say otherwise. Type: PlayerExperience */
    var experience: PlayerExperience
        get() = PlayerExperience.entries.firstOrNull { it.name == preferences.getString(EXPERIENCE_KEY, null) } ?: PlayerExperience.NEW
        set(value) = preferences.edit { putString(EXPERIENCE_KEY, value.name) }

    private companion object {
        const val PREFERENCES_NAME = "player"
        const val EXPERIENCE_KEY = "experience"
    }
}
