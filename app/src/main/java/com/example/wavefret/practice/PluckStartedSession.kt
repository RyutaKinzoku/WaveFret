package com.example.wavefret.practice

import com.example.wavefret.common.music.NoteMapper

/**
 * A run started by plucking the open E, for a riff whose first note is an E
 * too: the string still ringing from the start must not count as that note.
 * It ignores the first moments, when a ringing string looks like a new
 * pluck, and then waits for a real one.
 *
 * @property session The run itself. Type: PracticeSession
 * @param hitConfirmer The one the run uses. Type: HitConfirmer
 */
class PluckStartedSession private constructor(private val session: PracticeSession, hitConfirmer: HitConfirmer) : PracticeSession by session {

    private var readings = 0

    init {
        hitConfirmer.requireFreshAttack()
    }

    /** @return Unit */
    override fun onAttack() {
        if (readings >= READINGS_IGNORED) session.onAttack()
    }

    /**
     * @param frequencyHz Pitch heard, or null for none. Type: Double?
     * @param timestampMillis When, on the run's clock. Type: Long
     * @return Progress after this reading. Type: PracticeProgress
     */
    override fun onPitchDetected(frequencyHz: Double?, timestampMillis: Long): PracticeProgress =
        session.onPitchDetected(frequencyHz.takeIf { ++readings > READINGS_IGNORED }, timestampMillis)

    companion object {
        /** About a fifth of a second. */
        private const val READINGS_IGNORED = 4
        private val OPEN_E_AND_ITS_OCTAVE = setOf(28, 40)

        /**
         * @param session A new run. Type: PracticeSession
         * @param hitConfirmer The one the run uses. Type: HitConfirmer
         * @return The run, guarded if its first note is an E the ringing string could be taken for. Type: PracticeSession
         */
        fun guard(session: PracticeSession, hitConfirmer: HitConfirmer): PracticeSession {
            val firstNoteHz = session.exercise.notes.first().expectedFrequencyHz(session.exercise.tuning)
            return if (NoteMapper.midiNumberOf(firstNoteHz) in OPEN_E_AND_ITS_OCTAVE) PluckStartedSession(session, hitConfirmer) else session
        }
    }
}
