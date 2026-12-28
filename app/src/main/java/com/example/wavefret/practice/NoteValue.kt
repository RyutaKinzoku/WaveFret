package com.example.wavefret.practice

/**
 * The standard note and rest values of written music, as tab with rhythm
 * shows them, with their length in beats (a quarter note is one beat).
 *
 * @property beats Length in beats. Type: Double
 */
enum class NoteValue(val beats: Double) {
    WHOLE(4.0),
    HALF(2.0),
    QUARTER(1.0),
    EIGHTH(0.5),
    SIXTEENTH(0.25);

    companion object {
        private const val ROUNDING_BEATS = 1e-6

        /**
         * Writes a length with the fewest standard values, longest first, as
         * a rest of a beat and a half is written as a quarter and an eighth.
         *
         * @param beats Length to write, in beats. Type: Double
         * @return The values that add up to it; a sixteenth for anything shorter. Type: List<NoteValue>
         */
        fun spelling(beats: Double): List<NoteValue> {
            // A triplet looks like the value it is part of
            NoteSymbol.spelling(beats).singleOrNull { it.isTriplet }?.let { return listOf(it.value) }
            val values = mutableListOf<NoteValue>()
            var remainingBeats = beats
            for (value in entries) {
                while (remainingBeats >= value.beats - ROUNDING_BEATS) {
                    values += value
                    remainingBeats -= value.beats
                }
            }
            return values.ifEmpty { listOf(SIXTEENTH) }
        }
    }
}
