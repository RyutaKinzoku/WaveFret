package com.example.wavefret.common.music

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Maps a frequency to its nearest note in 12-tone equal temperament,
 * referenced against A4 = 440 Hz, and reports how far off pitch it was.
 */
class NoteMapper {

    /**
     * @param frequencyHz Frequency to map, in Hz. Must be a positive, valid
     *   pitch — callers should only pass a frequency PitchDetector actually
     *   detected, never a null/no-pitch result. Type: Double
     * @return The nearest note and how many cents sharp or flat it was. Type: MappedNote
     */
    fun mapFrequencyToNote(frequencyHz: Double): MappedNote {
        val semitonesFromA4 = centsBetween(REFERENCE_FREQUENCY_HZ, frequencyHz) / 100.0
        val roundedSemitones = semitonesFromA4.roundToInt()
        val centsOffset = (semitonesFromA4 - roundedSemitones) * 100.0

        val midiNumber = REFERENCE_MIDI_NUMBER + roundedSemitones
        val noteIndex = Math.floorMod(midiNumber, NOTE_NAMES.size)
        val octave = Math.floorDiv(midiNumber, NOTE_NAMES.size) - 1

        return MappedNote(NOTE_NAMES[noteIndex], octave, centsOffset)
    }

    companion object {
        private const val REFERENCE_FREQUENCY_HZ = 440.0
        private const val REFERENCE_MIDI_NUMBER = 69
        private const val CENTS_PER_SEMITONE = 100.0
        private const val MAXIMUM_CENTS_FROM_NOTE = 40.0
        private val NOTE_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

        /**
         * @param midiNumber MIDI note number, 60 being middle C. Type: Int
         * @return The note's name without its octave, such as "F#". Type: String
         */
        fun nameOf(midiNumber: Int): String = NOTE_NAMES[Math.floorMod(midiNumber, NOTE_NAMES.size)]

        /**
         * @param midiNumber MIDI note number, 69 being A4. Type: Int
         * @return The note's frequency in equal temperament with A4 at 440 Hz. Type: Double
         */
        fun frequencyOf(midiNumber: Int): Double =
            REFERENCE_FREQUENCY_HZ * 2.0.pow((midiNumber - REFERENCE_MIDI_NUMBER) / NOTE_NAMES.size.toDouble())

        /**
         * @param frequencyHz A pitch, in Hz. Type: Double
         * @return The MIDI note it is, or null when it lies too far between two notes to tell. Type: Int?
         */
        fun midiNumberOf(frequencyHz: Double): Int? {
            if (frequencyHz <= 0.0) return null
            val semitones = REFERENCE_MIDI_NUMBER + NOTE_NAMES.size * ln(frequencyHz / REFERENCE_FREQUENCY_HZ) / ln(2.0)
            val nearestNote = semitones.roundToInt()
            return nearestNote.takeIf { abs(semitones - nearestNote) * CENTS_PER_SEMITONE <= MAXIMUM_CENTS_FROM_NOTE }
        }
    }
}