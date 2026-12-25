package com.example.wavefret.practice.jam

import kotlin.math.ceil

/** The one thing the player needs to know at a moment, readable from across the room. */
sealed interface JamPrompt {
    /** The band plays; just listen. */
    data object Listen : JamPrompt

    /**
     * The player's turn is next.
     *
     * @property beats Beats left. Type: Int
     */
    data class CountIn(val beats: Int) : JamPrompt

    /** The player plays. */
    data object Play : JamPrompt

    companion object {
        /**
         * @param frame What is happening. Type: JamFrame
         * @return What to tell the player. Type: JamPrompt
         */
        fun of(frame: JamFrame): JamPrompt = when (frame.turn.phase) {
            TurnPhase.LISTEN -> Listen
            TurnPhase.GET_READY -> CountIn(ceil(-frame.step / Riff.STEPS_PER_BEAT).toInt().coerceAtLeast(1))
            TurnPhase.PLAY -> Play
        }
    }
}

/** How to greet the player at the end of a set. */
enum class SetMood {
    /** Nearly every note. */
    TIGHT,

    /** Most notes. */
    GROOVING,

    /** Still finding it. */
    WARMING_UP,

    /** The band stopped because it could not hear them. */
    LOST_YOU
}
