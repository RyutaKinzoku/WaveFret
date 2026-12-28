package com.example.wavefret.practice

import kotlin.math.abs

/**
 * The written rhythm of a lesson, in beats as in tab with rhythm: how long
 * each note lasts and the silence (rest) before it, plus any rest after the
 * last note. Rests are part of the groove: the bass stops so the beat can
 * breathe.
 *
 * @property noteBeats Length of each note, in beats (a quarter note is 1). Type: List<Double>
 * @property restBeatsBefore Rest just before each note, in beats; 0 for none. Type: List<Double>
 * @property restBeatsAtEnd Rest after the last note, in beats. Type: Double
 * @property isGuess Whether it was worked out from a tab's spacing instead of read or played. Type: Boolean
 * @property beatsPerBar Beats in a bar as its time signature counts them, the 6 of 6/8, or null if the lesson doesn't say. Type: Int?
 * @property pickupBeats Beats before the first full bar, for tunes that lead into it. Type: Double
 * @property beatUnit What the time signature counts, the 8 of 6/8; 4 is a quarter note. Type: Int
 * @property writtenRests Rests written one after another, in the player's order: those before each note, then those at the end; empty when each silence is one rest. Read [rests] instead. Type: List<List<Double>>
 */
data class LessonRhythm(
    val noteBeats: List<Double>,
    val restBeatsBefore: List<Double>,
    val restBeatsAtEnd: Double = 0.0,
    val isGuess: Boolean = false,
    val beatsPerBar: Int? = null,
    val pickupBeats: Double = 0.0,
    val beatUnit: Int = QUARTER_UNIT,
    val writtenRests: List<List<Double>> = emptyList()
) {
    /** The rests before each note, then those at the end, each with its length in beats. Type: List<List<Double>> */
    val rests: List<List<Double>> get() = (restBeatsBefore + restBeatsAtEnd).mapIndexed { gap, total ->
        val written = writtenRests.getOrNull(gap).orEmpty()
        when {
            total <= 0.0 -> emptyList()
            abs(written.sum() - total) < ROUNDING_BEATS -> written
            // Its length was changed as a whole
            else -> listOf(total)
        }
    }

    /** Length of a bar where a quarter note is 1, or null if the bars aren't known. Type: Double? */
    val barBeats: Double? get() = beatsPerBar?.let { it * QUARTER_UNIT.toDouble() / beatUnit }

    init {
        require(noteBeats.size == restBeatsBefore.size) { "Every note needs a length and a rest before it" }
        require(noteBeats.all { it > 0.0 }) { "Every note must last some time" }
        require(restBeatsBefore.all { it >= 0.0 } && restBeatsAtEnd >= 0.0) { "Rests cannot be negative" }
        require(beatsPerBar == null || beatsPerBar > 0) { "A bar needs at least one beat" }
        require(beatUnit in BEAT_UNITS) { "A bar counts halves, quarters, eighths or sixteenths" }
        require(pickupBeats >= 0.0 && pickupBeats < (barBeats ?: Double.MAX_VALUE)) { "The pickup must be shorter than a bar" }
    }

    /**
     * @param noteBeats Length of each note. Type: List<Double>
     * @param rests The rests before each note, then those at the end. Type: List<List<Double>>
     * @return The same bars with these notes and rests. Type: LessonRhythm
     */
    fun with(noteBeats: List<Double>, rests: List<List<Double>>): LessonRhythm = copy(
        noteBeats = noteBeats,
        restBeatsBefore = rests.dropLast(1).map { it.sum() },
        restBeatsAtEnd = rests.last().sum(),
        writtenRests = if (rests.any { it.size > 1 }) rests else emptyList()
    )

    /**
     * @param gap Which silence: that before this note, or one past the last for the end. Type: Int
     * @param gapRests The rests in it. Type: List<Double>
     * @return The rhythm with them there. Type: LessonRhythm
     */
    fun withRests(gap: Int, gapRests: List<Double>): LessonRhythm = with(noteBeats, rests.toMutableList().also { it[gap] = gapRests })

    /**
     * @param startBeat A moment in the lesson, in beats from its start. Type: Double
     * @return Beats from there to the next bar line, 0 on one or when the bars aren't known. Type: Double
     */
    fun pickupFrom(startBeat: Double): Double {
        val barBeats = barBeats ?: return 0.0
        val beatsLeft = (pickupBeats - startBeat).mod(barBeats)
        return if (beatsLeft < ROUNDING_BEATS || beatsLeft > barBeats - ROUNDING_BEATS) 0.0 else beatsLeft
    }

    companion object {
        private const val QUARTER_UNIT = 4
        private val BEAT_UNITS = setOf(2, 4, 8, 16)

        /** Triplets don't add up to whole beats exactly. */
        private const val ROUNDING_BEATS = 1e-3

        /**
         * @param noteBeats Length of each note. Type: List<Double>
         * @param restsBefore The rests before each note. Type: List<List<Double>>
         * @param end The rests after the last one. Type: List<Double>
         * @return Their rhythm. Type: LessonRhythm
         */
        fun of(noteBeats: List<Double>, restsBefore: List<List<Double>>, end: List<Double>): LessonRhythm =
            LessonRhythm(noteBeats, noteBeats.map { 0.0 }).with(noteBeats, restsBefore + listOf(end))

        /**
         * @param noteCount Notes in the lesson. Type: Int
         * @return One beat per note and no rests, the rhythm of a lesson without one. Type: LessonRhythm
         */
        fun oneBeatPerNote(noteCount: Int): LessonRhythm =
            LessonRhythm(noteBeats = List(noteCount) { 1.0 }, restBeatsBefore = List(noteCount) { 0.0 })
    }
}
