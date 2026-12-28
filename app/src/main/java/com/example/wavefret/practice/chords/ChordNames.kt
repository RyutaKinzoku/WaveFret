package com.example.wavefret.practice.chords

import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.StaffScore

/**
 * Names the chords of a lesson from the notes written in it, such as "G/D"
 * for a G chord with a D in the bass. Notes are spelled as on the staff.
 *
 * @property lesson Lesson with the chords. Type: Exercise
 */
class ChordNames(private val lesson: Exercise) {

    private val heads by lazy { StaffScore(lesson).heads }

    /**
     * @param noteIndex A note or chord. Type: Int
     * @return The name the player wrote or else the one its notes make, or null for a single note. Type: String?
     */
    fun of(noteIndex: Int): String? = fromNotes(noteIndex)?.let { lesson.notes[noteIndex].notation.chordName ?: it }

    /**
     * @param noteIndex A note or chord. Type: Int
     * @return The chord its notes make, or its notes if they make none; null for a single note. Type: String?
     */
    fun fromNotes(noteIndex: Int): String? {
        if (!lesson.notes[noteIndex].isChord) return null
        val pitches = heads[noteIndex].map { SEMITONES.getValue(it.name) to it.name }
        val bass = pitches.first()
        // The lowest note is the root more often than not, so C E G A is a C6 and A C E G an Am7
        return pitches.distinct().firstNotNullOfOrNull { root ->
            SUFFIXES[pitches.map { (it.first - root.first).mod(SEMITONES_PER_OCTAVE) }.toSet() - 0]
                ?.takeIf { root == bass || it !in ONLY_ON_ITS_ROOT }
                ?.let { suffix -> root.second + suffix + if (root == bass) "" else "/${bass.second}" }
        } ?: pitches.joinToString(NOTE_SEPARATOR) { it.second }
    }

    private companion object {
        const val SEMITONES_PER_OCTAVE = 12
        const val NOTE_SEPARATOR = " + "

        /** Every way a head can be spelled, from C. */
        val SEMITONES = listOf("C" to 0, "D" to 2, "E" to 4, "F" to 5, "G" to 7, "A" to 9, "B" to 11).flatMap { (letter, semitones) ->
            listOf(letter to semitones, "$letter♯" to (semitones + 1).mod(SEMITONES_PER_OCTAVE), "$letter♭" to (semitones - 1).mod(SEMITONES_PER_OCTAVE))
        }.toMap()

        /** How a chord is written after its root, by its other notes. Sevenths may leave out the fifth, as a bass usually does. */
        val SUFFIXES = mapOf(
            setOf(7) to "5", setOf(4) to "", setOf(3) to "m",
            setOf(4, 7) to "", setOf(3, 7) to "m", setOf(3, 6) to "dim", setOf(4, 8) to "aug",
            setOf(5, 7) to "sus4", setOf(2, 7) to "sus2",
            setOf(4, 7, 10) to "7", setOf(4, 10) to "7", setOf(5, 7, 10) to "7sus4",
            setOf(4, 7, 11) to "maj7", setOf(4, 11) to "maj7",
            setOf(3, 7, 10) to "m7", setOf(3, 10) to "m7", setOf(3, 6, 10) to "m7♭5", setOf(3, 7, 11) to "m(maj7)",
            setOf(3, 6, 9) to "dim7", setOf(4, 7, 9) to "6", setOf(3, 7, 9) to "m6",
            setOf(2, 4, 7) to "add9", setOf(2, 3, 7) to "m(add9)"
        )

        /** Turned around, these are the plain name of another chord. */
        val ONLY_ON_ITS_ROOT = setOf("6", "m6", "sus2", "aug", "dim7")
    }
}
