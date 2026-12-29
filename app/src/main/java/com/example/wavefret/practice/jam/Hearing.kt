package com.example.wavefret.practice.jam

/**
 * A string being plucked.
 *
 * @property seconds When, on the jam's timeline. Type: Double
 * @property rise How many times louder the sound became; about 1 is no pluck at all. Type: Double
 */
data class Pluck(val seconds: Double, val rise: Double)

/** What can be heard of the player's bass at one moment. */
interface Hearing {

    /** The moment, on the jam's timeline, in seconds. Type: Double */
    val nowSeconds: Double

    /**
     * @param midiNumber A note as a MIDI number. Type: Int
     * @param ringingMidiNumber The note before it, which may ring on under it, or null for none. Type: Int?
     * @return True if that very note is sounding now. Type: Boolean
     */
    fun isSounding(midiNumber: Int, ringingMidiNumber: Int? = null): Boolean

    /**
     * @param fromSeconds Start of a stretch of the recent past. Type: Double
     * @param toSeconds Its end. Type: Double
     * @return The strongest pluck in it, or null if it is no longer remembered. Type: Pluck?
     */
    fun pluckBetween(fromSeconds: Double, toSeconds: Double): Pluck?
}
