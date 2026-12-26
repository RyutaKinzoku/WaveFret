package com.example.wavefret.practice

import com.example.wavefret.practice.progression.TimingSummary

/**
 * Learns how late the phone's click comes out of the speaker and the bass
 * gets back into the app. Every phone and headphone is different, and
 * nobody plays late by the same amount on every note, so what a steady run
 * was off by is taken to be the phone's doing.
 */
object ClickDelay {

    /** For a phone not known yet: sound always comes out late, on most phones by more than this. Type: Long */
    const val STARTING_MILLIS = 60L

    private const val LONGEST_MILLIS = 500L
    private const val FEWEST_HITS = 8
    private const val WIDEST_SPREAD_MILLIS = 90L

    /**
     * @param timing How the run that just ended kept time, or null if nothing was hit. Type: TimingSummary?
     * @param currentMillis The delay already learned, or null before that. Type: Long?
     * @return The delay to allow for from now on; unchanged if the run was too short or uneven to tell. Type: Long?
     */
    fun after(timing: TimingSummary?, currentMillis: Long?): Long? {
        if (timing == null || timing.hitCount < FEWEST_HITS || timing.spreadMillis > WIDEST_SPREAD_MILLIS) return currentMillis
        val learned = if (currentMillis == null) STARTING_MILLIS + timing.usualOffsetMillis else currentMillis + timing.usualOffsetMillis / 2
        return learned.coerceIn(0, LONGEST_MILLIS)
    }
}
