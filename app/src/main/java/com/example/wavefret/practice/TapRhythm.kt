package com.example.wavefret.practice

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.roundToInt

/**
 * Records the rhythm of a lesson as the player taps it: pressing starts
 * the next note, lifting ends it, and the time in between is silence.
 * That gives a tab found without a rhythm its lengths and rests.
 *
 * @property noteCount Notes to tap. Type: Int
 */
class TapRhythm(private val noteCount: Int) {

    private val beatGrid = BeatGrid()
    private val pressesMillis = mutableListOf<Long>()
    private val releasesMillis = mutableListOf<Long>()

    init {
        require(noteCount > 0) { "There must be a note to tap" }
    }

    /** Notes tapped and let go so far. Type: Int */
    val tappedCount: Int get() = releasesMillis.size

    /** True once every note was tapped and let go. Type: Boolean */
    val isComplete: Boolean get() = tappedCount == noteCount

    /**
     * Starts the next note, ending the one before if it is still held.
     *
     * @param atMillis When the finger went down. Type: Long
     * @return Index of the note that starts, or null if all were tapped. Type: Int?
     */
    fun press(atMillis: Long): Int? {
        release(atMillis)
        if (pressesMillis.size == noteCount) return null
        pressesMillis += atMillis
        return pressesMillis.lastIndex
    }

    /**
     * @param atMillis When the finger was lifted. Type: Long
     * @return Unit
     */
    fun release(atMillis: Long) {
        if (releasesMillis.size < pressesMillis.size) releasesMillis += atMillis
    }

    /**
     * Finds the tempo the taps fit best and writes the notes tapped so far
     * in beats.
     *
     * @param lessonTempoBpm Tempo of the lesson when tapping a later phrase of
     *   it, so its beats stay the same size; null to find it freely. Type: Int?
     * @return The tapped tempo and rhythm. Type: TappedRhythm
     * @throws IllegalStateException If nothing was tapped yet.
     */
    fun result(lessonTempoBpm: Int? = null): TappedRhythm {
        check(tappedCount > 0) { "At least one note must be tapped first" }
        val pressesMillis = pressesMillis.take(tappedCount)
        val gapsMillis = pressesMillis.zipWithNext { earlier, later -> (later - earlier).coerceAtLeast(1L).toDouble() }
        val heldMillis = pressesMillis.indices.map { (releasesMillis[it] - pressesMillis[it]).coerceAtLeast(1L).toDouble() }
        val tempoRangeBpm = lessonTempoBpm?.let { (it * SLOWEST_SHARE).roundToInt()..(it * FASTEST_SHARE).roundToInt() } ?: TEMPO_RANGE_BPM
        val roughTempoBpm = tempoRangeBpm.minBy { tempoBpm -> misfit(gapsMillis, tempoBpm) }
        val gapBeats = gapsMillis.map { snapAboveZero(it / beatMillis(roughTempoBpm)) }
        val tempoBpm = if (gapBeats.isEmpty()) roughTempoBpm else (gapBeats.sum() * MILLIS_PER_MINUTE / gapsMillis.sum()).roundToInt()
        val onlyTapped = gapsMillis.isNotEmpty() && heldMillis.max() < LONGEST_QUICK_TAP_MILLIS
        val noteBeats = heldMillis.mapIndexed { index, held ->
            val gap = gapBeats.getOrNull(index)
            when {
                gap == null && onlyTapped -> DEFAULT_LAST_NOTE_BEATS
                gap == null -> snapAboveZero(held / beatMillis(tempoBpm) + LIFT_BEATS)
                onlyTapped || gapsMillis[index] - held < SHORTEST_SILENCE_MILLIS -> gap
                else -> snapAboveZero(held / beatMillis(tempoBpm) + LIFT_BEATS).coerceAtMost(gap)
            }
        }
        val restBeatsBefore = listOf(0.0) + gapBeats.mapIndexed { index, gap -> gap - noteBeats[index] }
        return TappedRhythm(tempoBpm, LessonRhythm(noteBeats, restBeatsBefore))
    }

    /**
     * @param gapsMillis Times between presses. Type: List<Double>
     * @param tempoBpm Tempo to try. Type: Int
     * @return How badly the taps fit that tempo; ordinary tempos win near ties. Type: Double
     */
    private fun misfit(gapsMillis: List<Double>, tempoBpm: Int): Double {
        val averageCost = if (gapsMillis.isEmpty()) 0.0 else gapsMillis.map { beatGrid.snap(it / beatMillis(tempoBpm)).cost }.average()
        return averageCost + abs(log2(tempoBpm / COMMON_TEMPO_BPM)) * UNCOMMON_TEMPO_COST
    }

    /**
     * @param beats Measured length, in beats. Type: Double
     * @return It on the grid, never shorter than a sixteenth note. Type: Double
     */
    private fun snapAboveZero(beats: Double): Double = beatGrid.snap(beats).beats.coerceAtLeast(SHORTEST_NOTE_BEATS)

    /**
     * @param tempoBpm Beats per minute. Type: Int
     * @return Length of a beat, in milliseconds. Type: Double
     */
    private fun beatMillis(tempoBpm: Int): Double = MILLIS_PER_MINUTE / tempoBpm

    /**
     * @property tempoBpm Tempo it was tapped at. Type: Int
     * @property rhythm Lengths and rests of every note. Type: LessonRhythm
     */
    data class TappedRhythm(val tempoBpm: Int, val rhythm: LessonRhythm)

    private companion object {
        const val MILLIS_PER_MINUTE = 60_000.0
        val TEMPO_RANGE_BPM = 60..160

        /** How far from the lesson's tempo a later phrase may be tapped. Type: Double */
        const val SLOWEST_SHARE = 0.75
        const val FASTEST_SHARE = 1.33
        const val COMMON_TEMPO_BPM = 100.0
        const val UNCOMMON_TEMPO_COST = 0.02
        const val SHORTEST_NOTE_BEATS = 0.25
        const val DEFAULT_LAST_NOTE_BEATS = 1.0

        /** Fingers lift a little before the note is over. Type: Double */
        const val LIFT_BEATS = 0.05

        /** A lift this close to the next press was not meant as a silence. Type: Double */
        const val SHORTEST_SILENCE_MILLIS = 120.0

        /** When no press is held longer, the player is only marking where notes start. Type: Double */
        const val LONGEST_QUICK_TAP_MILLIS = 160.0
    }
}
