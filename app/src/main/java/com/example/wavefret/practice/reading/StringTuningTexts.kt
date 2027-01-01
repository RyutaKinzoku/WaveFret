package com.example.wavefret.practice.reading

import android.content.Context
import com.example.wavefret.R
import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.common.music.LatinNoteNames

/** Says what is wrong with a string, instead of calling the note wrong. */
object StringTuningTexts {

    /**
     * @param context The screen. Type: Context
     * @param stringTuning What was heard. Type: StringTuning
     * @param stringIndex The string, 0 being the lowest. Type: Int
     * @return What to say, or null for nothing yet. Type: String?
     */
    fun textOf(context: Context, stringTuning: StringTuning, stringIndex: Int): String? {
        val textId = when (stringTuning) {
            StringTuning.TOO_LOW -> R.string.reading_string_low
            StringTuning.TOO_HIGH -> R.string.reading_string_high
            StringTuning.CHECK_OPEN_STRING -> R.string.reading_check_open_string
            StringTuning.OPEN_STRING_IS_FINE -> R.string.reading_open_string_fine
            StringTuning.FINE, StringTuning.WAIT -> return null
        }
        return context.getString(textId, LatinNoteNames.inText(context, BassTunings.STANDARD.strings[stringIndex].name))
    }

    /**
     * @param stringTuning What was heard. Type: StringTuning
     * @return Whether only tuning the string helps. Type: Boolean
     */
    fun needsTuner(stringTuning: StringTuning): Boolean = stringTuning == StringTuning.TOO_LOW || stringTuning == StringTuning.TOO_HIGH
}
