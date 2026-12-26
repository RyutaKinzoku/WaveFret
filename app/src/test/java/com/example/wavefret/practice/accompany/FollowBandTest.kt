package com.example.wavefret.practice.accompany

import com.example.wavefret.common.audio.PluckedStringSynthesizer
import com.example.wavefret.common.music.NoteMapper
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The guitar the player follows, and whether their bass can still be told from it. */
class FollowBandTest {

    private val sampleRate = 44_100
    private val progressions = listOf("C G Am F C G Am F", "E A B7 E Em D G A", "Dm Gm A7 Dm F C B♭ A") +
        GuitarProgressions.ALL.map { it.inKey(GuitarProgressions.keysFor(it).first()).joinToString(" ") { chord -> chord.name(latin = false) } }

    private fun runOf(text: String, beatsPerBar: Int = 4) = FollowRun((ChordSymbolParser().parse(text) as ChordSymbolParser.Parsed.Chords).chords, beatsPerBar, tempoBpm = 100)

    /** What the microphone hears of the whole run: the speaker, the room, and a bass if someone plays one. */
    private fun caught(run: FollowRun, guitarLevel: Float, bassLevel: Float): Int {
        val random = Random(3)
        val band = FollowBand(run, isOnSpeaker = true, sampleRate)
        val room = (0..run.chords.size).flatMap { band.bar(it).asList() }.map { it * guitarLevel + random.nextDouble(-0.001, 0.001).toFloat() }.toFloatArray()
        val barSamples = (run.totalSeconds / (run.chords.size + 1) * sampleRate).toInt()
        if (bassLevel > 0) run.chords.forEachIndexed { bar, chord ->
            val midi = 28 + (chord.bassPitchClass - 28).mod(12)
            val pluck = PluckedStringSynthesizer(random.nextLong()).pluck(NoteMapper.frequencyOf(midi), (barSamples * 0.8).toInt(), sampleRate)
            for (index in pluck.indices) room[(bar + 1) * barSamples + index] += pluck[index] * bassLevel
        }
        val hearing = FollowHearing(sampleRate)
        var end = FollowHearing.SAMPLES_PER_READING
        while (end <= room.size) {
            val seconds = end.toDouble() / sampleRate
            hearing.hear(room.copyOfRange(end - FollowHearing.SAMPLES_PER_READING, end), seconds)?.let { run.onNote(it, seconds - FollowHearing.DELAY_SECONDS) }
            end += FollowHearing.SAMPLES_PER_READING
        }
        return run.caughtCount
    }

    @Test
    fun theGuitarAloneCatchesNothing() = progressions.forEach { chords ->
        for (level in listOf(0.1f, 1f)) for (beats in listOf(3, 4)) {
            assertEquals("$chords in $beats at $level", 0, caught(runOf(chords, beats), level, bassLevel = 0f))
        }
    }

    @Test
    fun theBassIsHeardOverTheGuitar() = progressions.forEach { chords ->
        val run = runOf(chords)

        assertEquals(chords, run.changeCount, caught(run, guitarLevel = 0.3f, bassLevel = 0.08f))
    }

    @Test
    fun theChordCanBeHeardOnTheSpeaker() {
        val run = runOf("C G")
        val band = FollowBand(run, isOnSpeaker = true, sampleRate)
        val count = band.bar(0)
        val chord = band.bar(1)

        // Between the clicks only the guitar sounds
        fun ringing(bar: FloatArray) = (bar.size / 8 until bar.size / 5).maxOf { abs(bar[it]) }
        assertTrue("${ringing(count)} against ${ringing(chord)}", ringing(chord) > 0.08f && ringing(chord) > 5 * ringing(count))
        assertTrue("never too loud to play", chord.all { abs(it) <= 1f })
    }
}
