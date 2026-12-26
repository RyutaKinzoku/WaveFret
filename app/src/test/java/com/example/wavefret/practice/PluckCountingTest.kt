package com.example.wavefret.practice

import com.example.wavefret.common.audio.AdaptiveSilenceGate
import com.example.wavefret.common.audio.DecimatingPitchDetector
import com.example.wavefret.common.audio.FakePcmAudioSource
import com.example.wavefret.common.audio.LowPassFilter
import com.example.wavefret.common.audio.LowPassFilteredPitchDetector
import com.example.wavefret.common.audio.PluckedStringSynthesizer
import com.example.wavefret.common.audio.SlidingWindowAudioSource
import com.example.wavefret.common.audio.TargetedPitchDetector
import com.example.wavefret.common.audio.YinPitchDetector
import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.common.time.Clock
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plays the built-in lessons, strings left ringing, through the pipeline the practice screen listens with. */
class PluckCountingTest {

    private class Pluck(val atSeconds: Double, val noteIndex: Int, val heldSeconds: Double, val loudness: Double = 1.0, val playedInstead: TabNote? = null)

    private val lessons = BuiltInExercises(TabTextParser(BassTunings.STANDARD)).all()
    private var centsOff = 0.0
    private var microphoneLowCutHz = 0.0
    private var clickDelayMillis = 0L

    /** How late the phone gets round to a reading. */
    private var stallMillis: (Int) -> Long = { 0L }
    private var lesson = lessons.first { it.title == "Habanera" }

    private fun recordingOf(plucks: List<Pluck>): List<FloatArray> {
        val random = Random(3)
        val sound = FloatArray(((plucks.maxOf { it.atSeconds } + 2.5) * SAMPLE_RATE).toInt()) { (random.nextGaussian() * 0.0005).toFloat() }
        plucks.forEachIndexed { stroke, pluck ->
            val hz = noteOf(pluck).expectedFrequencyHz(lesson.tuning) * 2.0.pow(centsOff / 1200)
            // Playing a string again ends the note it was still ringing with
            val nextOnString = plucks.drop(stroke + 1).firstOrNull { stringOf(it) == stringOf(pluck) }?.atSeconds ?: Double.MAX_VALUE
            val heldSeconds = minOf(pluck.heldSeconds, nextOnString - pluck.atSeconds, sound.size.toDouble() / SAMPLE_RATE - pluck.atSeconds)
            val note = PluckedStringSynthesizer().pluck(hz, (heldSeconds * SAMPLE_RATE).toInt(), SAMPLE_RATE, stroke)
            val start = (pluck.atSeconds * SAMPLE_RATE).toInt()
            for (index in note.indices) if (start + index < sound.size) sound[start + index] += (note[index] * 0.12 * pluck.loudness).toFloat()
        }
        if (microphoneLowCutHz > 0) repeat(2) { cutLows(sound) }
        return sound.toList().chunked(1024).filter { it.size == 1024 }.map { it.toFloatArray() }
    }

    /** Phone microphones hear little of a bass's lowest notes. */
    private fun cutLows(sound: FloatArray) {
        val keep = exp(-2 * PI * microphoneLowCutHz / SAMPLE_RATE).toFloat()
        var lastIn = 0f
        var lastOut = 0f
        for (index in sound.indices) {
            val current = sound[index]
            lastOut = keep * (lastOut + current - lastIn)
            lastIn = current
            sound[index] = lastOut
        }
    }

    private fun noteOf(pluck: Pluck) = pluck.playedInstead ?: lesson.notes[pluck.noteIndex]

    private fun stringOf(pluck: Pluck) = noteOf(pluck).stringIndex

    /** What the session knew after each reading. */
    private suspend fun play(plucks: List<Pluck>, isTempo: Boolean): List<PracticeProgress> {
        var reading = 0
        fun seconds() = (4096 + (reading - 1) * 2048) / SAMPLE_RATE.toDouble()
        val controller = PracticeController(
            audioSource = SlidingWindowAudioSource(FakePcmAudioSource(recordingOf(plucks), SAMPLE_RATE), 4096, 2048),
            samplesBetweenBuffers = 2048,
            signalGate = AdaptiveSilenceGate(),
            pitchDetector = LowPassFilteredPitchDetector(LowPassFilter(cutoffHz = 1000.0), DecimatingPitchDetector(YinPitchDetector())),
            clock = object : Clock {
                override fun currentTimeMillis(): Long { reading++; return (seconds() * 1000).toLong() + stallMillis(reading) }
            },
            targetedPitchDetector = TargetedPitchDetector()
        )
        val latencyMillis = TempoModePracticeSession.DETECTION_LATENCY_MILLIS + clickDelayMillis
        val session = if (isTempo) TempoModePracticeSession(lesson, NoteMatcher(), HitConfirmer(1), countInBeats = 1, latencyMillis = latencyMillis).apply { start(0) }
        else WaitModePracticeSession(lesson, NoteMatcher(), HitConfirmer())
        return controller.progressStream(session).toList()
    }

    /** Seconds at which each note counted. */
    private suspend fun hitTimes(plucks: List<Pluck>, isTempo: Boolean): List<Double> {
        val progress = play(plucks, isTempo)
        return progress.indices.filter { it > 0 && progress[it].hitCount > progress[it - 1].hitCount }
            .map { (4096 + it * 2048) / SAMPLE_RATE.toDouble() }
    }

    /** Every note of the lesson, on its beat or late by the same amount. */
    private fun wholeLesson(lateSeconds: Double = 0.0): List<Pluck> {
        val timeline = LessonTimeline(lesson)
        return List(lesson.noteCount) { Pluck((1 + timeline.noteStartBeat(it)) * 60.0 / lesson.tempoBpm + lateSeconds, it, 9.0) }
    }

    @Test
    fun notesPlayedOnTheBeatAreMeasuredOnTheBeat() = runTest {
        for (title in listOf("Habanera", "Happy Birthday", "Walking through fourths")) {
            lesson = lessons.first { it.title == title }
            val offsets = play(wholeLesson(), isTempo = true).last().hitOffsetsMillis.values.sorted()

            assertEquals(title, lesson.noteCount, offsets.size)
            assertTrue("$title: $offsets", abs(offsets[offsets.size / 2]) <= 20 && offsets.all { abs(it) <= 60 })
        }
    }

    @Test
    fun aBusyPhoneDoesNotMakeThePlayerLate() = runTest {
        val whenIdle = play(wholeLesson(), isTempo = true).last().hitOffsetsMillis
        stallMillis = { reading -> if (reading % 5 == 0) 0L else 40L * (reading % 5) }

        val whenBusy = play(wholeLesson(), isTempo = true).last().hitOffsetsMillis
        assertEquals(whenIdle.keys, whenBusy.keys)
        assertTrue("$whenIdle, then $whenBusy", whenIdle.all { (note, offset) -> abs(offset - whenBusy.getValue(note)) <= 1 })
    }

    /** Before, short notes played with the click were missed: their time was up before the phone had heard them. */
    @Test
    fun notesPlayedWithAClickThatComesOutLateAllCountOnceTheDelayIsKnown() = runTest {
        clickDelayMillis = 120

        val progress = play(wholeLesson(lateSeconds = 0.12), isTempo = true).last()

        assertEquals(16, progress.hitCount)
        assertEquals(0, progress.missCount)
    }

    /** Every pluck counts once, soon after it is played, and nothing else counts. */
    private suspend fun assertEachPluckCountsOnce(plucks: List<Pluck>, isTempo: Boolean, situation: String) {
        val hits = hitTimes(plucks, isTempo)
        val isRight = hits.size == plucks.size && hits.indices.all { hits[it] - plucks[it].atSeconds in 0.0..0.3 }
        if (!isRight) wrong += "$situation: plucked ${plucks.map { it.atSeconds }}, counted ${hits.map { "%.2f".format(it) }}"
    }

    private val wrong = mutableListOf<String>()

    @Test
    fun everyPluckCountsOnceHoweverLongTheStringsRing() = runTest {
        val inTime = listOf(0.6, 1.5, 1.8, 2.4, 3.0, 3.9, 4.2, 4.8)
        val slowly = List(8) { 0.5 + it }
        for (heldSeconds in listOf(0.25, 0.5, 0.8, 9.0)) for (loudness in listOf(1.0, 0.6)) for (count in listOf(3, 4, 8)) {
            fun plucks(at: List<Double>) = List(count) { Pluck(at[it], it, heldSeconds, if (it % 2 == 0) loudness else 1.0) }
            val situation = "held $heldSeconds, loudness $loudness"
            assertEachPluckCountsOnce(plucks(inTime), isTempo = true, "tempo, $situation")
            assertEachPluckCountsOnce(plucks(inTime), isTempo = false, "wait in time, $situation")
            assertEachPluckCountsOnce(plucks(slowly), isTempo = false, "wait slowly, $situation")
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    @Test
    fun aRingingNoteLeftAloneWhenTheOneOverItStopsDoesNotCount() = runTest {
        for (stopsAfter in listOf(0.2, 0.4, 0.8)) {
            val plucks = listOf(Pluck(0.5, 0, 9.0), Pluck(1.5, 1, 9.0), Pluck(2.5, 2, stopsAfter))
            assertEachPluckCountsOnce(plucks, isTempo = false, "F stops after $stopsAfter")
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    @Test
    fun frettingTheNextNoteWithoutPluckingItDoesNotCount() = runTest {
        val dThenA = listOf(Pluck(0.5, 0, 9.0), Pluck(1.5, 1, 9.0))
        // Pressing a ringing string turns what is left of it, about an eighth after two seconds, into the new note
        val pressed = Pluck(2.5, 2, 9.0, loudness = 0.12)

        assertEquals(2, hitTimes(dThenA + pressed, isTempo = false).size)
    }

    /** A note inside the overtones of its own octave, left ringing, can't be told apart: that lesson is played muted. */
    private fun ringSeconds(mutedSeconds: Double) = if (lesson.title == "Disco octaves") mutedSeconds else 9.0

    @Test
    fun everyBuiltInLessonCountsEachPluckOnceInTimeWithTheStringsRinging() = runTest {
        for (builtIn in lessons) {
            lesson = builtIn
            val timeline = LessonTimeline(lesson)
            val beatSeconds = 60.0 / lesson.tempoBpm
            val plucks = List(minOf(10, lesson.noteCount)) { Pluck((1 + timeline.noteStartBeat(it)) * beatSeconds, it, ringSeconds(0.5 * beatSeconds)) }
            assertEachPluckCountsOnce(plucks, isTempo = true, lesson.title)
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    @Test
    fun everyBuiltInLessonCountsEachPluckOnceWhenWaitingWithTheStringsRinging() = runTest {
        for (builtIn in lessons) {
            lesson = builtIn
            assertEachPluckCountsOnce(List(minOf(10, lesson.noteCount)) { Pluck(0.5 + it * 0.8, it, ringSeconds(0.5)) }, isTempo = false, lesson.title)
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    @Test
    fun aBassSlightlyOutOfTuneIsHeardThroughAPhoneMicrophone() = runTest {
        val inTime = listOf(0.6, 1.5, 1.8, 2.4, 3.0, 3.9, 4.2, 4.8)
        for (cents in listOf(-20.0, -5.0, 5.0, 20.0)) for (lowCutHz in listOf(100.0, 200.0)) for (loudness in listOf(1.0, 0.6)) {
            centsOff = cents
            microphoneLowCutHz = lowCutHz
            val plucks = inTime.mapIndexed { index, at -> Pluck(at, index, 9.0, if (index % 2 == 0) loudness else 1.0) }
            for (isTempo in listOf(true, false)) assertEachPluckCountsOnce(plucks, isTempo, "$cents cents off, no lows under $lowCutHz, loudness $loudness, tempo $isTempo")
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    @Test
    fun aWrongNoteDoesNotLetTheRightOneStillRingingCount() = runTest {
        val dAF = listOf(Pluck(0.5, 0, 9.0), Pluck(1.5, 1, 9.0), Pluck(2.5, 2, 9.0))
        val wrongNotes = listOf(TabNote(2, 0), TabNote(2, 2), TabNote(1, 0), TabNote(0, 0))
        for (wrongNote in wrongNotes) {
            val hits = hitTimes(dAF + Pluck(3.5, 3, 0.4, playedInstead = wrongNote), isTempo = false)
            assertEquals("After $wrongNote", 3, hits.size)
        }
    }

    private companion object {
        const val SAMPLE_RATE = 44100
    }
}
