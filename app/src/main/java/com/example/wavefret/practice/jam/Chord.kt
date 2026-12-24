package com.example.wavefret.practice.jam

/**
 * The kinds of chord the band plays, as semitones above the root.
 *
 * @property semitones The chord's notes. Type: List<Int>
 */
enum class ChordQuality(val semitones: List<Int>) {
    MINOR_SEVENTH(listOf(0, 3, 7, 10)),
    DOMINANT_SEVENTH(listOf(0, 4, 7, 10))
}

/**
 * A chord the band plays behind half a riff.
 *
 * @property rootMidi Any octave of its root, as a MIDI note number. Type: Int
 * @property quality Kind of chord. Type: ChordQuality
 */
data class Chord(val rootMidi: Int, val quality: ChordQuality)
