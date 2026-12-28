package com.example.wavefret.common.time

import kotlin.math.roundToLong

/**
 * Converts between wall time and musical beats, so the metronome, scoring
 * windows and scrolling display all share one timeline.
 *
 * @property tempoMap How fast the beats go. Type: TempoMap
 * @property startTimeMillis Monotonic time of beat zero, in milliseconds. Type: Long
 */
class BeatClock(private val tempoMap: TempoMap, private val startTimeMillis: Long) {

    /**
     * @param tempoBpm One tempo from beginning to end, in beats per minute. Type: Int
     * @param startTimeMillis Monotonic time of beat zero, in milliseconds. Type: Long
     */
    constructor(tempoBpm: Int, startTimeMillis: Long) : this(TempoMap(tempoBpm), startTimeMillis)

    /**
     * @param timestampMillis Monotonic time to convert. Type: Long
     * @return Fractional beats elapsed since beat zero; negative before it. Type: Double
     */
    fun beatPositionAt(timestampMillis: Long): Double = tempoMap.beatAt((timestampMillis - startTimeMillis).toDouble())

    /**
     * @param beat Beat, which may lie between two whole ones. Type: Double
     * @return When it falls, on the clock's timeline. Type: Long
     */
    fun timeOfBeatMillis(beat: Double): Long = startTimeMillis + tempoMap.millisAt(beat).roundToLong()

    /**
     * @param beatIndex Beat to locate, zero being the start. Type: Int
     * @return Monotonic time the beat falls on, rounded to the millisecond. Type: Long
     */
    fun timeOfBeatMillis(beatIndex: Int): Long = timeOfBeatMillis(beatIndex.toDouble())
}
