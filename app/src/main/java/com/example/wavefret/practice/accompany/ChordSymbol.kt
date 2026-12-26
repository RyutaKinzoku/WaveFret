package com.example.wavefret.practice.accompany

/**
 * A chord as written over a song's words.
 *
 * @property rootPitchClass Its root, 0 being C. Type: Int
 * @property kind Kind of chord. Type: ChordKind
 * @property bassPitchClass Note the bass plays: the root, or the one after a slash. Type: Int
 */
data class ChordSymbol(val rootPitchClass: Int, val kind: ChordKind, val bassPitchClass: Int = rootPitchClass) {

    /**
     * @param latin True for Do, Re, Mi; false for C, D, E. Type: Boolean
     * @return Its usual name, such as "F♯m" or "Fa♯m". Type: String
     */
    fun name(latin: Boolean): String {
        val names = if (latin) LATIN_NAMES else ENGLISH_NAMES
        val chord = names[rootPitchClass] + kind.suffix
        return if (bassPitchClass == rootPitchClass) chord else "$chord/${names[bassPitchClass]}"
    }

    /**
     * @param semitones How far up a capo moves it. Type: Int
     * @return The chord that sounds. Type: ChordSymbol
     */
    fun raisedBy(semitones: Int): ChordSymbol =
        ChordSymbol((rootPitchClass + semitones).mod(PITCH_CLASSES), kind, (bassPitchClass + semitones).mod(PITCH_CLASSES))

    private companion object {
        const val PITCH_CLASSES = 12

        /** The sharps and flats guitarists write most. */
        val ENGLISH_NAMES = listOf("C", "C♯", "D", "E♭", "E", "F", "F♯", "G", "A♭", "A", "B♭", "B")
        val LATIN_NAMES = listOf("Do", "Do♯", "Re", "Mi♭", "Mi", "Fa", "Fa♯", "Sol", "La♭", "La", "Si♭", "Si")
    }
}
