package com.example.wavefret.practice.jam

import com.example.wavefret.common.music.NoteMapper
import com.example.wavefret.common.music.centsBetween
import kotlin.math.abs

/** What the first pluck of a jam showed. */
sealed interface TuneUp {
    /** Nothing steady heard yet. */
    data object Waiting : TuneUp

    /** The open E is there and in tune: start the band. */
    data object Ready : TuneUp

    /**
     * The open E is there but out of tune, which would make every note wrong.
     *
     * @property isLow True if it is flat, false if it is sharp. Type: Boolean
     */
    data class OutOfTune(val isLow: Boolean) : TuneUp

    /** Some other string. */
    data object OtherString : TuneUp
}

/**
 * Starts a jam from the player's hands: plucking the open E shows that the
 * microphone hears the bass and that it is in tune, without a separate step.
 *
 * @param needsQuietFirst True right after a set, so a string still ringing doesn't start the next one. Type: Boolean
 * @param outOfTuneCents How far from an E still counts as an E out of tune, not as another note. Type: Double
 */
class TuneUpCheck(needsQuietFirst: Boolean = false, private val outOfTuneCents: Double = SAME_STRING_CENTS) {

    private val recentPitches = ArrayDeque<Double>()
    private var quietReadingsNeeded = if (needsQuietFirst) QUIET_READINGS else 0

    /**
     * @param pitchHz Pitch heard now, or null for none. Type: Double?
     * @return What is known so far. Type: TuneUp
     */
    fun onPitch(pitchHz: Double?): TuneUp {
        if (pitchHz == null) {
            recentPitches.clear()
            quietReadingsNeeded--
            return TuneUp.Waiting
        }
        if (quietReadingsNeeded > 0) return TuneUp.Waiting
        recentPitches.addLast(pitchHz)
        if (recentPitches.size > STEADY_READINGS) recentPitches.removeFirst()
        val isSteady = recentPitches.size == STEADY_READINGS && recentPitches.all { abs(centsBetween(recentPitches.first(), it)) <= STEADY_CENTS }
        if (!isSteady) return TuneUp.Waiting

        val centsOff = listOf(OPEN_E_MIDI, OPEN_E_MIDI + SEMITONES_PER_OCTAVE)
            .map { centsBetween(NoteMapper.frequencyOf(it), pitchHz) }
            .minBy { abs(it) }
        return when {
            abs(centsOff) <= IN_TUNE_CENTS -> TuneUp.Ready
            abs(centsOff) <= outOfTuneCents -> TuneUp.OutOfTune(isLow = centsOff < 0)
            else -> TuneUp.OtherString
        }
    }

    companion object {
        /** Readings without a note, about half a second, that count as quiet. Type: Int */
        const val QUIET_READINGS = 20

        private const val OPEN_E_MIDI = 28
        private const val SEMITONES_PER_OCTAVE = 12
        private const val STEADY_READINGS = 3
        private const val STEADY_CENTS = 30.0
        private const val IN_TUNE_CENTS = 30.0
        private const val SAME_STRING_CENTS = 180.0
    }
}
