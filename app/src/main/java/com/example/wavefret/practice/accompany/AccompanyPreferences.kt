package com.example.wavefret.practice.accompany

import android.content.Context
import androidx.core.content.edit

/**
 * Remembers the chords the player last wrote and how they like them named.
 * Thin SharedPreferences wrapper, verified on-device.
 *
 * @param context Context used to open the preferences. Type: Context
 */
class AccompanyPreferences(private val context: Context) {

    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    /** Whether chords are named Do, Re, Mi; as usual in the app's language until the player chooses. Type: Boolean */
    var usesLatinNames: Boolean
        get() = preferences.getBoolean(LATIN_KEY, context.resources.configuration.locales[0].language == LATIN_LANGUAGE)
        set(value) = preferences.edit { putBoolean(LATIN_KEY, value) }

    /** The chords last written. Type: String */
    var chordsText: String
        get() = preferences.getString(CHORDS_KEY, null).orEmpty()
        set(value) = preferences.edit { putString(CHORDS_KEY, value) }

    private companion object {
        const val PREFERENCES_NAME = "accompany"
        const val LATIN_KEY = "latin_names"
        const val CHORDS_KEY = "chords"
        const val LATIN_LANGUAGE = "es"
    }
}
