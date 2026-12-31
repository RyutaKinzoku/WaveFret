package com.example.wavefret.practice.hands

import android.content.Context
import androidx.core.content.edit

/**
 * Remembers which hand cards were shown.
 *
 * @param context Any context. Type: Context
 */
class HandCardStore(context: Context) {

    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    /** Cards already shown. Type: Set<HandCard> */
    var seen: Set<HandCard>
        get() = preferences.getStringSet(SEEN_KEY, emptySet()).orEmpty().let { names -> HandCard.entries.filter { it.name in names }.toSet() }
        set(value) = preferences.edit { putStringSet(SEEN_KEY, value.map { it.name }.toSet()) }

    private companion object {
        const val PREFERENCES_NAME = "hand_cards"
        const val SEEN_KEY = "seen"
    }
}
