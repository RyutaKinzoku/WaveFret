package com.example.wavefret.practice

import android.content.Context
import androidx.core.app.LocaleManagerCompat

/** Do, Re, Mi for players who grew up with them and are learning the English letters. */
object LatinNoteNames {

    private val NAMES = mapOf('C' to "Do", 'D' to "Re", 'E' to "Mi", 'F' to "Fa", 'G' to "Sol", 'A' to "La", 'B' to "Si")

    /** Languages of the countries that say Do, Re, Mi. */
    private val LANGUAGES = setOf("es", "pt", "it", "fr", "ca", "ro")

    /**
     * @param englishName A note's letter and sign, such as "B♭". Type: String
     * @return The same note as "Si♭". Type: String
     */
    fun of(englishName: String): String = NAMES.getValue(englishName.first()) + englishName.drop(1)

    /**
     * @param languages Language codes the player reads. Type: List<String>
     * @return Whether one of them names notes this way. Type: Boolean
     */
    fun helpIn(languages: List<String>): Boolean = languages.any(LANGUAGES::contains)

    /**
     * @param context A screen. Type: Context
     * @return Whether to show the names: any of the phone's languages counts, as the app itself may be in English. Type: Boolean
     */
    fun helpOn(context: Context): Boolean {
        val phone = LocaleManagerCompat.getSystemLocales(context)
        val app = context.resources.configuration.locales
        return helpIn(List(phone.size()) { phone[it]?.language.orEmpty() } + List(app.size()) { app[it].language })
    }
}
