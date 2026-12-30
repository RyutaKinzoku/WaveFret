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
     * @param lesson Lesson being played. Type: Exercise
     * @param noteIndex Note to play now. Type: Int
     * @return Which strings to pluck, or what to do instead of plucking, and how the note is marked. Type: String
     */
    fun howToPlay(resources: Resources, lesson: Exercise, noteIndex: Int): String {
        val marks = lesson.notes[noteIndex].marks.sorted().map { "\n" + MarkTexts.meaningOf(resources, it) }
        return howToReach(resources, lesson, noteIndex) + marks.joinToString("")
    }

    /**
     * @param resources The app's resources. Type: Resources
     * @param lesson Lesson being played. Type: Exercise
     * @param noteIndex Note to play now. Type: Int
     * @return Which strings to pluck, or what to do instead of plucking. Type: String
     */
    private fun howToReach(resources: Resources, lesson: Exercise, noteIndex: Int): String {
        val note = lesson.notes[noteIndex]
        val arrival = lesson.arrivalAt(noteIndex) ?: return pluckedPlacesOf(resources, note, lesson.tuning)
        return when {
            arrival == Arrival.SLIDE && note.isChord -> resources.getString(R.string.play_slide_chord, shortNameOf(resources, note, lesson.tuning))
            arrival == Arrival.SLIDE -> resources.getString(R.string.play_slide, note.fret)
            note.fret > lesson.notes[noteIndex - 1].fret -> resources.getString(R.string.play_hammer, note.fret)
            note.fret == 0 -> resources.getString(R.string.play_pull_off_open)
            else -> resources.getString(R.string.play_pull_off, note.fret)
        }
    }

    /**
     * @param resources The app's resources. Type: Resources
     * @param note Note or chord. Type: TabNote
     * @param tuning Tuning it is played in. Type: BassTuning
     * @return Which strings to pluck and, for a chord, which to keep quiet. Type: String
     */
    fun pluckedStringsOf(resources: Resources, note: TabNote, tuning: BassTuning): String {
        if (!note.isChord) return resources.getString(R.string.pluck_one, note.stringName(tuning))
        val plucked = pluckedNamesOf(resources, note, tuning)
        val quiet = quietNamesOf(resources, note, tuning)
        return if (quiet.isEmpty()) resources.getString(R.string.pluck_all, plucked) else resources.getString(R.string.pluck_together, plucked, quiet)
    }

    /**
     * The same, saying the frets too.
     *
     * @param resources The app's resources. Type: Resources
     * @param note Note or chord. Type: TabNote
     * @param tuning Tuning it is played in. Type: BassTuning
     * @return Where to pluck, and which strings to keep quiet. Type: String
     */
    private fun pluckedPlacesOf(resources: Resources, note: TabNote, tuning: BassTuning): String {
        val stringName = note.stringName(tuning)
        if (!note.isChord) {
            return if (note.fret == 0) resources.getString(R.string.pluck_one_open, stringName)
            else resources.getString(R.string.pluck_one_fret, stringName, note.fret)
        }
        val places = listed(resources, note.allTones.map {
            if (it.fret == 0) resources.getString(R.string.place_open, it.stringName(tuning))
            else resources.getString(R.string.place_fret, it.stringName(tuning), it.fret)
        })
        val quiet = quietNamesOf(resources, note, tuning)
        return if (quiet.isEmpty()) resources.getString(R.string.pluck_all, places) else resources.getString(R.string.pluck_together, places, quiet)
    }

    /**
     * @param resources The app's resources. Type: Resources
     * @param note Note or chord. Type: TabNote
     * @param tuning Tuning it is played in. Type: BassTuning
     * @return Strings it uses, such as "E and A". Type: String
     */
    fun pluckedNamesOf(resources: Resources, note: TabNote, tuning: BassTuning): String = listed(resources, note.allTones.map { it.stringName(tuning) })

    /**
     * @param resources The app's resources. Type: Resources
     * @param note Note or chord. Type: TabNote
     * @param tuning Tuning it is played in. Type: BassTuning
     * @return Strings it leaves out, such as "D and G"; empty for none. Type: String
     */
    fun quietNamesOf(resources: Resources, note: TabNote, tuning: BassTuning): String {
        val used = note.allTones.map { it.stringIndex }
        return listed(resources, tuning.strings.filterIndexed { index, _ -> index !in used }.map { it.name })
    }

    /**
     * @param resources The app's resources. Type: Resources
     * @param names Names to put in one phrase. Type: List<String>
     * @return Them as "E", "E and A" or "E, A and D". Type: String
     */
    private fun listed(resources: Resources, names: List<String>): String =
        if (names.size < 2) names.joinToString() else resources.getString(R.string.list_and, names.dropLast(1).joinToString(), names.last())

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
