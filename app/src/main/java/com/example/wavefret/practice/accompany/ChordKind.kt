package com.example.wavefret.practice.accompany

/**
 * Kinds of chord a guitarist plays, simplified to what the bass needs.
 *
 * @property suffix How it is written after the root. Type: String
 * @property semitones Its notes, counted from the root: the second is its third, the last its fifth or seventh. Type: List<Int>
 */
enum class ChordKind(val suffix: String, val semitones: List<Int>) {
    MAJOR("", listOf(0, 4, 7)),
    MINOR("m", listOf(0, 3, 7)),
    SEVENTH("7", listOf(0, 4, 7, 10)),
    MAJOR_SEVENTH("maj7", listOf(0, 4, 7, 11)),
    MINOR_SEVENTH("m7", listOf(0, 3, 7, 10)),
    DIMINISHED("dim", listOf(0, 3, 6)),
    AUGMENTED("aug", listOf(0, 4, 8)),
    SUSPENDED("sus4", listOf(0, 5, 7))
}
