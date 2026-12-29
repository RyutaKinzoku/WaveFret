package com.example.wavefret.practice

import com.example.wavefret.common.audio.CaptureClock
import com.example.wavefret.common.audio.ChordDetector
import com.example.wavefret.common.audio.NotePluckDetector
import com.example.wavefret.common.audio.PcmAudioSource
import com.example.wavefret.common.audio.PitchDetector
import com.example.wavefret.common.audio.RingingNoteRemover
import com.example.wavefret.common.audio.SignalGate
import com.example.wavefret.common.audio.TargetedPitchDetector
import com.example.wavefret.common.music.BassTuning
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

    private val chordDetector = ChordDetector(ringingNoteRemover)

    /** Pitches of the last note or chord that counted, the lowest as it was heard; they may still be ringing. */
    private var lastPlayedHz: List<Double> = emptyList()

    /** What each string was last played at: it rings on until it is played again. */
    private val ringingHzByString = mutableMapOf<Int, Double>()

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
            val progressBefore = practiceSession.currentProgress()
            val heardHz = detectPitchOrNull(audioBuffer, practiceSession)
            practiceSession.onPitchDetected(heardHz, recordedAtNanos / NANOS_PER_MILLI).also {
                if (it.hitCount != progressBefore.hitCount) {
                    notePluckDetector.onNoteCounted()
                    val exercise = practiceSession.exercise
                    val played = exercise.notes[progressBefore.currentNoteIndex]
                    lastPlayedHz = listOfNotNull(heardHz) + played.chordHz(exercise.tuning)
                    for (tone in played.allTones) ringingHzByString[tone.stringIndex] = tone.expectedFrequencyHz(exercise.tuning)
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
        val hzBefore = notes.getOrNull(noteIndex - 1)?.expectedFrequencyHz(practiceSession.exercise.tuning)
        return notePluckDetector.startsPluck(
            audioBuffer, audioSource.sampleRateHz, expectedFrequencyHz, isFrettedWhileRinging,
            isRepeated = hzBefore != null && abs(centsBetween(hzBefore, expectedFrequencyHz)) < SAME_NOTE_CENTS,
            lowerHz = hzBefore?.takeIf { ChordDetector.isOvertone(expectedFrequencyHz, it) }
        )
    }

    /**
     * @param audioBuffer One buffer of normalized audio samples. Type: FloatArray
     * @param practiceSession Session whose expected note to listen for. Type: PracticeSession
     * @return The detected pitch in Hz, or null for silence or no clear pitch. Type: Double?
     */
    private fun detectPitchOrNull(audioBuffer: FloatArray, practiceSession: PracticeSession): Double? {
        if (!signalGate.hasSignal(audioBuffer)) return null
        val expectedFrequencyHz = practiceSession.expectedFrequencyHz()
        val expectedNote = practiceSession.exercise.notes.getOrNull(practiceSession.currentProgress().currentNoteIndex)
        if (expectedNote?.isChord == true) return chordPitchOrNull(audioBuffer, expectedNote, practiceSession.exercise.tuning)
        if (targetedPitchDetector != null && expectedFrequencyHz != null) {
            val sampleRateHz = audioSource.sampleRateHz
            // Of a chord, a note that holds the expected one among its overtones would take it out as well
            val ringingHz = if (lastPlayedHz.size > 1) lastPlayedHz.filterNot { ChordDetector.isOvertone(expectedFrequencyHz, it) } else lastPlayedHz
            val withoutRinging = ringingHz.takeIf { it.isNotEmpty() }?.let { ringingNoteRemover.without(audioBuffer, sampleRateHz, it) }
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

    /**
     * @param audioBuffer One buffer of normalized audio samples. Type: FloatArray
     * @param chord The chord expected. Type: TabNote
     * @param tuning Tuning it is played in. Type: BassTuning
     * @return The lowest pitch if the whole chord sounds, another pitch if that is heard instead, or null. Type: Double?
     */
    private fun chordPitchOrNull(audioBuffer: FloatArray, chord: TabNote, tuning: BassTuning): Double? {
        val lowestHz = chord.expectedFrequencyHz(tuning)
        val stillRingingHz = ringingHzByString.filterKeys { string -> chord.allTones.none { it.stringIndex == string } }.values.toList()
        if (chordDetector.hears(audioBuffer, audioSource.sampleRateHz, listOf(lowestHz) + chord.chordHz(tuning), stillRingingHz)) return lowestHz
        // Its lowest note alone is not the chord yet
        return pitchDetector.detectPitch(audioBuffer, audioSource.sampleRateHz)?.takeIf { abs(centsBetween(lowestHz, it)) > SAME_NOTE_CENTS }
    }

    private companion object {
        const val SAME_NOTE_CENTS = 60.0
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
