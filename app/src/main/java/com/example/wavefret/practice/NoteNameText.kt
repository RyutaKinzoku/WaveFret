package com.example.wavefret.practice

import android.content.Context
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.RelativeSizeSpan

/**
 * A note's name in big letters: the English one, and Do-Re-Mi small beside
 * it for those it helps, until they know the letter. The letter always means the note, never a string.
 *
 * @param context The screen. Type: Context
 */
class NoteNameText(context: Context) {

    private val letterMemory = LetterMemory(context)

    private val showsLatin = LatinNoteNames.helpOn(context)

    /**
     * @param names English names of the note, or of a chord's notes from the lowest. Type: List<String>
     * @param alwaysLatin Whether the player asked for the names they already know too. Type: Boolean
     * @return The text to show. Type: CharSequence
     */
    fun of(names: List<String>, alwaysLatin: Boolean = false): CharSequence {
        val english = names.joinToString(CHORD_SEPARATOR)
        if (!showsLatin || (!alwaysLatin && leavesLatinOut(names))) return english
        return SpannableStringBuilder(english).append(GAP)
            .append(latinOf(names), RelativeSizeSpan(LATIN_SIZE), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    /**
     * @param names English names, as in [of]. Type: List<String>
     * @return Whether Do-Re-Mi is left out because the player knows the letters, and can be asked for. Type: Boolean
     */
    fun leavesLatinOut(names: List<String>): Boolean = showsLatin && names.all(letterMemory::isKnown)

    /**
     * @param names English names, as in [of]. Type: List<String>
     * @return The same for a screen reader. Type: String
     */
    fun inWords(names: List<String>): String =
        listOfNotNull(names.joinToString(CHORD_SEPARATOR), latinOf(names).takeIf { showsLatin }).joinToString()

    /**
     * @param names English names. Type: List<String>
     * @return Their Do-Re-Mi names. Type: String
     */
    private fun latinOf(names: List<String>): String = names.joinToString(CHORD_SEPARATOR, transform = LatinNoteNames::of)

    private companion object {
        const val CHORD_SEPARATOR = " + "
        const val GAP = "  "
        const val LATIN_SIZE = 0.6f
    }
}
