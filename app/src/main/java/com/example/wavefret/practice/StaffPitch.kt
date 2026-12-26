package com.example.wavefret.practice

/**
 * A note's place on the bass-clef staff. Bass is written an octave above
 * where it sounds, so that most of it fits on the five lines.
 *
 * @property step Lines and spaces above the bottom line, which is 0; negative below it. Type: Int
 * @property accidental Sign that raises or lowers it, or null for a plain note. Type: Accidental?
 */
data class StaffPitch(val step: Int, val accidental: Accidental? = null) {

    /**
     * @property symbol How it is written. Type: String
     * @property semitones What it adds to the plain note. Type: Int
     */
    enum class Accidental(val symbol: String, val semitones: Int) {
        SHARP("♯", 1),
        FLAT("♭", -1),
        NATURAL("♮", 0)
    }

    /** Its letter and sign, such as "B♭". Type: String */
    val name: String
        get() = LETTERS[(step + BOTTOM_LINE_STEPS).mod(STEPS_PER_OCTAVE)] + accidental?.takeIf { it != Accidental.NATURAL }?.symbol.orEmpty()

    companion object {
        private val LETTERS = listOf("C", "D", "E", "F", "G", "A", "B")
        private const val SEMITONES_PER_OCTAVE = 12
        private const val STEPS_PER_OCTAVE = 7

        /** The G on the bottom line, counted in steps from the lowest C of MIDI. */
        private const val BOTTOM_LINE_STEPS = 25
        private val SEMITONES_OF_LETTERS = listOf(0, 2, 4, 5, 7, 9, 11)

        /**
         * @param midiNumber Pitch as it sounds, as a MIDI note number. Type: Int
         * @param prefersFlat Whether a black key is written as a flat. Type: Boolean
         * @return Where it is written. Type: StaffPitch
         */
        fun of(midiNumber: Int, prefersFlat: Boolean): StaffPitch {
            val written = midiNumber + SEMITONES_PER_OCTAVE
            val pitchClass = written.mod(SEMITONES_PER_OCTAVE)
            val accidental = when {
                pitchClass in SEMITONES_OF_LETTERS -> null
                prefersFlat -> Accidental.FLAT
                else -> Accidental.SHARP
            }
            val plain = written - (accidental?.semitones ?: 0)
            val letter = SEMITONES_OF_LETTERS.indexOf(plain.mod(SEMITONES_PER_OCTAVE))
            return StaffPitch(plain.floorDiv(SEMITONES_PER_OCTAVE) * STEPS_PER_OCTAVE + letter - BOTTOM_LINE_STEPS, accidental)
        }

        /**
         * @param step Lines and spaces above the bottom line. Type: Int
         * @param accidental Sign before the note, or null. Type: Accidental?
         * @return The pitch written there as it sounds, as a MIDI note number. Type: Int
         */
        fun midiAt(step: Int, accidental: Accidental? = null): Int {
            val steps = step + BOTTOM_LINE_STEPS
            return steps.floorDiv(STEPS_PER_OCTAVE) * SEMITONES_PER_OCTAVE + SEMITONES_OF_LETTERS[steps.mod(STEPS_PER_OCTAVE)] +
                (accidental?.semitones ?: 0) - SEMITONES_PER_OCTAVE
        }
    }
}
