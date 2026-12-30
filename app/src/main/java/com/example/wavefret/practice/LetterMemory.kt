package com.example.wavefret.practice

import android.content.Context
import androidx.core.content.edit

/**
 * Remembers which English note names the player finds on the bass by the
 * letter alone; those need no Do-Re-Mi beside them any more.
 *
 * @param context Context used to open the preferences. Type: Context
 */
class LetterMemory(context: Context) {

    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    /**
     * @param name A note's letter and sign, such as "F♯". Type: String
     * @return Whether it was played on enough different days. Type: Boolean
     */
    fun isKnown(name: String): Boolean = daysOf(name) >= DAYS_TO_KNOW

    /**
     * @param name The letter that was asked and played. Type: String
     * @param today Local day number. Type: Long
     * @return Unit
     */
    fun onRight(name: String, today: Long) {
        if (lastDayOf(name) == today) return
        preferences.edit { putString(name, "${daysOf(name) + 1}$SEPARATOR$today") }
    }

    /**
     * @param name A letter whose note had to be shown. Type: String
     * @return Unit
     */
    fun onHelped(name: String) = preferences.edit { remove(name) }

    /**
     * @param names Letters a song uses, in its order. Type: List<String>
     * @param today Local day number. Type: Long
     * @return The few to ask today, the closest to known first. Type: List<String>
     */
    fun toAsk(names: List<String>, today: Long): List<String> =
        names.distinct().filter { !isKnown(it) && lastDayOf(it) != today }.sortedByDescending(::daysOf).take(ASKED_AT_ONCE)

    /**
     * @param name A letter. Type: String
     * @return Different days on which it was played. Type: Int
     */
    private fun daysOf(name: String): Int = preferences.getString(name, null)?.substringBefore(SEPARATOR)?.toIntOrNull() ?: 0

    /**
     * @param name A letter. Type: String
     * @return The latest of them, or null before any. Type: Long?
     */
    private fun lastDayOf(name: String): Long? = preferences.getString(name, null)?.substringAfter(SEPARATOR)?.toLongOrNull()

    private companion object {
        const val PREFERENCES_NAME = "note_letters"
        const val SEPARATOR = ":"
        const val DAYS_TO_KNOW = 2
        const val ASKED_AT_ONCE = 2
    }
}
