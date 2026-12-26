package com.example.wavefret.practice.accompany

/**
 * The step before following chords in time: each different bass note they
 * need is asked for once, and waits until it is played.
 *
 * @param allChords The chords to follow, repeats included. Type: List<ChordSymbol>
 */
class FindNotes(allChords: List<ChordSymbol>) {

    /** One chord for each bass note to find, in the order they first come. Type: List<ChordSymbol> */
    val chords: List<ChordSymbol> = allChords.distinctBy { it.bassPitchClass }

    /** How many have been found. Type: Int */
    var foundCount = 0
        private set

    /** The chord whose note is asked for now, or null once all are found. Type: ChordSymbol? */
    val current: ChordSymbol? get() = chords.getOrNull(foundCount)

    /**
     * @param midiNumber Note the player played. Type: Int
     * @return True if it is the one asked for, in any octave. Type: Boolean
     */
    fun onNote(midiNumber: Int): Boolean {
        if (current?.bassPitchClass != midiNumber.mod(PITCH_CLASSES)) return false
        foundCount++
        return true
    }

    private companion object {
        const val PITCH_CLASSES = 12
    }
}
