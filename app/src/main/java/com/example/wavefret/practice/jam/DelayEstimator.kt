package com.example.wavefret.practice.jam

/**
 * Learns how late the player's notes reach the app: the phone needs time to
 * play the band and to record the bass, and every phone and headphone is
 * different. Nobody plays late by the same amount on every note, so the
 * usual offset is the phone's, and it is taken off without anyone having to
 * calibrate anything.
 *
 * @param startingSeconds The delay learned last time. Type: Double
 */
class DelayEstimator(startingSeconds: Double) {

    /** The delay to take off, in seconds. Type: Double */
    var seconds: Double = startingSeconds
        private set

    private val offsets = ArrayDeque<Double>()

    /**
     * @param offsetSeconds How far from its moment a note was played, with the current delay already taken off. Type: Double
     * @return Unit
     */
    fun onHit(offsetSeconds: Double) {
        offsets.addLast(offsetSeconds)
        if (offsets.size > HITS_REMEMBERED) offsets.removeFirst()
    }

    /**
     * Takes in what the latest hits showed. Called between turns, so timing
     * never jumps in the middle of a riff.
     *
     * @return Unit
     */
    fun settle() {
        if (offsets.size < FEWEST_HITS) return
        val usualOffset = offsets.sorted()[offsets.size / 2]
        seconds = (seconds + usualOffset).coerceIn(SHORTEST_SECONDS, LONGEST_SECONDS)
        offsets.clear()
    }

    companion object {
        /** Longest delay believed, in seconds; Bluetooth headphones come close. Type: Double */
        const val LONGEST_SECONDS = 0.5

        private const val SHORTEST_SECONDS = -0.1
        private const val FEWEST_HITS = 4
        private const val HITS_REMEMBERED = 24
    }
}
