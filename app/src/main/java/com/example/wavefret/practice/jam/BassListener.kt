package com.example.wavefret.practice.jam

import com.example.wavefret.common.audio.BiquadFilter
import com.example.wavefret.common.audio.PluckGate
import com.example.wavefret.common.audio.RingingNoteRemover
import com.example.wavefret.common.audio.TargetedPitchDetector
import com.example.wavefret.common.audio.YinPitchDetector
import com.example.wavefret.common.music.NoteMapper
import com.example.wavefret.common.music.centsBetween
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Picks the player's bass out of what the microphone hears while a band is
 * playing. It keeps only the lows, where the band leaves room, remembers
 * the last second or so, and answers two questions about it: is this note
 * sounding, and when was a string last plucked.
 *
 * @param sampleRate Samples per second of the microphone. Type: Int
 */
class BassListener(sampleRate: Int) : Hearing {

    private val lowPass = BiquadFilter.lowPass(LOWS_BELOW_HZ, sampleRate)
    private val lowRate = sampleRate / DECIMATION
    private val recent = FloatArray((REMEMBERED_SECONDS * lowRate).toInt())
    private val noteCheck = TargetedPitchDetector(confidenceThreshold = MOST_APERIODIC)
    private val ringingNoteRemover = RingingNoteRemover()
    private val pitchDetector = YinPitchDetector()
    private val pluckGate = PluckGate(minimumRms = FAINTEST_LEVEL)
    private var isEvenReading = false
    private var isPluckRinging = false

    private val blockLevels = ArrayList<Double>(READINGS_PER_BLOCK)
    private val quietLevels = ArrayDeque<Double>()
    private var loudestLevel = 0.0
    private var level = 0.0
    private var readingsIntoPlayersTurn = 0

    override var nowSeconds: Double = 0.0
        private set

    /**
     * @param samples The next [SAMPLES_PER_READING] samples from the microphone. Type: FloatArray
     * @param endSeconds When the last of them was played, on the jam's timeline. Type: Double
     * @param isPlayersTurn False while the band's own bass plays, so its loudness isn't taken for the player's. Type: Boolean
     * @return Unit
     */
    fun hear(samples: FloatArray, endSeconds: Double, isPlayersTurn: Boolean = true) {
        val lows = lowPass.process(samples)
        val added = lows.size / DECIMATION
        recent.copyInto(recent, 0, added, recent.size)
        for (index in 0 until added) recent[recent.size - added + index] = lows[index * DECIMATION]
        nowSeconds = endSeconds
        level = levelOf(recent.size - LEVEL_SAMPLES, recent.size)
        rememberLevel(isPlayersTurn)
        // Every other reading, so that the windows half overlap
        isEvenReading = !isEvenReading
        if (isEvenReading) isPluckRinging = pluckGate.hasSignal(latestWindow())
    }

    override fun isSounding(midiNumber: Int, ringingMidiNumber: Int?): Boolean {
        if (!isPlayerAudible) return false
        val expectedHz = NoteMapper.frequencyOf(midiNumber)
        val window = latestWindow()
        if (isNear(expectedHz, window, lowRate)) return true
        if (ringingMidiNumber == null) return false
        val withoutRinging = ringingNoteRemover.without(window, lowRate, NoteMapper.frequencyOf(ringingMidiNumber)) ?: return false
        return isNear(expectedHz, withoutRinging, lowRate / 2)
    }

    /**
     * @param expectedHz Pitch of a note. Type: Double
     * @param sound Sound to look for it in. Type: FloatArray
     * @param soundRate Samples per second of it. Type: Int
     * @return True if the note sounds in it, in tune enough. Type: Boolean
     */
    private fun isNear(expectedHz: Double, sound: FloatArray, soundRate: Int): Boolean =
        noteCheck.detectNear(sound, soundRate, expectedHz)?.let { abs(centsBetween(expectedHz, it)) <= CENTS_TOLERANCE } ?: false

    override fun pluckBetween(fromSeconds: Double, toSeconds: Double): Pluck? {
        val first = maxOf(LOOK_BACK_FRAMES, frameAt(fromSeconds))
        val last = minOf(frameAt(toSeconds), (recent.size - FRAME_SAMPLES) / FRAME_HOP)
        if (first > last) return null
        val levels = DoubleArray(last + 1) { frame -> if (frame >= first - LOOK_BACK_FRAMES) levelOf(frame * FRAME_HOP, frame * FRAME_HOP + FRAME_SAMPLES) else 0.0 }

        /** The quietest moment just before a frame. */
        fun before(frame: Int): Double = (1..LOOK_BACK_FRAMES).minOf { levels[frame - it] }
        val pluckFrame = (first..last).maxBy { levels[it] - before(it) }
        return Pluck(
            seconds = secondsAt(pluckFrame) + ONSET_CORRECTION_SECONDS,
            rise = levels[pluckFrame] / (before(pluckFrame) + quietLevel() + FAINTEST_LEVEL)
        )
    }

    /** @return The pitch of the plucked note that is sounding, in Hz, or null for none; an engine passing by is none. Type: Double? */
    fun pitchHz(): Double? = if (isPlayerAudible && isPluckRinging) pitchDetector.detectPitch(latestWindow(), lowRate) else null

    /**
     * The player must be clearly louder than the band's own lows. Someone who
     * never stops playing would raise that bar against themselves, so it
     * never goes above a small share of their loudest note.
     *
     * True if the lows are loud enough to be the player. Type: Boolean
     */
    private val isPlayerAudible: Boolean
        get() = level > maxOf(FAINTEST_LEVEL, minOf(quietLevel() * TIMES_ABOVE_QUIET, loudestLevel * SHARE_OF_LOUDEST))

    /**
     * @param isPlayersTurn False while the band's own bass plays. Type: Boolean
     * @return Unit
     */
    private fun rememberLevel(isPlayersTurn: Boolean) {
        readingsIntoPlayersTurn = if (isPlayersTurn) readingsIntoPlayersTurn + 1 else 0
        // The band's last note is still dying away as the player's turn begins.
        if (readingsIntoPlayersTurn > READINGS_UNTIL_BAND_IS_QUIET) loudestLevel = maxOf(level, loudestLevel * LOUDEST_FADE_PER_READING)
        blockLevels += level
        if (blockLevels.size < READINGS_PER_BLOCK) return
        quietLevels.addLast(blockLevels.sorted()[blockLevels.size / 2])
        blockLevels.clear()
        if (quietLevels.size > BLOCKS_REMEMBERED) quietLevels.removeFirst()
    }

    /** @return Typical level of the quietest recent moment: the room and the band without the player. Type: Double */
    private fun quietLevel(): Double = quietLevels.minOrNull() ?: 0.0

    /** @return The latest stretch of lows, long enough to tell the pitch of a low E. Type: FloatArray */
    private fun latestWindow(): FloatArray = recent.copyOfRange(recent.size - WINDOW_SAMPLES, recent.size)

    /**
     * @param from First remembered sample. Type: Int
     * @param to Sample to stop before. Type: Int
     * @return Root-mean-square level between them. Type: Double
     */
    private fun levelOf(from: Int, to: Int): Double {
        var sumOfSquares = 0.0
        for (index in from until to) sumOfSquares += recent[index] * recent[index].toDouble()
        return sqrt(sumOfSquares / (to - from))
    }

    /**
     * @param seconds A moment on the jam's timeline. Type: Double
     * @return The level frame that starts there. Type: Int
     */
    private fun frameAt(seconds: Double): Int = ((recent.size - (nowSeconds - seconds) * lowRate) / FRAME_HOP).toInt()

    /**
     * @param frame A level frame. Type: Int
     * @return When it starts, on the jam's timeline. Type: Double
     */
    private fun secondsAt(frame: Int): Double = nowSeconds - (recent.size - frame * FRAME_HOP).toDouble() / lowRate

    companion object {
        /** Microphone samples taken in at a time: a reading every 23 ms. Type: Int */
        const val SAMPLES_PER_READING = 1_024

        private const val DECIMATION = 4
        private const val LOWS_BELOW_HZ = 300.0
        private const val REMEMBERED_SECONDS = 1.3

        /** 93 ms: two whole periods of a low E and some to spare. */
        private const val WINDOW_SAMPLES = 1_024
        private const val MOST_APERIODIC = 0.2
        private const val CENTS_TOLERANCE = 45.0

        private const val LEVEL_SAMPLES = 512
        private const val FAINTEST_LEVEL = 0.0006
        private const val TIMES_ABOVE_QUIET = 5.0
        private const val SHARE_OF_LOUDEST = 0.15
        private const val LOUDEST_FADE_PER_READING = 0.9997
        private const val READINGS_UNTIL_BAND_IS_QUIET = 8
        private const val READINGS_PER_BLOCK = 32
        private const val BLOCKS_REMEMBERED = 27

        private const val FRAME_HOP = 64
        private const val FRAME_SAMPLES = 256
        private const val LOOK_BACK_FRAMES = 4

        /** The level frame that rises most starts just before the pluck it contains. */
        private const val ONSET_CORRECTION_SECONDS = 0.008
    }
}
