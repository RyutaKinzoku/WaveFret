package com.example.wavefret.practice.chords

import com.example.wavefret.practice.TabNote

/**
 * Chords a four-string bass can play cleanly. Notes close together sound
 * muddy that low, so all but the first two spread over an octave or more.
 *
 * @property semitones Distance of each note from the root, lowest first. Type: List<Int>
 * @param strings How many strings above the root's each note is. Type: List<Int>
 * @param fretsFromRoot Fret of each note, counted from the root's. Type: List<Int>
 */
enum class ChordShape(val semitones: List<Int>, private val strings: List<Int>, private val fretsFromRoot: List<Int>) {
    FIFTH(listOf(0, 7), listOf(0, 1), listOf(0, 2)),
    OCTAVE(listOf(0, 12), listOf(0, 2), listOf(0, 2)),
    MAJOR_TENTH(listOf(0, 16), listOf(0, 3), listOf(0, 1)),
    MINOR_TENTH(listOf(0, 15), listOf(0, 3), listOf(0, 0)),
    MAJOR(listOf(0, 7, 16), listOf(0, 1, 3), listOf(0, 2, 1)),
    MINOR(listOf(0, 7, 15), listOf(0, 1, 3), listOf(0, 2, 0)),
    DOMINANT_SEVENTH(listOf(0, 10, 16), listOf(0, 2, 3), listOf(0, 0, 1)),
    MINOR_SEVENTH(listOf(0, 10, 15), listOf(0, 2, 3), listOf(0, 0, 0));

    /**
     * @param rootPitchClass Root of the chord, 0 being C. Type: Int
     * @return Where to play it, as near the open strings as its shape allows. Type: TabNote
     */
    fun on(rootPitchClass: Int): TabNote {
        val rootFret = (rootPitchClass - LOWEST_STRING_PITCH_CLASS).mod(SEMITONES_PER_OCTAVE)
        // Each string up, the same pitch is five frets lower
        val stringsUp = minOf(rootFret / FRETS_BETWEEN_STRINGS, HIGHEST_STRING - strings.last())
        val tones = strings.zip(fretsFromRoot) { string, fret -> TabNote(string + stringsUp, rootFret - stringsUp * FRETS_BETWEEN_STRINGS + fret) }
        return tones.first().copy(chordTones = tones.drop(1))
    }

    private companion object {
        const val LOWEST_STRING_PITCH_CLASS = 4
        const val SEMITONES_PER_OCTAVE = 12
        const val FRETS_BETWEEN_STRINGS = 5
        const val HIGHEST_STRING = 3
    }
}
