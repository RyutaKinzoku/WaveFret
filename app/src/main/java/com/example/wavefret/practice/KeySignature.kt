package com.example.wavefret.practice

import com.example.wavefret.practice.StaffPitch.Accidental

/**
 * The sharps or flats written once beside the clef, that hold until a bar has others.
 *
 * @property fifths How many sharps, or how many flats when negative; 0 for none. Type: Int
 */
data class KeySignature(val fifths: Int) {

    init {
        require(fifths in RANGE) { "A key signature has at most ${RANGE.last} sharps or flats" }
    }

    /** The sign it repeats, or null when it has none. Type: Accidental? */
    val accidental: Accidental? = if (fifths > 0) Accidental.SHARP else if (fifths < 0) Accidental.FLAT else null

    /** Lines and spaces its signs are written on, in order. Type: List<Int> */
    val steps: List<Int> = if (fifths > 0) SHARP_STEPS.take(fifths) else FLAT_STEPS.take(-fifths)

    /** Its signs, each where it is written. Type: List<StaffPitch> */
    val signs: List<StaffPitch> get() = steps.map { StaffPitch(it, accidental) }

    /**
     * @param step A line or space of the staff. Type: Int
     * @return The sign a note there has without writing it, in any octave. Type: Accidental?
     */
    fun accidentalAt(step: Int): Accidental? = accidental?.takeIf { steps.any { (it - step).mod(STEPS_PER_OCTAVE) == 0 } }

    /**
     * @param midiNumber A pitch as it sounds. Type: Int
     * @return Where it is written if it belongs to the key, or null. Type: StaffPitch?
     */
    fun pitchOf(midiNumber: Int): StaffPitch? {
        val near = StaffPitch.of(midiNumber, prefersFlat = fifths < 0).step
        return (near - 1..near + 1).map { StaffPitch(it, accidentalAt(it)) }.find { StaffPitch.midiAt(it.step, it.accidental) == midiNumber }
    }

    companion object {
        /** Keys that exist, from seven flats to seven sharps. Type: IntRange */
        val RANGE = -7..7
        private const val STEPS_PER_OCTAVE = 7
        private val SHARP_STEPS = listOf(6, 3, 7, 4, 1, 5, 2)
        private val FLAT_STEPS = listOf(2, 5, 1, 4, 0, 3, -1)
    }
}
