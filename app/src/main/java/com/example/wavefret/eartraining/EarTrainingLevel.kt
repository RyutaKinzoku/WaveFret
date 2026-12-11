package com.example.wavefret.eartraining

/**
 * How hard the ear-training questions are: which notes can be asked, all
 * on the low E string from the open string up, and how many names to
 * choose from.
 *
 * @property lowestMidi Lowest note that can be asked, as a MIDI number. Type: Int
 * @property highestMidi Highest note that can be asked, as a MIDI number. Type: Int
 * @property choiceCount Note names offered for each question. Type: Int
 */
enum class EarTrainingLevel(val lowestMidi: Int, val highestMidi: Int, val choiceCount: Int) {
    NEAR_OPEN_E(28, 33, 3),
    WIDER_RANGE(28, 35, 5),
    ALL_TWELVE_NOTES(28, 39, 12);

    /** Notes that can be asked at this level, as MIDI numbers. Type: IntRange */
    val notes: IntRange get() = lowestMidi..highestMidi

    /** @return The next, harder level, or this one if it is the hardest. Type: EarTrainingLevel */
    fun next(): EarTrainingLevel = entries.getOrElse(ordinal + 1) { this }
}
