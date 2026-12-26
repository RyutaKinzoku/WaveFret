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
