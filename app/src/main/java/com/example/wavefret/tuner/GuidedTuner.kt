package com.example.wavefret.tuner

import com.example.wavefret.common.music.BassTuning
import kotlin.math.abs

/**
 * What the tuner screen shows after a reading.
 *
 * @property targetStringIndex String being tuned, or null when all are tuned. Type: Int?
 * @property isAutomatic True when strings are tuned lowest first, false when one was chosen. Type: Boolean
 * @property tunedStringIndices Strings marked tuned. Type: Set<Int>
 * @property needleCents Needle position in cents, or null to rest it. Type: Double?
 * @property status Flat / in tune / sharp, or null when nothing is heard. Type: TuningStatus?
 * @property justTunedStringIndex The string confirmed in tune by this reading (play the chime), or null. Type: Int?
 * @property isAllTuned True once every string is tuned. Type: Boolean
 * @property soundsLikeStringIndex Another string that seems to be sounding instead, or null. Type: Int?
 */
data class GuidedTunerState(
    val targetStringIndex: Int?,
    val isAutomatic: Boolean,
    val tunedStringIndices: Set<Int>,
    val needleCents: Double?,
    val status: TuningStatus?,
    val justTunedStringIndex: Int?,
    val isAllTuned: Boolean,
    val soundsLikeStringIndex: Int?
)

/**
 * The tuner's brain: measures each reading against the string being tuned
 * (chosen by the player, or lowest untuned first), moves the needle
 * smoothly in real time, and when the string has stayed in tune for a
 * moment marks it tuned, reports it once (for the chime) and moves on,
 * ignoring the string's ringing for a moment so it isn't measured against
 * the next string.
 *
 * @property tuning Instrument tuning. Type: BassTuning
 * @property targetedTuningEvaluator Measures readings against one string. Type: TargetedTuningEvaluator
 * @property needleSmoother Smooths the needle. Type: NeedleSmoother
 * @property inTuneHoldDetector Confirms a string is in tune. Type: InTuneHoldDetector
 * @property afterTuneQuietMillis How long readings are ignored after a string is confirmed. Type: Long
 * @property passCents How close a string that hasn't sounded clearly out may be to pass, in cents. Type: Double
 */
class GuidedTuner(
    private val tuning: BassTuning,
    private val targetedTuningEvaluator: TargetedTuningEvaluator = TargetedTuningEvaluator(),
    private val needleSmoother: NeedleSmoother = NeedleSmoother(),
    private val inTuneHoldDetector: InTuneHoldDetector = InTuneHoldDetector(),
    private val afterTuneQuietMillis: Long = DEFAULT_AFTER_TUNE_QUIET_MILLIS,
    private val passCents: Double = InTuneHoldDetector.DEFAULT_TOLERANCE_CENTS
) {

    private val tuningSession = TuningSession(tuning.strings.size)
    private var needleCents: Double? = null
    private var soundsLikeStringIndex: Int? = null
    private var quietUntilMillis = Long.MIN_VALUE

    /** How close the current string must be; once it has been clearly out, it is tuned properly. */
    private var toleranceCents = passCents
    private var outSinceMillis: Long? = null

    /**
     * @param frequencyHz Latest pitch reading, or null for silence. Type: Double?
     * @param timeMillis When it was taken. Type: Long
     * @return What to show. Type: GuidedTunerState
     */
    fun onReading(frequencyHz: Double?, timeMillis: Long): GuidedTunerState {
        val targetIndex = tuningSession.targetStringIndex ?: return currentState()
        if (timeMillis < quietUntilMillis) return currentState()
        val rawCents = frequencyHz?.let { targetedTuningEvaluator.centsFrom(tuning.strings[targetIndex], it) }
        needleCents = needleSmoother.onReading(rawCents, timeMillis)
        if (needleCents == null) soundsLikeStringIndex = null
        else if (rawCents != null) soundsLikeStringIndex = targetedTuningEvaluator.otherStringHeard(tuning.strings, targetIndex, frequencyHz)
        noticeIfOut(timeMillis)
        // The needle stays up for a moment after the last reading; that moment is not the string being in tune
        val heardCents = if (rawCents == null) null else needleCents
        if (!inTuneHoldDetector.onReading(heardCents, timeMillis, toleranceCents)) return currentState()

        tuningSession.markTuned(targetIndex)
        quietUntilMillis = timeMillis + afterTuneQuietMillis
        val tunedState = currentState().copy(justTunedStringIndex = targetIndex)
        startNewString()
        return tunedState
    }

    /**
     * @param stringIndex String the player tapped. Type: Int
     * @return Unit
     */
    fun select(stringIndex: Int) {
        tuningSession.select(stringIndex)
        startNewString()
    }

    /**
     * @param stringIndex String to mark out of tune. Type: Int
     * @return Unit
     */
    fun unmark(stringIndex: Int) {
        tuningSession.unmark(stringIndex)
        startNewString()
    }

    /**
     * @return Unit
     */
    fun resetAll() {
        tuningSession.resetAll()
        startNewString()
    }

    /** @return What to show now, without a new reading. Type: GuidedTunerState */
    fun currentState(): GuidedTunerState = GuidedTunerState(
        targetStringIndex = tuningSession.targetStringIndex,
        isAutomatic = tuningSession.isAutomatic,
        tunedStringIndices = tuningSession.tunedStringIndices,
        needleCents = needleCents,
        status = needleCents?.let(::statusFor),
        justTunedStringIndex = null,
        isAllTuned = tuningSession.isAllTuned,
        soundsLikeStringIndex = soundsLikeStringIndex
    )

    /**
     * @return Unit
     */
    private fun startNewString() {
        needleSmoother.reset()
        inTuneHoldDetector.reset()
        needleCents = null
        soundsLikeStringIndex = null
        toleranceCents = passCents
        outSinceMillis = null
    }

    /**
     * A pluck starts a little sharp, so only a string that stays out counts;
     * something further away is another string, still ringing or plucked by mistake.
     *
     * @param timeMillis Time of the latest reading. Type: Long
     * @return Unit
     */
    private fun noticeIfOut(timeMillis: Long) {
        val cents = needleCents
        if (cents == null || abs(cents) <= passCents || abs(cents) > ANOTHER_STRING_CENTS) outSinceMillis = null
        else if (timeMillis - (outSinceMillis ?: timeMillis.also { outSinceMillis = it }) >= CLEARLY_OUT_MILLIS) {
            toleranceCents = InTuneHoldDetector.DEFAULT_TOLERANCE_CENTS
        }
    }

    /**
     * @param cents Needle position. Type: Double
     * @return Whether that is flat, in tune or sharp. Type: TuningStatus
     */
    private fun statusFor(cents: Double): TuningStatus = when {
        abs(cents) <= toleranceCents -> TuningStatus.IN_TUNE
        cents < 0 -> TuningStatus.FLAT
        else -> TuningStatus.SHARP
    }

    private companion object {
        const val DEFAULT_AFTER_TUNE_QUIET_MILLIS = 1_000L
        const val CLEARLY_OUT_MILLIS = 500L
        const val ANOTHER_STRING_CENTS = 150.0
    }
}
