package com.example.wavefret.practice.neck

import com.example.wavefret.common.music.LatinNoteNames
import com.example.wavefret.common.music.NoteMapper
import com.example.wavefret.practice.TabNote

/** Which note is at each fret of a bass in standard tuning. */
object NeckPlaces {

    private const val LOW_E_MIDI = 28
    private const val FRETS_BETWEEN_STRINGS = 5
    private const val SHARP = '#'
    private const val LETTERS = "ABCDEFG"

    /**
     * @param place A string and fret. Type: TabNote
     * @return The note there, as a MIDI note number. Type: Int
     */
    fun midiOf(place: TabNote): Int = LOW_E_MIDI + FRETS_BETWEEN_STRINGS * place.stringIndex + place.fret

    /**
     * @param place A string and fret. Type: TabNote
     * @return The note's name; both of them, as in "C♯/D♭", if it has no letter of its own. Type: String
     */
    fun nameOf(place: TabNote): String = nameOf(midiOf(place))

    /**
     * @param midiNumber A MIDI note number. Type: Int
     * @return The note's name, as for a place. Type: String
     */
    fun nameOf(midiNumber: Int): String {
        val name = NoteMapper.nameOf(midiNumber)
        if (!name.endsWith(SHARP)) return name
        val nextLetter = LETTERS[(LETTERS.indexOf(name.first()) + 1) % LETTERS.length]
        return "${name.first()}♯/$nextLetter♭"
    }

    /**
     * @param name A name from [nameOf]. Type: String
     * @return It in Do, Re, Mi. Type: String
     */
    fun latinOf(name: String): String = name.split('/').joinToString("/", transform = LatinNoteNames::of)
}
