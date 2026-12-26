package com.example.wavefret.practice.reading

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.common.music.centsBetween
import com.example.wavefret.practice.TabNote
import kotlin.math.abs

/** What the sound of a note says about the string it is on. */
enum class StringTuning {
    /** Nothing wrong with the string: judge the note as usual. */
    FINE,

    /** Something is off, but the pitch isn't steady yet: don't judge it. */
    WAIT,

    /** The open string sounds too low. */
    TOO_LOW,

    /** The open string sounds too high. */
    TOO_HIGH,

    /** A fretted note is off, which may be the string or the finger: the open string tells. */
    CHECK_OPEN_STRING,

    /** The open string is in tune, so it was the fret. */
    OPEN_STRING_IS_FINE
}

/**
 * Keeps a string that is out of tune from being called a wrong note. Only
 * an open string is ever blamed, because pressing hard or bending changes
 * a fretted note too.
 */
class StringTuningWatch {

    private val recentPitches = ArrayDeque<Double>()

    /** The fretted note whose open string is being checked. */
    private var checking: TabNote? = null

    /** Whether the open string has been judged; until it stops ringing it isn't an answer to the note. */
    private var hasAnswered = false

    /** The fretted note whose string turned out fine. */
    private var cleared: TabNote? = null

    /**
     * @param note The note asked for. Type: TabNote
     * @param frequencyHz Pitch heard, or null for silence. Type: Double?
     * @return What it says about the string. Type: StringTuning
     */
    fun onPitch(note: TabNote, frequencyHz: Double?): StringTuning {
        if (frequencyHz == null) {
            recentPitches.clear()
            if (hasAnswered) checking = null
            hasAnswered = false
            return StringTuning.FINE
        }
        recentPitches.addLast(frequencyHz)
        if (recentPitches.size > STEADY_READINGS) recentPitches.removeFirst()

        val fromOpen = centsBetween(BassTunings.STANDARD.strings[note.stringIndex].frequencyHz, frequencyHz)
        val fromNote = fromOpen - note.fret * CENTS_PER_FRET
        if (checking == note && abs(fromOpen) < abs(fromNote) && abs(fromOpen) <= LARGEST_CENTS) {
            val answer = if (abs(fromOpen) <= IN_TUNE_CENTS) StringTuning.OPEN_STRING_IS_FINE else tooLowOrHigh(fromOpen)
            return onceSteady(answer)
        }
        return when {
            note.fret == 0 && isOff(fromNote, isLowestString = note.stringIndex == 0) -> onceSteady(tooLowOrHigh(fromNote))
            note.fret > 0 && note != cleared && isOff(fromNote, isLowestString = false) -> onceSteady(StringTuning.CHECK_OPEN_STRING)
            else -> StringTuning.FINE
        }.also { if (it == StringTuning.CHECK_OPEN_STRING) checking = note }
    }

    /**
     * @param cents How far the note is from where it should be. Type: Double
     * @param isLowestString Whether nothing on the bass sounds lower. Type: Boolean
     * @return True if no fret explains it. Type: Boolean
     */
    private fun isOff(cents: Double, isLowestString: Boolean): Boolean =
        abs(cents) > IN_TUNE_CENTS && (abs(cents) < CENTS_PER_FRET - IN_TUNE_CENTS || isLowestString && cents < 0 && cents > -LARGEST_CENTS)

    /**
     * @param cents How far the open string is off. Type: Double
     * @return Which way. Type: StringTuning
     */
    private fun tooLowOrHigh(cents: Double): StringTuning = if (cents < 0) StringTuning.TOO_LOW else StringTuning.TOO_HIGH

    /**
     * @param answer What to say. Type: StringTuning
     * @return It once the pitch has settled, so that a pluck's first moment says nothing. Type: StringTuning
     */
    private fun onceSteady(answer: StringTuning): StringTuning {
        val isSteady = recentPitches.size == STEADY_READINGS && recentPitches.all { abs(centsBetween(recentPitches.first(), it)) <= STEADY_CENTS }
        if (!isSteady) return StringTuning.WAIT
        if (answer == StringTuning.OPEN_STRING_IS_FINE) cleared = checking
        hasAnswered = answer != StringTuning.CHECK_OPEN_STRING
        return answer
    }

    private companion object {
        const val STEADY_READINGS = 4
        const val STEADY_CENTS = 25.0
        const val IN_TUNE_CENTS = 30.0
        const val CENTS_PER_FRET = 100.0
        const val LARGEST_CENTS = 250.0
    }
}
