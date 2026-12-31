package com.example.wavefret.common.music

import android.content.Context
import android.widget.TextView
import androidx.core.app.LocaleManagerCompat

/** Do, Re, Mi for players who grew up with them and are learning the English letters. */
object LatinNoteNames {

    private val NAMES = mapOf('C' to "Do", 'D' to "Re", 'E' to "Mi", 'F' to "Fa", 'G' to "Sol", 'A' to "La", 'B' to "Si")

    private val LONE_NOTE = Regex("(?<![\\p{L}\\p{N}/♯♭])[A-G][♯♭#]?(?![\\p{L}/♯♭#'’])")

    /** A chord in Do, Re, Mi; "Fadd9" and "Faug" are F. */
    private val LATIN_CHORD = Regex("^(Do|Re|Mi|Fa(?!dd|ug)|Sol|La|Si)")
    private val CHORD_NOTE = Regex("(?<![\\p{L}\\p{N}])[A-G]")

    /** Languages of the countries that say Do, Re, Mi. */
    private val LANGUAGES = setOf("es", "pt", "it", "fr", "ca", "ro")

    /**
     * @param englishName A note's letter and sign, such as "B♭". Type: String
     * @return The same note as "Si♭". Type: String
     */
    fun of(englishName: String): String = NAMES.getValue(englishName.first()) + englishName.drop(1)

    /**
     * @param chord A chord's name, or notes joined by "+". Type: String
     * @return The same with its notes as Do, Re, Mi, such as "Lam7" for "Am7"; as it was if it is written so already. Type: String
     */
    fun ofChord(chord: String): String =
        if (LATIN_CHORD.containsMatchIn(chord)) chord else CHORD_NOTE.replace(chord) { NAMES.getValue(it.value.first()) }

    /**
     * @param text A text whose lone capitals A to G are all notes or strings. Type: String
     * @return It with both names, such as "the E/Mi string". Type: String
     */
    fun inText(text: String): String = LONE_NOTE.replace(text) { note ->
        // "E3" is fret 3 of the E string
        val space = if (text.getOrNull(note.range.last + 1)?.isDigit() == true) " " else ""
        "${note.value}/${of(note.value)}$space"
    }

    /**
     * @param context A screen. Type: Context
     * @param text As in [inText]. Type: String
     * @return It with both names if they help this player, or as it was. Type: String
     */
    fun inText(context: Context, text: String): String = if (helpOn(context)) inText(text) else text

    /**
     * @param view Shows a text as in [inText], which gets both names if they help. Type: TextView
     * @return Unit
     */
    fun showIn(view: TextView) {
        view.text = inText(view.context, view.text.toString())
    }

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
