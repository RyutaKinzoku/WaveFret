package com.example.wavefret.practice.jam

/**
 * Listens for the open E between sets, on one microphone's behalf. When a
 * set ends it starts over and first waits for quiet, so a string left
 * ringing can't start the next set and skip the results.
 *
 * Every microphone job has its own: after leaving and coming back, the old
 * job can still be finishing its last reading. The hand-over between the
 * threads is modelled in docs/tla/JamThreads.tla.
 *
 * @param needsQuietFirst True if a string may still ring from the screen before, so the first set also waits for quiet. Type: Boolean
 * @property setsEnded How many sets have ended so far; must go up before the set stops being visible to the microphone. Type: () -> Int
 */
class TuneUpWatch(needsQuietFirst: Boolean = false, private val setsEnded: () -> Int) {

    private var endsSeen = setsEnded()
    private var check = TuneUpCheck(needsQuietFirst = needsQuietFirst)

    /**
     * @param pitchHz Pitch heard now, or null for none. Type: Double?
     * @return What is known so far. Type: TuneUp
     */
    fun onPitch(pitchHz: Double?): TuneUp {
        val ends = setsEnded()
        if (ends != endsSeen) {
            endsSeen = ends
            check = TuneUpCheck(needsQuietFirst = true)
        }
        return check.onPitch(pitchHz)
    }
}
