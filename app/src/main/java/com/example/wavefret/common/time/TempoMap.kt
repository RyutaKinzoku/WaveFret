package com.example.wavefret.common.time

/**
 * A new tempo in the middle of a piece.
 *
 * @property beat From which beat on. Type: Double
 * @property bpm Beats per minute from there. Type: Int
 */
data class TempoChange(val beat: Double, val bpm: Int)

/**
 * How fast a piece goes from beginning to end, which says when each beat
 * falls.
 *
 * @property startBpm Tempo at the start, and before it. Type: Int
 * @property changes Later tempos, in order. Type: List<TempoChange>
 */
data class TempoMap(val startBpm: Int, val changes: List<TempoChange> = emptyList()) {

    init {
        require(startBpm > 0 && changes.all { it.bpm > 0 }) { "Tempo must be positive, was $startBpm, $changes" }
        require(changes.all { it.beat > 0 } && changes.zipWithNext().all { (earlier, later) -> earlier.beat < later.beat }) { "Tempo changes must be in order" }
    }

    /** A stretch at one tempo, with when it starts. */
    private data class Stretch(val beat: Double, val millis: Double, val beatMillis: Double)

    private val stretches: List<Stretch> = changes.runningFold(Stretch(0.0, 0.0, MILLIS_PER_MINUTE / startBpm)) { before, change ->
        Stretch(change.beat, before.millis + (change.beat - before.beat) * before.beatMillis, MILLIS_PER_MINUTE / change.bpm)
    }

    /**
     * @param beat A beat, negative before the start. Type: Double
     * @return When it falls, in ms from the start. Type: Double
     */
    fun millisAt(beat: Double): Double = (stretches.lastOrNull { it.beat <= beat } ?: stretches.first()).let { it.millis + (beat - it.beat) * it.beatMillis }

    /**
     * @param millis Time from the start, in ms, negative before it. Type: Double
     * @return The beat then. Type: Double
     */
    fun beatAt(millis: Double): Double = (stretches.lastOrNull { it.millis <= millis } ?: stretches.first()).let { it.beat + (millis - it.millis) / it.beatMillis }

    /**
     * @param beat A beat. Type: Double
     * @return The tempo there. Type: Int
     */
    fun bpmAt(beat: Double): Int = changes.lastOrNull { it.beat <= beat }?.bpm ?: startBpm

    /**
     * @param countInBeats Beats counted before the piece. Type: Int
     * @return The tempos with them in front, at the first one. Type: TempoMap
     */
    fun after(countInBeats: Int): TempoMap = copy(changes = changes.map { it.copy(beat = it.beat + countInBeats) })

    private companion object {
        const val MILLIS_PER_MINUTE = 60_000.0
    }
}
