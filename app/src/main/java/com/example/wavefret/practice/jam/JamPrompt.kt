package com.example.wavefret.practice.jam

/** The one thing the player needs to know at a moment, readable from across the room. */
sealed interface JamPrompt {
    /** The band plays; just listen. */
    data object Listen : JamPrompt

    /**
     * Almost the player's turn.
     *
     * @property beats Beats left. Type: Int
     */
    data class CountIn(val beats: Int) : JamPrompt

    /** The player plays. */
    data object Play : JamPrompt

    companion object {
        private const val COUNT_IN_BEATS = 3

        /**
         * @param frame What is happening. Type: JamFrame
         * @return What to tell the player. Type: JamPrompt
         */
        fun of(frame: JamFrame): JamPrompt {
            if (frame.turn.isPlayersTurn) return Play
            val beatsLeft = (Riff.STEPS - frame.step.toInt() + 1) / Riff.STEPS_PER_BEAT
            return if (beatsLeft <= COUNT_IN_BEATS) CountIn(beatsLeft.coerceAtLeast(1)) else Listen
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
