package com.example.wavefret.practice

import com.example.wavefret.common.audio.CaptureClock
import com.example.wavefret.common.audio.NotePluckDetector
import com.example.wavefret.common.audio.PcmAudioSource
import com.example.wavefret.common.audio.PitchDetector
import com.example.wavefret.common.audio.RingingNoteRemover
import com.example.wavefret.common.audio.SignalGate
import com.example.wavefret.common.audio.TargetedPitchDetector
import com.example.wavefret.common.music.centsBetween
import com.example.wavefret.common.time.Clock
import kotlin.math.abs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Orchestrates the live practice pipeline: gates out silence, listens for
 * the note the session expects (which hears soft playing), otherwise
 * detects whatever pitch is there (for "wrong note" feedback), timestamps
 * the reading and feeds it to the session, which decides whether the
 * expected note was played.
 *
 * @param audioSource Where live audio buffers come from. Type: PcmAudioSource
 * @param samplesBetweenBuffers New samples in each buffer; the rest overlaps the one before. Type: Int
 * @param signalGate Filters out buffers with no meaningful signal. Type: SignalGate
 * @param pitchDetector Estimates the fundamental frequency of a buffer. Type: PitchDetector
 * @param clock Monotonic time source used to timestamp each buffer. Type: Clock
 * @param targetedPitchDetector Listens specifically for the expected note, or null to skip. Type: TargetedPitchDetector?
 * @param notePluckDetector Tells the session when the expected note is plucked. Type: NotePluckDetector
 */
class PracticeController(
    private val audioSource: PcmAudioSource,
    private val samplesBetweenBuffers: Int,
    private val signalGate: SignalGate,
    private val pitchDetector: PitchDetector,
    private val clock: Clock,
    private val targetedPitchDetector: TargetedPitchDetector? = null,
    private val notePluckDetector: NotePluckDetector = NotePluckDetector()
) {

    private val ringingNoteRemover = RingingNoteRemover()

    /** Pitch of the last note that counted, as it was heard; it may still be ringing. */
    private var lastPlayedHz: Double? = null

    /**
     * @param practiceSession Session that judges each reading. Type: PracticeSession
     * @return A stream with the session's progress after every buffer. Type: Flow<PracticeProgress>
     */
    fun progressStream(practiceSession: PracticeSession): Flow<PracticeProgress> {
        val captureClock = CaptureClock(audioSource.sampleRateHz)
        return audioSource.audioBufferStream().map { audioBuffer ->
            // Taken before the work of listening, and corrected for a phone that was busy
            val recordedAtNanos = captureClock.onSamples(samplesBetweenBuffers, clock.currentTimeMillis() * NANOS_PER_MILLI)
            if (startsPluckOfExpectedNote(audioBuffer, practiceSession)) practiceSession.onAttack()
            val hitsBefore = practiceSession.currentProgress().hitCount
            val heardHz = detectPitchOrNull(audioBuffer, practiceSession)
            practiceSession.onPitchDetected(heardHz, recordedAtNanos / NANOS_PER_MILLI).also {
                if (it.hitCount != hitsBefore) {
                    notePluckDetector.onNoteCounted()
                    lastPlayedHz = heardHz
                }
            }
        }
    }

    /**
     * @param audioBuffer One buffer of normalized audio samples. Type: FloatArray
     * @param practiceSession Session whose expected note to listen for. Type: PracticeSession
     * @return True if a new pluck of that note starts in this buffer. Type: Boolean
     */
    private fun startsPluckOfExpectedNote(audioBuffer: FloatArray, practiceSession: PracticeSession): Boolean {
        val expectedFrequencyHz = practiceSession.expectedFrequencyHz() ?: return false
        val notes = practiceSession.exercise.notes
        val noteIndex = practiceSession.currentProgress().currentNoteIndex
        val isFrettedWhileRinging = noteIndex > 0 && notes[noteIndex - 1].let {
            it.stringIndex == notes[noteIndex].stringIndex && it.fret != notes[noteIndex].fret
        }
        return notePluckDetector.startsPluck(audioBuffer, audioSource.sampleRateHz, expectedFrequencyHz, isFrettedWhileRinging)
    }

    /**
     * @param audioBuffer One buffer of normalized audio samples. Type: FloatArray
     * @param practiceSession Session whose expected note to listen for. Type: PracticeSession
     * @return The detected pitch in Hz, or null for silence or no clear pitch. Type: Double?
     */
    private fun detectPitchOrNull(audioBuffer: FloatArray, practiceSession: PracticeSession): Double? {
        if (!signalGate.hasSignal(audioBuffer)) return null
        val expectedFrequencyHz = practiceSession.expectedFrequencyHz()
        if (targetedPitchDetector != null && expectedFrequencyHz != null) {
            val sampleRateHz = audioSource.sampleRateHz
            val withoutRinging = lastPlayedHz?.let { ringingHz -> ringingNoteRemover.without(audioBuffer, sampleRateHz, ringingHz) }
            // A ringing string can hide the note or bend its pitch, so the reading nearest to it is the clean one
            listOfNotNull(
                targetedPitchDetector.detectNear(audioBuffer, sampleRateHz, expectedFrequencyHz),
                withoutRinging?.let { targetedPitchDetector.detectNear(it, sampleRateHz / 2, expectedFrequencyHz) }
            )
                .minByOrNull { abs(centsBetween(expectedFrequencyHz, it)) }
                ?.let { return it }
        }
        return pitchDetector.detectPitch(audioBuffer, audioSource.sampleRateHz)
    }

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
