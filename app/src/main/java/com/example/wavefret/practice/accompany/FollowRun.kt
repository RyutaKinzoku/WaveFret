package com.example.wavefret.practice.accompany

/**
 * One time through a list of chords the player follows by ear and eye.
 * What counts is landing on each change: the note under the new chord, in
 * any octave, from just before its bar to a beat and a half into it. What
 * is played in between is up to the player.
 *
 * @property chords The chords, one per bar. Type: List<ChordSymbol>
 * @property beatsPerBar Beats in a bar. Type: Int
 * @property tempoBpm Speed. Type: Int
 */
class FollowRun(val chords: List<ChordSymbol>, val beatsPerBar: Int, val tempoBpm: Int) {

    private val beatSeconds = 60.0 / tempoBpm
    private val barSeconds = beatsPerBar * beatSeconds
    private val caught = mutableSetOf<Int>()

    /** Bars where the bass note changes, the first included. */
    private val changes = chords.indices.filter { it == 0 || chords[it].bassPitchClass != chords[it - 1].bassPitchClass }

    /** Changes to catch. Type: Int */
    val changeCount: Int get() = changes.size

    /** Changes caught so far. Type: Int */
    val caughtCount: Int get() = caught.size

    /** Length with the count-in, in seconds. Type: Double */
    val totalSeconds: Double get() = (chords.size + 1) * barSeconds

    /**
     * @param seconds Time since the count-in began. Type: Double
     * @return The bar being played, or null during the count-in. Type: Int?
     */
    fun barAt(seconds: Double): Int? = ((seconds / barSeconds + ROUNDING).toInt() - 1).takeIf { it >= 0 }?.coerceAtMost(chords.lastIndex)

    /**
     * @param seconds Time since the count-in began. Type: Double
     * @return The beat of the bar, from 1. Type: Int
     */
    fun countAt(seconds: Double): Int = (seconds / beatSeconds + ROUNDING).toInt() % beatsPerBar + 1

    /**
     * @param seconds Time since the count-in began. Type: Double
     * @return True once the last bar has ended. Type: Boolean
     */
    fun isOver(seconds: Double): Boolean = seconds >= totalSeconds

    /**
     * @param midiNumber Note the player played. Type: Int
     * @param seconds When, since the count-in began. Type: Double
     * @return True if it caught a change. Type: Boolean
     */
    fun onNote(midiNumber: Int, seconds: Double): Boolean {
        val bar = changes.firstOrNull { bar ->
            val beatsAfter = (seconds - (bar + 1) * barSeconds) / beatSeconds
            beatsAfter >= -EARLIEST_BEATS && beatsAfter <= LATEST_BEATS && chords[bar].bassPitchClass == midiNumber.mod(PITCH_CLASSES)
        } ?: return false
        return caught.add(bar)
    }

    /**
     * @param bar A bar. Type: Int
     * @return True if its change was caught, or null if not, or if nothing changed there. Type: Boolean?
     */
    fun wasCaught(bar: Int): Boolean? = if (bar in caught) true else null

    /**
     * @param bar A bar. Type: Int
     * @return Bars before it whose change was not caught. Type: Set<Int>
     */
    fun missedBefore(bar: Int): Set<Int> = changes.filter { it < bar && it !in caught }.toSet()

    companion object {
        private const val EARLIEST_BEATS = 0.35
        private const val LATEST_BEATS = 1.5
        private const val ROUNDING = 1e-9
        private const val PITCH_CLASSES = 12
        private const val SHORTEST_BARS = 16

        /**
         * @param chords The chords as written. Type: List<ChordSymbol>
         * @return Them repeated until there is enough to get used to; a whole song stays as it is. Type: List<ChordSymbol>
         */
        fun longEnough(chords: List<ChordSymbol>): List<ChordSymbol> =
            List((SHORTEST_BARS + chords.size - 1) / chords.size) { chords }.flatten()
    }
}
