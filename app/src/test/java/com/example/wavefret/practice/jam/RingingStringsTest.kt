package com.example.wavefret.practice.jam

import com.example.wavefret.common.audio.RoughBass
import java.util.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/** A riff as a beginner plays it: the string before is left ringing under the next one, as on an acoustic bass. */
class RingingStringsTest {

    /** @return Notes that counted and notes asked for, over ten riffs. */
    private fun played(semitonesOff: Int): Pair<Int, Int> {
        val results = (1..10).flatMap { seed ->
            val random = Random(seed.toLong())
            val riff = RiffComposer(kotlin.random.Random(seed)).compose(2 + seed % 4)
            val pulse = Pulse(tempoBpm = 66, swing = 0.5)
            val room = FloatArray(((START_SECONDS + pulse.secondsAtStep(Riff.STEPS) + 0.5) * RoughBass.SAMPLE_RATE).toInt()) { (random.nextGaussian() * 0.0006).toFloat() }
            riff.notes.forEachIndexed { index, note ->
                val at = START_SECONDS + pulse.secondsAtStep(note.step) + random.nextGaussian() * 0.025
                val sameString = riff.notes.drop(index + 1).firstOrNull { it.tabNote.stringIndex == note.tabNote.stringIndex }
                val held = sameString?.let { pulse.secondsAtStep(it.step) - pulse.secondsAtStep(note.step) - TOUCH_SECONDS } ?: LONGEST_RING_SECONDS
                val string = RoughBass.play(listOf(note.midiNumber + semitonesOff), minOf(held, LONGEST_RING_SECONDS), seed * 100L + index)
                val start = (at * RoughBass.SAMPLE_RATE).toInt()
                for (sample in string.indices) if (start + sample < room.size) room[start + sample] += string[sample] * minOf(1f, (string.size - sample) / STOP_SAMPLES)
            }
            val listener = BassListener(RoughBass.SAMPLE_RATE)
            val judge = RiffJudge(riff, pulse, START_SECONDS)
            (BassListener.SAMPLES_PER_READING..room.size step BassListener.SAMPLES_PER_READING).flatMap { end ->
                listener.hear(room.copyOfRange(end - BassListener.SAMPLES_PER_READING, end), end.toDouble() / RoughBass.SAMPLE_RATE)
                judge.judge(listener)
            }
        }
        return results.count { it.isHit } to results.size
    }

    @Test
    fun aNoteIsHeardOverTheStringBeforeIt() {
        val (hits, notes) = played(semitonesOff = 0)

        assertTrue("$hits of $notes", hits >= notes - 1)
    }

    @Test
    fun aWrongNoteOverARingingStringDoesNotCount() {
        val counted = listOf(1, 2).map { played(semitonesOff = it) }

        assertTrue("$counted", counted.all { (hits, notes) -> hits <= notes * 0.08 })
    }

    private companion object {
        const val START_SECONDS = 1.0
        const val TOUCH_SECONDS = 0.04
        const val LONGEST_RING_SECONDS = 3.0
        const val STOP_SAMPLES = 400f
    }
}
