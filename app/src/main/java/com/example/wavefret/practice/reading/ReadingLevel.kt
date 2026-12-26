package com.example.wavefret.practice.reading

/**
 * Steps of learning to read the bass clef, each with the notes it asks for.
 *
 * @property notes Pitches as they sound, as MIDI note numbers. Type: List<Int>
 */
enum class ReadingLevel(val notes: List<Int>) {
    OPEN_STRINGS(listOf(28, 33, 38, 43)),
    LOW_NATURALS(listOf(28, 29, 31, 33, 35, 36)),
    FIRST_POSITION(listOf(28, 29, 31, 33, 35, 36, 38, 40, 41, 43, 45, 47)),
    SHARPS_AND_FLATS((28..47).toList()),
    ABOVE_THE_STAFF(listOf(43, 45, 47, 48, 50, 52, 53, 55))
}
