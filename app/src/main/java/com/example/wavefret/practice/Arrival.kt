package com.example.wavefret.practice

/** How the hand gets to a note from the one before it, on a string that keeps ringing, without a new pluck. */
enum class Arrival {

    /** The finger slides along the string. */
    SLIDE,

    /** Another finger lands on a higher fret (hammer-on), or leaves for a lower one (pull-off). */
    HAMMER
}
