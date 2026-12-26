package com.example.wavefret.practice

import com.example.wavefret.common.time.BeatClock
import kotlin.math.ceil
import kotlin.math.roundToLong

/**
 * Tempo mode: after a count-in, each note is due on its beat: one note per
 * beat, or on the lesson's written rhythm, where rests leave beats with no
 * note to play. Each note can be hit within half a beat either side of its
 * beat (less when notes are closer together); once that window closes the
 * note is scored as a miss and the next one becomes current.
 *
 * Pitch detection needs ~50-90 ms windows on low notes, so this judges
 * "on the beat" at beat-window resolution, not millisecond timing.
 *
 * @property exercise The exercise being practiced. Type: Exercise
 * @param noteMatcher Decides whether a pitch is the expected note. Type: NoteMatcher
 * @param hitConfirmer Turns matching readings into discrete hits. Type: HitConfirmer
 * @property countInBeats Metronome beats before the first note is due. Type: Int
 * @property latencyMillis How long after a note is played with the click its reading arrives: the time
 *   it takes to hear a pluck plus the phone's own delay. Taken off before anything is judged. Type: Long
 */
class TempoModePracticeSession(
    override val exercise: Exercise,
    noteMatcher: NoteMatcher,
    hitConfirmer: HitConfirmer,
    val countInBeats: Int = DEFAULT_COUNT_IN_BEATS,
    private val latencyMillis: Long = DETECTION_LATENCY_MILLIS
) : PracticeSession {

    private val expectedNoteJudge = ExpectedNoteJudge(exercise, noteMatcher, hitConfirmer)
    private val lessonTimeline = LessonTimeline(exercise)
    private var playheadBeat = -countInBeats.toDouble()

    /** The beat the player was at when they played what was just heard. */
    private var judgedBeat = playheadBeat
    private var beatClock: BeatClock? = null
    private var currentNoteIndex = 0
    private var hitCount = 0
    private val missedNoteIndices = mutableSetOf<Int>()
    private val hitOffsetsMillis = mutableMapOf<Int, Long>()
    private var matchRunStartMillis: Long? = null
    private var lastReading = PitchReading.SILENT
    private var playheadPosition = lessonTimeline.notePositionAtBeat(-countInBeats.toDouble())

    /** True once [start] has been called since creation or the last restart. Type: Boolean */
    val isStarted: Boolean get() = beatClock != null

    /**
     * Starts the count-in; the first note is due countInBeats beats later.
     *
     * @param startTimeMillis Monotonic time of the first count-in beat. Type: Long
     * @return The clock the metronome should follow. Type: BeatClock
     */
    fun start(startTimeMillis: Long): BeatClock {
        return BeatClock(exercise.tempoBpm, startTimeMillis).also { beatClock = it }
    }

    /**
     * @param frequencyHz Pitch detected in the latest buffer, or null for none. Type: Double?
     * @param timestampMillis Monotonic time the buffer was captured at. Type: Long
     * @return Progress after taking this reading into account. Type: PracticeProgress
     */
    override fun onPitchDetected(frequencyHz: Double?, timestampMillis: Long): PracticeProgress {
        val activeBeatClock = beatClock ?: return currentProgress()
        playheadBeat = activeBeatClock.beatPositionAt(timestampMillis) - countInBeats
        playheadPosition = lessonTimeline.notePositionAtBeat(playheadBeat)
        val playedAtMillis = timestampMillis - latencyMillis
        judgedBeat = activeBeatClock.beatPositionAt(playedAtMillis) - countInBeats
        missNotesWhoseWindowClosed()
        if (currentNoteIndex >= exercise.noteCount) return currentProgress()

        lastReading = expectedNoteJudge.classify(currentNoteIndex, frequencyHz)
        matchRunStartMillis = if (lastReading == PitchReading.MATCHING) matchRunStartMillis ?: playedAtMillis else null
        val isInsideHitWindow = judgedBeat >= hitWindowOpensAt(currentNoteIndex)
        if (isInsideHitWindow && expectedNoteJudge.confirmsHit(lastReading)) {
            hitOffsetsMillis[currentNoteIndex] = offsetFromBeatMillis(activeBeatClock, matchRunStartMillis ?: playedAtMillis)
            hitCount++
            advancePastCurrentNote()
        }
        return currentProgress()
    }

    /**
     * @return Unit
     */
    override fun onAttack() {
        matchRunStartMillis = null
        expectedNoteJudge.onAttack()
    }

    /** @return Progress without consuming a new reading. Type: PracticeProgress */
    override fun currentProgress(): PracticeProgress = PracticeProgress(
        currentNoteIndex = currentNoteIndex,
        noteCount = exercise.noteCount,
        hitCount = hitCount,
        missCount = missedNoteIndices.size,
        lastReading = lastReading,
        playheadPosition = playheadPosition,
        missedNoteIndices = missedNoteIndices.toSet(),
        hitOffsetsMillis = hitOffsetsMillis.toMap(),
        beatsUntilStart = ceil(-playheadBeat).toInt().coerceAtLeast(0)
    )

    /** @return Progress after going back to the start; [start] must be called again. Type: PracticeProgress */
    override fun restart(): PracticeProgress {
        beatClock = null
        currentNoteIndex = 0
        hitCount = 0
        missedNoteIndices.clear()
        hitOffsetsMillis.clear()
        matchRunStartMillis = null
        lastReading = PitchReading.SILENT
        playheadBeat = -countInBeats.toDouble()
        playheadPosition = lessonTimeline.notePositionAtBeat(playheadBeat)
        expectedNoteJudge.reset()
        return currentProgress()
    }

    /**
     * Scores as missed every note whose hit window had closed when the latest sound was played.
     *
     * @return Unit
     */
    private fun missNotesWhoseWindowClosed() {
        while (currentNoteIndex < exercise.noteCount && judgedBeat > hitWindowClosesAt(currentNoteIndex)) {
            missedNoteIndices.add(currentNoteIndex)
            advancePastCurrentNote()
        }
    }

    /**
     * @param beatClock The run's clock. Type: BeatClock
     * @param playedAtMillis When the note was played. Type: Long
     * @return How far after the current note's beat it was played, in ms; negative when early. Type: Long
     */
    private fun offsetFromBeatMillis(beatClock: BeatClock, playedAtMillis: Long): Long {
        val beatsAfterNote = beatClock.beatPositionAt(playedAtMillis) - countInBeats - lessonTimeline.noteStartBeat(currentNoteIndex)
        return (beatsAfterNote * beatClock.beatDurationMillis).roundToLong()
    }

    /**
     * @param noteIndex A note of the lesson. Type: Int
     * @return Beat from which it counts as a hit: half a beat early, or half way from the previous note if closer. Type: Double
     */
    private fun hitWindowOpensAt(noteIndex: Int): Double {
        val startBeat = lessonTimeline.noteStartBeat(noteIndex)
        val beatsSincePrevious = if (noteIndex == 0) 1.0 else startBeat - lessonTimeline.noteStartBeat(noteIndex - 1)
        return startBeat - HIT_WINDOW_HALF_WIDTH_BEATS * minOf(1.0, beatsSincePrevious)
    }

    /**
     * @param noteIndex A note of the lesson. Type: Int
     * @return Beat after which it is missed: half a beat late, or half way to the next note if closer. Type: Double
     */
    private fun hitWindowClosesAt(noteIndex: Int): Double {
        val startBeat = lessonTimeline.noteStartBeat(noteIndex)
        val beatsToNext = if (noteIndex == exercise.noteCount - 1) 1.0 else lessonTimeline.noteStartBeat(noteIndex + 1) - startBeat
        return startBeat + HIT_WINDOW_HALF_WIDTH_BEATS * minOf(1.0, beatsToNext)
    }

    /**
     * @return Unit
     */
    private fun advancePastCurrentNote() {
        matchRunStartMillis = null
        expectedNoteJudge.onAdvancedPast(currentNoteIndex)
        currentNoteIndex++
    }

    companion object {
        /** One bar. Type: Int */
        const val DEFAULT_COUNT_IN_BEATS = 4
        private const val HIT_WINDOW_HALF_WIDTH_BEATS = 0.5

        /** From a pluck to the end of the first window it is heard in, measured on synthesized strings. Type: Long */
        const val DETECTION_LATENCY_MILLIS = 60L
    }
}
