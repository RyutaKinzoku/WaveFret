package com.example.wavefret.practice

import com.example.wavefret.common.audio.DecimatingPitchDetector
import com.example.wavefret.common.audio.FakePcmAudioSource
import com.example.wavefret.common.audio.LowPassFilter
import com.example.wavefret.common.audio.NoteTouch
import com.example.wavefret.common.audio.handBends
import com.example.wavefret.common.audio.LowPassFilteredPitchDetector
import com.example.wavefret.common.audio.PluckGate
import com.example.wavefret.common.audio.PluckedStringSynthesizer
import com.example.wavefret.common.audio.SlidingWindowAudioSource
import com.example.wavefret.common.audio.StreetSounds
import com.example.wavefret.common.audio.TargetedPitchDetector
import com.example.wavefret.common.audio.YinPitchDetector
import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.common.time.Clock
import java.util.Random
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlinx.coroutines.flow.toList

/** Plays lessons, strings left ringing, through the pipeline the practice screen listens with. */
abstract class PluckedLessons {

    protected class Pluck(val atSeconds: Double, val noteIndex: Int, val heldSeconds: Double, val loudness: Double = 1.0, val playedInstead: TabNote? = null, val slidesTo: List<Pair<Double, Int>> = emptyList())

    protected val lessons = BuiltInExercises(TabTextParser(BassTunings.STANDARD)).all()
    protected var centsOff = 0.0
    protected var microphoneLowCutHz = 0.0
    protected var clickDelayMillis = 0L

    /** How loud the vehicles outside get. */
    protected var trafficLoudness = 0.0

    /** How late the phone gets round to a reading. */
    protected var stallMillis: (Int) -> Long = { 0L }
    protected var lesson = lessons.first { it.title == "Habanera" }

    private fun recordingOf(plucks: List<Pluck>): List<FloatArray> {
        val random = Random(3)
        val sound = FloatArray(((plucks.maxOf { it.atSeconds } + 2.5) * SAMPLE_RATE).toInt()) { (random.nextGaussian() * 0.0005).toFloat() }
        plucks.forEachIndexed { stroke, pluck ->
            noteOf(pluck).allTones.forEachIndexed { toneIndex, tone ->
                val hz = tone.expectedFrequencyHz(lesson.tuning) * 2.0.pow(centsOff / 1200)
                // Playing a string again ends the note it was still ringing with
                val nextOnString = plucks.drop(stroke + 1).firstOrNull { later -> noteOf(later).allTones.any { it.stringIndex == tone.stringIndex } }?.atSeconds ?: Double.MAX_VALUE
                val heldSeconds = minOf(pluck.heldSeconds, nextOnString - pluck.atSeconds, sound.size.toDouble() / SAMPLE_RATE - pluck.atSeconds)
                val bends = pluck.slidesTo.map { (atSeconds, noteIndex) ->
                    val ratio = lesson.notes[noteIndex].allTones[toneIndex].expectedFrequencyHz(lesson.tuning) / tone.expectedFrequencyHz(lesson.tuning)
                    PluckedStringSynthesizer.Bend(((atSeconds - pluck.atSeconds) * SAMPLE_RATE).toInt(), SAMPLE_RATE / 10, ratio)
                }
                val touch = noteOf(pluck).marks.sorted().fold(NoteTouch()) { touch, mark -> mark.changed(touch) }
                val samples = (heldSeconds * touch.soundingShare * SAMPLE_RATE).toInt()
                // The hand works for as long as the note is written
                val written = (60.0 / lesson.tempoBpm * SAMPLE_RATE).toInt()
                val note = PluckedStringSynthesizer().pluck(hz, samples, SAMPLE_RATE, stroke, bends + handBends(touch, 1.0, 0, written, SAMPLE_RATE), touch)
                val start = (pluck.atSeconds * SAMPLE_RATE).toInt()
                for (index in note.indices) if (start + index < sound.size) sound[start + index] += (note[index] * 0.12 * pluck.loudness).toFloat()
            }
        }
        if (trafficLoudness > 0) StreetSounds.traffic(sound.size / SAMPLE_RATE + 1, trafficLoudness).let { street -> for (index in sound.indices) sound[index] += street[index] }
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

    protected fun noteOf(pluck: Pluck) = pluck.playedInstead ?: lesson.notes[pluck.noteIndex]

    /** What the session knew after each reading. */
    protected suspend fun play(plucks: List<Pluck>, isTempo: Boolean): List<PracticeProgress> = listenTo(recordingOf(plucks), isTempo)

    /** What the session knew after each reading of any recording, in pieces of 1024 samples. */
    protected suspend fun listenTo(recording: List<FloatArray>, isTempo: Boolean): List<PracticeProgress> {
        var reading = 0
        fun seconds() = (4096 + (reading - 1) * 2048) / SAMPLE_RATE.toDouble()
        val controller = PracticeController(
            audioSource = SlidingWindowAudioSource(FakePcmAudioSource(recording, SAMPLE_RATE), 4096, 2048),
            samplesBetweenBuffers = 2048,
            signalGate = PluckGate(),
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
    protected suspend fun hitTimes(plucks: List<Pluck>, isTempo: Boolean): List<Double> {
        val progress = play(plucks, isTempo)
        return progress.indices.filter { it > 0 && progress[it].hitCount > progress[it - 1].hitCount }
            .map { (4096 + it * 2048) / SAMPLE_RATE.toDouble() }
    }

    /** Every note of the lesson, on its beat or late by the same amount. */
    protected fun wholeLesson(lateSeconds: Double = 0.0): List<Pluck> {
        val timeline = LessonTimeline(lesson)
        return List(lesson.noteCount) { Pluck((1 + timeline.noteStartBeat(it)) * 60.0 / lesson.tempoBpm + lateSeconds, it, 9.0) }
    }

    /** Every pluck counts once, soon after it is played, and nothing else counts. */
    protected suspend fun assertEachPluckCountsOnce(plucks: List<Pluck>, isTempo: Boolean, situation: String) {
        val hits = hitTimes(plucks, isTempo)
        val isRight = hits.size == plucks.size && hits.indices.all { hits[it] - plucks[it].atSeconds in 0.0..0.3 }
        if (!isRight) wrong += "$situation: plucked ${plucks.map { it.atSeconds }}, counted ${hits.map { "%.2f".format(it) }}"
    }

    protected val wrong = mutableListOf<String>()

    protected companion object {
        const val SAMPLE_RATE = 44100
    }
}
