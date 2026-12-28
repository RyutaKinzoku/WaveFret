package com.example.wavefret.common.audio

import com.example.wavefret.common.music.NoteMapper
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow

/**
 * Finds out which notes of a bass sound together, without being told what to
 * expect. Every tone of the sound must belong to one of the notes, and every
 * note must show its own first overtones: the fewest notes that explain the
 * sound win.
 *
 * A note one or two octaves above another, or an octave and a fifth, only
 * repeats what the lower string already sounds, so it is not found.
 */
class ChordEar {

    /**
     * @param samples Sound of the ringing strings, [LISTENING_SECONDS] or more. Type: FloatArray
     * @param sampleRate Samples per second. Type: Int
     * @return Its notes as MIDI numbers, lowest first; none if they can't be told. Type: List<Int>
     */
    fun notesIn(samples: FloatArray, sampleRate: Int): List<Int> {
        val tones = SoundSpectrum.tonesOf(samples, sampleRate, WEAKEST_TONE)
        if (tones.isEmpty()) return emptyList()
        val weights = tones.map { it.level.pow(LOUDNESS_POWER) }
        val total = weights.sum()
        val notes = (LOWEST_MIDI..HIGHEST_MIDI).map { Note(it, tones) }.filter { it.missing <= MOST_MISSING }
        var best: List<Note> = emptyList()
        var bestCost = LEAST_CLEAR

        fun search(chosen: List<Note>, from: Int, cost: Double) {
            if (chosen.isNotEmpty()) {
                val unexplained = tones.indices.sumOf { tone -> if (chosen.any { tone in it.tones }) 0.0 else weights[tone] } / total
                if (cost + unexplained < bestCost) {
                    bestCost = cost + unexplained
                    best = chosen
                }
            }
            if (chosen.size == MOST_NOTES) return
            for (index in from until notes.size) {
                val withThis = cost + COST_OF_NOTE + notes[index].missing * COST_OF_MISSING
                if (withThis < bestCost) search(chosen + notes[index], index + 1, withThis)
            }
        }
        search(emptyList(), 0, 0.0)
        return best.map { it.midi }
    }

    /**
     * A note that may be there.
     *
     * @property midi Its number. Type: Int
     * @param all Tones of the sound. Type: List<SoundSpectrum.Tone>
     */
    private class Note(val midi: Int, all: List<SoundSpectrum.Tone>) {

        /** Which of the tones can be its own. Type: Set<Int> */
        val tones: Set<Int>

        /** How many of its first overtones are not there. Type: Double */
        val missing: Double

        init {
            val hz = NoteMapper.frequencyOf(midi)
            val overtones = all.map { tone -> overtoneAt(tone.hz, hz) }
            tones = overtones.indices.filterTo(mutableSetOf()) { overtones[it] > 0 }
            missing = (1..FIRST_OVERTONES).sumOf { if (it in overtones) 0.0 else if (it == 1 && hz < WEAK_BELOW_HZ) HARDLY_HEARD else 1.0 }
        }

        /**
         * @param toneHz Frequency of a tone. Type: Double
         * @param noteHz Frequency of the note. Type: Double
         * @return Which overtone of the note it is, 1 being the note itself, or 0 for none. Type: Int
         */
        private fun overtoneAt(toneHz: Double, noteHz: Double): Int {
            // A stiff string stretches its overtones a little
            val overtone = (toneHz / noteHz + 0.5).toInt()
            if (overtone == 0 || overtone > HIGHEST_OVERTONE) return 0
            val cents = CENTS_PER_OCTAVE * log2(toneHz / noteHz / overtone)
            val isNear = cents in -FARTHEST_CENTS..FARTHEST_CENTS + STRETCH_CENTS * overtone || abs(toneHz - noteHz * overtone) < NEAR_HZ
            return if (isNear) overtone else 0
        }
    }

    companion object {
        /** Sound needed to tell the lowest notes apart. Type: Double */
        const val LISTENING_SECONDS = 0.75

        private const val LOWEST_MIDI = 28
        private const val HIGHEST_MIDI = 67
        private const val MOST_NOTES = 4
        private const val WEAKEST_TONE = 0.02
        private const val COST_OF_NOTE = 0.03
        private const val COST_OF_MISSING = 0.03
        private const val MOST_MISSING = 3.0
        private const val FIRST_OVERTONES = 6
        private const val HIGHEST_OVERTONE = 16
        private const val LEAST_CLEAR = 0.6

        /** Phones hardly hear the lowest notes themselves, only their overtones. */
        private const val WEAK_BELOW_HZ = 90.0
        private const val HARDLY_HEARD = 0.5

        /** Ears notice a tone ten times weaker as only a few times softer. */
        private const val LOUDNESS_POWER = 0.5
        private const val FARTHEST_CENTS = 32.0
        private const val STRETCH_CENTS = 1.0
        private const val NEAR_HZ = 1.0
        private const val CENTS_PER_OCTAVE = 1200.0
    }
}
