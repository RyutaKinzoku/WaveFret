package com.example.wavefret.practice.neck

import com.example.wavefret.practice.TabNote

/**
 * How well the player knows the note at one place. What was learned is
 * never taken back; a miss only makes the place come back sooner.
 *
 * @property found Times it was found on the bass at the first try. Type: Int
 * @property named Times it was named at the first try. Type: Int
 * @property isWeak Whether the latest answer was a miss. Type: Boolean
 */
data class PlaceMemory(val found: Int = 0, val named: Int = 0, val isWeak: Boolean = false) {

    /** Right answers in all. Type: Int */
    val rights: Int get() = found + named

    /**
     * @param place Where it is. Type: TabNote
     * @return Whether it counts as known; an open string has the string's own name, so seeing it is enough. Type: Boolean
     */
    fun isKnownAt(place: TabNote): Boolean = place.fret == 0 || rights >= RIGHTS_TO_KNOW

    private companion object {
        const val RIGHTS_TO_KNOW = 3
    }
}
