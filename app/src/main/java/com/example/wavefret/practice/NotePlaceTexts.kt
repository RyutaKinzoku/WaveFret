package com.example.wavefret.practice

import android.content.res.Resources
import com.example.wavefret.R
import com.example.wavefret.common.music.BassTuning

/** Says where on the neck a note is played. */
object NotePlaceTexts {

    private const val CHORD_SEPARATOR = " + "

    /**
     * @param resources The app's resources. Type: Resources
     * @param note Note or chord. Type: TabNote
     * @param tuning Tuning it is played in. Type: BassTuning
     * @return It in a few letters, such as "A · fret 5", or "E3 + G4" for a chord. Type: String
     */
    fun shortNameOf(resources: Resources, note: TabNote, tuning: BassTuning): String {
        val stringName = note.stringName(tuning)
        return when {
            note.isChord -> note.allTones.joinToString(CHORD_SEPARATOR) { it.stringName(tuning) + it.fret }
            note.fret == 0 -> resources.getString(R.string.practice_current_note_open, stringName)
            else -> resources.getString(R.string.practice_current_note, stringName, note.fret)
        }
    }

    /**
     * @param resources The app's resources. Type: Resources
     * @param note Note or chord. Type: TabNote
     * @param tuning Tuning it is played in. Type: BassTuning
     * @return It in words, for a screen reader. Type: String
     */
    fun descriptionOf(resources: Resources, note: TabNote, tuning: BassTuning): String = note.allTones.joinToString {
        if (it.fret == 0) resources.getString(R.string.practice_current_note_open_description, it.stringName(tuning))
        else resources.getString(R.string.practice_current_note_description, it.stringName(tuning), it.fret)
    }
}
