package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** At 60 BPM with a one-beat count-in started at t=0, note i is due at (i + 1) seconds. */
class TempoModePracticeSessionTest {

    private val openA = TabNote(stringIndex = 1, fret = 0)
    private val openD = TabNote(stringIndex = 2, fret = 0)
    private val openAHz = 55.0
    private val openDHz = 73.42

    private fun startedSessionFor(vararg notes: TabNote): TempoModePracticeSession {
        val exercise = Exercise("Test", BassTunings.STANDARD, tempoBpm = 60, notes = notes.toList())
        val session = TempoModePracticeSession(
            exercise = exercise,
            noteMatcher = NoteMatcher(),
            hitConfirmer = HitConfirmer(requiredConsecutiveMatches = 1),
            countInBeats = 1
        )
        session.start(startTimeMillis = 0)
        return session
    }

    @Test
    fun readingsBeforeStartAreIgnored() {
        val exercise = Exercise("Test", BassTunings.STANDARD, tempoBpm = 60, notes = listOf(openA))
        val session = TempoModePracticeSession(exercise, NoteMatcher(), HitConfirmer(1), countInBeats = 1)

        val progress = session.onPitchDetected(openAHz, timestampMillis = 1_000)

        assertEquals(0, progress.hitCount)
        assertEquals(false, session.isStarted)
    }

    @Test
    fun correctNoteOnItsBeatIsAHit() {
        val session = startedSessionFor(openA, openD)

        val progress = session.onPitchDetected(openAHz, timestampMillis = 1_000)

        assertEquals(1, progress.hitCount)
        assertEquals(1, progress.currentNoteIndex)
    }

    @Test
    fun correctNoteSlightlyEarlyIsStillAHit() {
        val session = startedSessionFor(openA, openD)

        val progress = session.onPitchDetected(openAHz, timestampMillis = 700)

        assertEquals(1, progress.hitCount)
    }

    @Test
    fun correctNoteFarTooEarlyIsNotAHit() {
        val session = startedSessionFor(openA, openD)

        val progress = session.onPitchDetected(openAHz, timestampMillis = 200)

        assertEquals(0, progress.hitCount)
        assertEquals(0, progress.currentNoteIndex)
    }

    @Test
    fun noteNotPlayedBeforeItsWindowClosesIsAMiss() {
        val session = startedSessionFor(openA, openD)

        val progress = session.onPitchDetected(null, timestampMillis = 1_600)

        assertEquals(1, progress.missCount)
        assertEquals(1, progress.currentNoteIndex)
    }

    @Test
    fun longSilenceMissesEveryPassedNote() {
        val session = startedSessionFor(openA, openD)

        val progress = session.onPitchDetected(null, timestampMillis = 5_000)

        assertEquals(2, progress.missCount)
        assertTrue(progress.isComplete)
    }

    @Test
    fun legatoMoveToTheNextNoteOnItsBeatIsAHit() {
        val session = startedSessionFor(openA, openD)

        session.onPitchDetected(openAHz, timestampMillis = 1_000)
        val progress = session.onPitchDetected(openDHz, timestampMillis = 2_000)

        assertEquals(2, progress.hitCount)
        assertTrue(progress.isComplete)
    }

    @Test
    fun aStringStillRingingFromTwoNotesAgoIsNotAHit() {
        val session = startedSessionFor(openA, openD, openA)
        session.onPitchDetected(openAHz, timestampMillis = 1_000)
        session.onPitchDetected(openDHz, timestampMillis = 2_000)

        assertEquals(2, session.onPitchDetected(openAHz, timestampMillis = 3_000).hitCount)
    }

    @Test
    fun playheadFollowsTheBeatAfterTheCountIn() {
        val session = startedSessionFor(openA, openD)

        val progress = session.onPitchDetected(null, timestampMillis = 1_500)

        assertEquals(0.5, progress.playheadPosition, 1e-9)
    }

    @Test
    fun restartClearsScoreAndRequiresANewStart() {
        val session = startedSessionFor(openA, openD)
        session.onPitchDetected(openAHz, timestampMillis = 1_000)

        val progress = session.restart()

        assertEquals(0, progress.hitCount)
        assertEquals(false, session.isStarted)
    }

    @Test
    fun missedNotesAreRecordedByIndex() {
        val session = startedSessionFor(openA, openD)

        session.onPitchDetected(null, timestampMillis = 1_600)
        val progress = session.onPitchDetected(openDHz, timestampMillis = 2_000)

        assertEquals(setOf(0), progress.missedNoteIndices)
    }

    @Test
    fun expectsTheNoteWhoseBeatIsCurrent() {
        val session = startedSessionFor(openA, openD)
        session.onPitchDetected(null, timestampMillis = 1_600)

        assertEquals(openDHz, session.expectedFrequencyHz()!!, 0.01)
    }

    /** A, then a two-beat rest, then D: at 60 BPM after a one-beat count-in, A is due at 1 s and D at 4 s. */
    private fun startedSessionWithARest(): TempoModePracticeSession {
        val exercise = Exercise(
            "Groove", BassTunings.STANDARD, tempoBpm = 60, notes = listOf(openA, openD),
            rhythm = LessonRhythm(noteBeats = listOf(1.0, 1.0), restBeatsBefore = listOf(0.0, 2.0))
        )
        return TempoModePracticeSession(exercise, NoteMatcher(), HitConfirmer(requiredConsecutiveMatches = 1), countInBeats = 1)
            .also { it.start(startTimeMillis = 0) }
    }

    @Test
    fun aNoteAfterARestIsDueWhenTheRestEnds() {
        val session = startedSessionWithARest()
        session.onPitchDetected(openAHz, timestampMillis = 1_000)

        val duringTheRest = session.onPitchDetected(openDHz, timestampMillis = 2_000)
        val afterTheRest = session.onPitchDetected(openDHz, timestampMillis = 4_000)

        assertEquals(1, duringTheRest.hitCount)
        assertEquals(0, duringTheRest.missCount)
        assertEquals(2, afterTheRest.hitCount)
    }

    @Test
    fun theStaffScrollsThroughARestWhileItsBeatsPass() {
        val session = startedSessionWithARest()
        session.onPitchDetected(openAHz, timestampMillis = 1_000)

        val progress = session.onPitchDetected(null, timestampMillis = 2_500)

        assertEquals(0.5, progress.playheadPosition, 1e-9)
    }

    /** At 60 BPM after a one-beat count-in started at 0, beat b is due at (b + 1) seconds; no detection delay. */
    private fun timedSession(vararg notes: TabNote, rhythm: LessonRhythm? = null, requiredMatches: Int = 1, latencyMillis: Long = 0) =
        TempoModePracticeSession(
            Exercise("Timing", BassTunings.STANDARD, tempoBpm = 60, notes = notes.toList(), rhythm = rhythm),
            NoteMatcher(),
            HitConfirmer(requiredConsecutiveMatches = requiredMatches),
            countInBeats = 1,
            latencyMillis = latencyMillis
        ).also { it.start(startTimeMillis = 0) }

    @Test
    fun aNotePlayedJustBeforeItsBeatIsAHitAFewMillisecondsEarly() {
        val progress = timedSession(openA, openD).onPitchDetected(openAHz, timestampMillis = 960)

        assertEquals(mapOf(0 to -40L), progress.hitOffsetsMillis)
    }

    @Test
    fun aNotePlayedAfterItsBeatIsLate() {
        val progress = timedSession(openA, openD).onPitchDetected(openAHz, timestampMillis = 1_150)

        assertEquals(mapOf(0 to 150L), progress.hitOffsetsMillis)
    }

    @Test
    fun timingIsMeasuredFromTheFirstMatchingReadingNotTheOneThatConfirmsIt() {
        val session = timedSession(openA, openD, requiredMatches = 2)
        session.onPitchDetected(openAHz, timestampMillis = 1_000)

        val progress = session.onPitchDetected(openAHz, timestampMillis = 1_046)

        assertEquals(mapOf(0 to 0L), progress.hitOffsetsMillis)
    }

    @Test
    fun theDetectionDelayIsTakenOffTheMeasuredTime() {
        val progress = timedSession(openA, openD, latencyMillis = 50).onPitchDetected(openAHz, timestampMillis = 1_050)

        assertEquals(mapOf(0 to 0L), progress.hitOffsetsMillis)
    }

    /** Half a beat from its beat is as far as a note may be; the phone's own delay must not eat into that. */
    @Test
    fun theDelayIsAlsoTakenOffBeforeANoteCountsAsMissed() {
        val session = timedSession(openA, openD, latencyMillis = 150)

        assertEquals(0, session.onPitchDetected(null, timestampMillis = 1_620).missCount)
        assertEquals(1, session.onPitchDetected(openAHz, timestampMillis = 1_640).hitCount)
        assertEquals(0, session.onPitchDetected(openDHz, timestampMillis = 1_645).missCount)
        assertEquals("too early for D, whose window opens at 1500 plus the delay", 1, session.currentProgress().hitCount)
    }

    @Test
    fun theTabKeepsToTheClicksWhateverTheDelay() {
        val progress = timedSession(openA, openD, latencyMillis = 150).onPitchDetected(null, timestampMillis = 1_500)

        assertEquals(0.5, progress.playheadPosition, 1e-9)
    }

    @Test
    fun aNoteOffTheBeatIsTimedAgainstItsWrittenRhythm() {
        val session = timedSession(openA, openD, rhythm = LessonRhythm(noteBeats = listOf(1.5, 1.0), restBeatsBefore = listOf(0.0, 1.0)))
        session.onPitchDetected(openAHz, timestampMillis = 1_000)

        val progress = session.onPitchDetected(openDHz, timestampMillis = 3_520)

        assertEquals(20L, progress.hitOffsetsMillis[1])
    }

    @Test
    fun aRepeatedNoteIsTimedFromItsNewPluckNotTheRingingStringBefore() {
        val session = timedSession(openA, openA)
        session.onPitchDetected(openAHz, timestampMillis = 1_000)
        session.onPitchDetected(openAHz, timestampMillis = 1_800)
        session.onAttack()

        val progress = session.onPitchDetected(openAHz, timestampMillis = 2_010)

        assertEquals(10L, progress.hitOffsetsMillis[1])
    }

    @Test
    fun theCountSaysHowManyBeatsAreLeft() {
        val exercise = Exercise("Test", BassTunings.STANDARD, tempoBpm = 60, notes = listOf(openA, openD))
        val session = TempoModePracticeSession(exercise, NoteMatcher(), HitConfirmer(1), countInBeats = 8)
        session.start(startTimeMillis = 0)

        val beatsLeft = listOf(0L, 100L, 1_100L, 7_500L, 8_000L, 8_400L).map { session.onPitchDetected(null, it).beatsUntilStart }

        assertEquals(listOf(8, 8, 7, 1, 0, 0), beatsLeft)
    }

    /** The numbers must change on the clicks the player hears, not when the first note happens to come. */
    @Test
    fun theCountFollowsTheClicksWhenTheRiffBeginsWithARest() {
        val rhythm = LessonRhythm(noteBeats = listOf(0.5), restBeatsBefore = listOf(0.5))
        val exercise = Exercise("Test", BassTunings.STANDARD, tempoBpm = 60, notes = listOf(openA), rhythm = rhythm)
        val session = TempoModePracticeSession(exercise, NoteMatcher(), HitConfirmer(1), countInBeats = 8)
        val beforeStarting = session.currentProgress().beatsUntilStart
        session.start(startTimeMillis = 0)

        val beatsLeft = listOf(0L, 900L, 1_100L, 7_900L, 8_000L).map { session.onPitchDetected(null, it).beatsUntilStart }

        assertEquals(8, beforeStarting)
        assertEquals(listOf(8, 8, 7, 1, 0), beatsLeft)
    }

    private val dead = TabNote(1, 0, notation = Notation(marks = setOf(NoteMark.DEAD)))

    @Test
    fun deadNotesAreNeitherHitNorMissed() {
        val session = startedSessionFor(dead, openA, dead, openD, dead)
        assertEquals(1, session.currentProgress().currentNoteIndex)

        session.onPitchDetected(openAHz, timestampMillis = 2_000)
        assertEquals(3, session.currentProgress().currentNoteIndex)
        val done = session.onPitchDetected(openDHz, timestampMillis = 4_000)

        assertTrue(done.isComplete)
        assertEquals(2, done.hitCount)
        assertEquals(0, done.missCount)
        assertEquals(100, PracticeDisplayFormatter().format(session.exercise, done).scorePercent)
        assertEquals(1, session.restart().currentNoteIndex)
    }

    @Test
    fun aSongOfDeadNotesEndsWithoutAPass() {
        val done = startedSessionFor(dead, dead).currentProgress()
        assertTrue(done.isComplete)
        assertEquals(0, PracticeDisplayFormatter().format(Exercise("Test", BassTunings.STANDARD, 60, listOf(dead, dead)), done).scorePercent)
    }

    @Test
    fun afterATempoChangeNotesAreDueAtTheNewSpeed() {
        val notes = List(8) { if (it == 4) openA.copy(notation = Notation(tempoBpm = 120)) else openA }
        val exercise = Exercise("Test", BassTunings.STANDARD, 60, notes, rhythm = LessonRhythm.oneBeatPerNote(8).copy(beatsPerBar = 4))
        val session = TempoModePracticeSession(exercise, NoteMatcher(), HitConfirmer(1), countInBeats = 4, latencyMillis = 0)
        session.start(startTimeMillis = 0)
        val dueMillis = listOf(4_000L, 5_000L, 6_000L, 7_000L, 8_000L, 8_500L, 9_000L, 9_500L)
        for (due in dueMillis) {
            session.onAttack()
            session.onPitchDetected(openAHz, due + 20)
        }
        val done = session.currentProgress()
        assertEquals(8, done.hitCount)
        assertEquals(setOf(20L), done.hitOffsetsMillis.values.toSet())
    }
}
