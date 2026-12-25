package com.example.wavefret.practice.jam

/**
 * What the jam teaches, one small new thing per level, in the order a
 * bassist can use them: a level is reached by playing, never by choosing.
 */
enum class JamSkill {
    /** Roots on open strings: no fretting hand yet. */
    OPEN_STRINGS,

    /** Short notes and gaps: letting the band through. */
    SILENCE,

    /** The 3rd fret. */
    THIRD_FRET,

    /** The 2nd fret, which completes the open minor pentatonic. */
    SECOND_FRET,

    /** Notes between the beats. */
    OFF_BEAT,

    /** The same note two strings up. */
    OCTAVES,

    /** One shape moved across the strings to follow the chord. */
    MOVING_SHAPES,

    /** The same shapes from the 5th fret up. */
    UP_THE_NECK,

    /** A note on almost every half beat. */
    RUNNING_EIGHTHS,

    /** A note on every beat, stepping from chord to chord. */
    WALKING,

    /** The major 3rd and 6th: the bright side of the same shapes. */
    MAJOR_SOUND,

    /** The note between the 4th and the 5th that makes a line sound like blues. */
    BLUE_NOTE,

    /** Octaves on almost every half beat. */
    DISCO_OCTAVES,

    /** Running half beats that follow the chord across the strings. */
    DRIVING_CHANGES,

    /** All of it, high on the neck and at the band's top speed. */
    FULL_SPEED;

    /** The level that introduces it, starting at 1. Type: Int */
    val level: Int get() = ordinal + 1

    companion object {
        /**
         * @param level A jam level; levels past the last skill stay on it. Type: Int
         * @return The skill that level introduces. Type: JamSkill
         */
        fun forLevel(level: Int): JamSkill = entries[(level - 1).coerceIn(entries.indices)]
    }
}
