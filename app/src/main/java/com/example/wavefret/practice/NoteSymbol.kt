package com.example.wavefret.practice

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * One written note or rest length: a standard value, perhaps dotted (half as
 * long again) or in a triplet (three in the time of two).
 *
 * @property value Its standard value. Type: NoteValue
 * @property isDotted Whether a dot makes it half as long again. Type: Boolean
 * @property isTriplet Whether it is one of three in the time of two. Type: Boolean
 */
data class NoteSymbol(val value: NoteValue, val isDotted: Boolean = false, val isTriplet: Boolean = false) {

    /** Length in beats. Type: Double */
    val beats: Double get() = value.beats * (if (isDotted) DOTTED else 1.0) * (if (isTriplet) TRIPLET else 1.0)

    /** Whether three of it can take the time of two; longer ones are rare on a bass. Type: Boolean */
    val fitsInTriplet: Boolean get() = !isDotted && value.beats <= NoteValue.QUARTER.beats

    companion object {
        private const val DOTTED = 1.5
        private const val TRIPLET = 2.0 / 3
        private const val SIXTEENTHS_PER_BEAT = 4
        private const val ROUNDING_BEATS = 0.02
        private val LONGEST_FIRST = NoteValue.entries
            .flatMap { listOfNotNull(NoteSymbol(it, isDotted = true).takeUnless { _ -> it == NoteValue.SIXTEENTH }, NoteSymbol(it)) }
            .sortedByDescending { it.beats }

        /** Lengths a player can choose when writing, longest first. Type: List<NoteSymbol> */
        val choices: List<NoteSymbol> = LONGEST_FIRST.filter { it.beats <= NoteValue.WHOLE.beats }

        /**
         * Writes a length that starts between two beats up to the next one first,
         * as readers expect, unless one symbol is enough.
         *
         * @param beats Length to write, in beats. Type: Double
         * @param beatsToNextBeat Time from its start to the next beat; 0 on one. Type: Double
         * @return Symbols that, tied together, last that long; never empty. Type: List<NoteSymbol>
         */
        fun spelling(beats: Double, beatsToNextBeat: Double): List<NoteSymbol> {
            val longestFirst = spelling(beats)
            val fillsNoBeat = beatsToNextBeat < ROUNDING_BEATS || beatsToNextBeat > beats - ROUNDING_BEATS
            return if (longestFirst.size == 1 || fillsNoBeat) longestFirst else spelling(beatsToNextBeat) + spelling(beats - beatsToNextBeat)
        }

        /**
         * @param beats Length to write, in beats. Type: Double
         * @return The fewest symbols that, tied together, last that long; never empty. Type: List<NoteSymbol>
         */
        fun spelling(beats: Double): List<NoteSymbol> {
            val sixteenths = beats * SIXTEENTHS_PER_BEAT
            if (abs(sixteenths - sixteenths.roundToInt()) > ROUNDING_BEATS * SIXTEENTHS_PER_BEAT) {
                val wholeBeats = floor(beats)
                val inTriplet = LONGEST_FIRST.filterNot { it.isDotted }.map { it.copy(isTriplet = true) }
                    .minBy { abs(it.beats - (beats - wholeBeats)) }
                return if (wholeBeats > 0) spelling(wholeBeats) + inTriplet else listOf(inTriplet)
            }
            val symbols = mutableListOf<NoteSymbol>()
            var remaining = beats
            for (symbol in LONGEST_FIRST) while (remaining >= symbol.beats - ROUNDING_BEATS) {
                symbols += symbol
                remaining -= symbol.beats
            }
            return symbols.ifEmpty { listOf(NoteSymbol(NoteValue.SIXTEENTH)) }
        }
    }
}
