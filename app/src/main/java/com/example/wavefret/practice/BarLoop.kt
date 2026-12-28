package com.example.wavefret.practice

import kotlin.math.roundToLong

/**
 * A few bars of a song round and round, in time and at an exact tempo, for
 * working on one place. A song whose bars aren't known is cut by its notes.
 *
 * @property first First bar, or note, counted from 1. Type: Int
 * @property last Last one. Type: Int
 * @property countsBars Whether they are bars. Type: Boolean
 * @property lesson What is played: every round, with nothing between them. Type: Exercise
 */
class BarLoop private constructor(val first: Int, val last: Int, val countsBars: Boolean, val lesson: Exercise) {

    companion object {
        /** Rounds played before the count comes back. Type: Int */
        const val ROUNDS = 8

        /** Type: IntRange */
        val TEMPOS_BPM = 30..300

        /**
         * @param song Any lesson. Type: Exercise
         * @return How many bars it can be cut into, or notes when its bars aren't known. Type: Int
         */
        fun unitsIn(song: Exercise): Int {
            val lastBar = BarLines(song).barOf(song.notes.lastIndex) ?: return song.noteCount
            return maxOf(lastBar, 0) + 1
        }

        /**
         * @param song Any lesson. Type: Exercise
         * @param first First bar, or note, counted from 1; a pickup belongs to bar 1. Type: Int
         * @param last Last one. Type: Int
         * @param tempoBpm Tempo to play it at. Type: Int
         * @return The loop, or null if there is nothing to play there. Type: BarLoop?
         */
        fun of(song: Exercise, first: Int, last: Int, tempoBpm: Int): BarLoop? {
            if (first < 1 || last !in first..unitsIn(song) || tempoBpm !in TEMPOS_BPM) return null
            val bars = BarLines(song)
            val lesson = if (bars.areKnown) roundsOf(song, bars.startOf(first - 1), bars.startOf(last)) else notesOf(song, first - 1..<last, tempoBpm)
            return lesson?.takeUnless { cut -> cut.notes.all { it.isDead } }?.let { BarLoop(first, last, bars.areKnown, it.copy(tempoBpm = tempoBpm)) }
        }

        /**
         * @param song Song with written bars. Type: Exercise
         * @param start Where the first bar begins, in beats. Type: Double
         * @param end Where the last one ends. Type: Double
         * @return The bars [ROUNDS] times over, without signs that would change that, or null if no note starts in them. Type: Exercise?
         */
        private fun roundsOf(song: Exercise, start: Double, end: Double): Exercise? {
            val copier = BarCopier(BarCopier.filledToTheBarLine(song), keepsSource = false)
            repeat(ROUNDS) {
                copier.copy(start, end) { notation, _ -> notation.copy(startsRepeat = false, repeatTimes = null, tempoBpm = null) }
            }
            if (copier.noteCount == 0) return null
            return copier.song().let { it.copy(rhythm = it.rhythm?.copy(pickupBeats = 0.0)) }
        }

        /**
         * @param song Song that keeps the time of a recording, or none. Type: Exercise
         * @param notes Which notes. Type: IntRange
         * @param tempoBpm Tempo to play them at. Type: Int
         * @return Those notes, once, with a recording's times as much faster or slower. Type: Exercise
         */
        private fun notesOf(song: Exercise, notes: IntRange, tempoBpm: Int): Exercise = song.excerpt(notes).let { cut ->
            cut.copy(noteOnsetsMillis = cut.noteOnsetsMillis?.map { (it.toDouble() * cut.tempoBpm / tempoBpm).roundToLong() })
        }
    }
}
