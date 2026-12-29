package com.example.wavefret.practice

/**
 * Shared judging logic for every practice mode: classifies each reading
 * against the note now expected and decides when it has been played, while
 * keeping a sustained note from counting for a repeat of the same pitch.
 *
 * @property exercise The exercise being judged. Type: Exercise
 * @property noteMatcher Decides whether a pitch is the expected note. Type: NoteMatcher
 * @property hitConfirmer Turns matching readings into discrete hits. Type: HitConfirmer
 */
class ExpectedNoteJudge(
    private val exercise: Exercise,
    private val noteMatcher: NoteMatcher,
    private val hitConfirmer: HitConfirmer
) {

    /**
     * @param noteIndex Index of the note now expected. Type: Int
     * @param detectedFrequencyHz Pitch heard, or null for none. Type: Double?
     * @return How the reading compares to that note. Type: PitchReading
     */
    fun classify(noteIndex: Int, detectedFrequencyHz: Double?): PitchReading = when {
        detectedFrequencyHz == null -> PitchReading.SILENT
        noteMatcher.matches(expectedFrequencyHzOf(noteIndex), detectedFrequencyHz) -> PitchReading.MATCHING
        else -> PitchReading.NOT_MATCHING
    }

    /**
     * @param pitchReading Classified reading for the expected note. Type: PitchReading
     * @return True when this reading completes a hit. Type: Boolean
     */
    fun confirmsHit(pitchReading: PitchReading): Boolean = hitConfirmer.onReading(pitchReading)

    /**
     * Prepares for the next note after leaving one (hit or missed). When an
     * earlier note had the same pitch or string, however long ago, it must be
     * plucked again: that string may still be ringing, and that doesn't count.
     * So must an open string that rings along with a lower note played before
     * it, without being touched. A note to slide to or hammer on is just a ringing string, so it needs no pluck.
     *
     * @param leftNoteIndex Index of the note just left behind. Type: Int
     * @return The next note to listen for, one past the last if there is none. Type: Int
     */
    fun onAdvancedPast(leftNoteIndex: Int): Int {
        val nextNoteIndex = nextJudged(leftNoteIndex + 1)
        if (nextNoteIndex >= exercise.noteCount) return nextNoteIndex
        hitConfirmer.reset()
        if (exercise.arrivalAt(nextNoteIndex) == null && mayRingUnplucked(nextNoteIndex)) hitConfirmer.requireFreshAttack()
        return nextNoteIndex
    }

    /**
     * A dead note has no pitch to hear, so nothing waits for it or misses it.
     *
     * @param fromIndex Where to look from. Type: Int
     * @return The first note from there on that can be heard, one past the last if there is none. Type: Int
     */
    fun nextJudged(fromIndex: Int): Int = (fromIndex until exercise.noteCount).firstOrNull { !exercise.notes[it].isDead } ?: exercise.noteCount

    /**
     * @param noteIndex A note. Type: Int
     * @return The last one before it that can be heard, or null. Type: Int?
     */
    fun previousJudged(noteIndex: Int): Int? = (noteIndex - 1 downTo 0).firstOrNull { !exercise.notes[it].isDead }

    /**
     * @param noteIndex Index of a note after the first. Type: Int
     * @return True if its pitch or its string was already played earlier in the exercise, or a chord was: its notes together can sound like a lower one; or if it is an open string that an earlier note sets ringing. Type: Boolean
     */
    private fun mayRingUnplucked(noteIndex: Int): Boolean = (0 until noteIndex).any { earlierIndex ->
        exercise.notes[earlierIndex].isChord ||
            exercise.notes[earlierIndex].stringIndex == exercise.notes[noteIndex].stringIndex ||
            noteMatcher.matches(expectedFrequencyHzOf(earlierIndex), expectedFrequencyHzOf(noteIndex)) ||
            (exercise.notes[noteIndex].fret == 0 && OVERTONES_THAT_RING.any { noteMatcher.matches(it * expectedFrequencyHzOf(earlierIndex), expectedFrequencyHzOf(noteIndex)) })
    }

    /**
     * A new pluck was heard.
     *
     * @return Unit
     */
    fun onAttack() = hitConfirmer.onAttack()

    /**
     * Forgets confirmation state, e.g. when an exercise restarts.
     *
     * @return Unit
     */
    fun reset() = hitConfirmer.reset()

    /**
     * @param noteIndex Index of a note in the exercise. Type: Int
     * @return The pitch the note should sound at, in Hz. Type: Double
     */
    private fun expectedFrequencyHzOf(noteIndex: Int): Double {
        return exercise.notes[noteIndex].expectedFrequencyHz(exercise.tuning)
    }

    private companion object {
        /** Overtones of a plucked string strong enough to set an open string at that pitch ringing. */
        val OVERTONES_THAT_RING = 2..4
    }
}
