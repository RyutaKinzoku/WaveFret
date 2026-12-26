package com.example.wavefret.practice.jam

/** The three parts of every round, always in this order, so the player always knows what comes next. */
enum class TurnPhase {
    /** The band plays the riff to the player. */
    LISTEN,

    /** The drummer counts one bar while the player finds the first note. */
    GET_READY,

    /** The player plays the riff, once. */
    PLAY
}

/** Why the band is playing this riff now. */
enum class TurnLabel {
    /** An easy first riff to settle in. */
    WARM_UP,

    /** A riff not heard before. */
    NEW_RIFF,

    /** The first riff with something new in it. */
    NEW_SKILL,

    /** A riff that went badly earlier, for another try. */
    REMATCH,

    /** Another go at the same riff. */
    AGAIN,

    /** Only the riff's main notes. */
    SIMPLER,

    /** Notes called by name, to be found anywhere on the neck. */
    NOTE_CALL,

    /** The set's best riff once more, with the whole band. */
    ENCORE
}

/**
 * One part of a round: the band plays the riff to the player, counts them
 * in, or the player plays it with the band.
 *
 * @property label Why it is being played. Type: TurnLabel
 * @property riff What is played. Type: Riff
 * @property groove Style. Type: Groove
 * @property pulse Tempo and swing. Type: Pulse
 * @property cue What the band does. Type: BandCue
 * @property card Which riff of the set it is, from 1. Type: Int
 */
data class Turn(val label: TurnLabel, val riff: Riff, val groove: Groove, val pulse: Pulse, val cue: BandCue, val card: Int) {

    /** Which part of the round it is. Type: TurnPhase */
    val phase: TurnPhase get() = cue.phase

    /** True when the player should play. Type: Boolean */
    val isPlayersTurn: Boolean get() = phase == TurnPhase.PLAY

    /** True when only the notes' names are shown; another go shows where they are. Type: Boolean */
    val hidesPlaces: Boolean get() = label == TurnLabel.NOTE_CALL

    /** Length in half beats: the count is one bar, the riff two. Type: Int */
    val steps: Int get() = if (phase == TurnPhase.GET_READY) Riff.STEPS_PER_ROW else Riff.STEPS

    /** Where in the riff it starts, in half beats; the count comes before the riff, so it runs up to 0. Type: Int */
    val firstStep: Int get() = if (phase == TurnPhase.GET_READY) -steps else 0

    /** Length in seconds. Type: Double */
    val seconds: Double get() = pulse.secondsAtStep(steps)
}
