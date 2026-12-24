package com.example.wavefret.practice.jam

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

    /** The player's first go at a riff just heard. */
    ANSWER,

    /** Another go at the same riff. */
    AGAIN,

    /** Only the riff's main notes. */
    SIMPLER,

    /** The set's best riff once more, with the whole band. */
    ENCORE
}

/**
 * One time through a riff: either the band plays it to the player or the
 * player plays it with the band.
 *
 * @property label Why it is being played. Type: TurnLabel
 * @property riff What is played. Type: Riff
 * @property groove Style. Type: Groove
 * @property pulse Tempo and swing. Type: Pulse
 * @property cue What the band does. Type: BandCue
 * @property card Which riff of the set it is, from 1. Type: Int
 */
data class Turn(val label: TurnLabel, val riff: Riff, val groove: Groove, val pulse: Pulse, val cue: BandCue, val card: Int) {

    /** True when the player should play, false when they listen. Type: Boolean */
    val isPlayersTurn: Boolean get() = !cue.playsRiff
}
