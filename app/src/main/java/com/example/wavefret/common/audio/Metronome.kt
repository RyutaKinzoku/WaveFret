package com.example.wavefret.common.audio

import com.example.wavefret.common.time.BeatClock
import com.example.wavefret.common.time.Clock
import kotlin.math.ceil
import kotlinx.coroutines.delay

/**
 * Clicks on every beat of a [BeatClock], accenting the first beat of each
 * bar. Each click is scheduled against the clock rather than by chaining
 * fixed delays, so timing drift never accumulates.
 *
 * @property clickPlayer Produces the audible click. Type: MetronomeClickPlayer
 * @property clock Time source shared with the BeatClock. Type: Clock
 * @property barBeats Beats between accented clicks. Type: Double
 * @property clickEveryBeats Beats between clicks. Type: Double
 * @property firstBarBeat A beat that is accented; the others are whole bars from it. Type: Double
 */
class Metronome(
    private val clickPlayer: MetronomeClickPlayer,
    private val clock: Clock,
    private val barBeats: Double = DEFAULT_BAR_BEATS,
    private val clickEveryBeats: Double = 1.0,
    private val firstBarBeat: Double = 0.0
) {

    /**
     * Suspends while clicking from beat 0 until beatCount; cancel the calling
     * coroutine to stop early. Beats already in the past are skipped.
     *
     * @param beatClock Timeline to click along. Type: BeatClock
     * @param beatCount How many beats to click through. Type: Int
     * @return Unit
     */
    suspend fun play(beatClock: BeatClock, beatCount: Int) {
        for (click in 0 until ceil(beatCount / clickEveryBeats).toInt()) {
            val beat = click * clickEveryBeats
            val millisUntilBeat = beatClock.timeOfBeatMillis(beat) - clock.currentTimeMillis()
            if (millisUntilBeat < 0) continue
            delay(millisUntilBeat)
            clickPlayer.playClick(isAccented = (beat - firstBarBeat).mod(barBeats) == 0.0)
        }
    }

    private companion object {
        const val DEFAULT_BAR_BEATS = 4.0
    }
}
