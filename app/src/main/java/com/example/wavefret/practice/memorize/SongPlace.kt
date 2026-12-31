package com.example.wavefret.practice.memorize

import com.example.wavefret.practice.Exercise

/**
 * Where the song is while the tab is hidden, so that a player who got lost
 * can wait and join in again at the next phrase.
 *
 * @param song What is being played. Type: Exercise
 */
class SongPlace(song: Exercise) {

    private val phrases = Phrases.of(song)

    /**
     * @property phrase Phrase being played, counting from 1. Type: Int
     * @property phraseCount Phrases in the song, repeats included. Type: Int
     * @property nextStart First note of the next phrase, or null in the last one. Type: Int?
     */
    data class Place(val phrase: Int, val phraseCount: Int, val nextStart: Int?)

    /**
     * @param playheadPosition Where the click is, in fractional note positions. Type: Double
     * @return The place, or null before the first note and for a riff of a single phrase. Type: Place?
     */
    fun at(playheadPosition: Double): Place? {
        if (playheadPosition < 0 || phrases.size < 2) return null
        val index = phrases.indexOfLast { it.first <= playheadPosition }
        return Place(index + 1, phrases.size, phrases.getOrNull(index + 1)?.first)
    }
}
