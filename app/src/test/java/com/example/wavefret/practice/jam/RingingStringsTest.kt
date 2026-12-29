package com.example.wavefret.practice.jam

import com.example.wavefret.common.audio.RoughBass
import java.util.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/** A riff as a beginner plays it: the string before is left ringing under the next one, as on an acoustic bass. */
class RingingStringsTest {

    /**
     * Plays ten riffs, leaving every string ringing.
     *
     * @param pitchOf What is plucked for the note at an index of a riff, or null to leave it out. Type: (Riff, Int) -> Int?
     * @param isCounted Which notes to count. Type: (Riff, Int) -> Boolean
     * @return Notes that were hits and notes counted. Type: Pair<Int, Int>
     */
    private fun played(pitchOf: (Riff, Int) -> Int?, isCounted: (Riff, Int) -> Boolean): Pair<Int, Int> {
        val results = (1..10).flatMap { seed ->
            val random = Random(seed.toLong())
            val riff = RiffComposer(kotlin.random.Random(seed)).compose(2 + seed % 4)
            val pulse = Pulse(tempoBpm = 66, swing = 0.5)
            val room = FloatArray(((START_SECONDS + pulse.secondsAtStep(Riff.STEPS) + 0.5) * RoughBass.SAMPLE_RATE).toInt()) { (random.nextGaussian() * 0.0006).toFloat() }
            riff.notes.forEachIndexed { index, note ->
                val at = START_SECONDS + pulse.secondsAtStep(note.step) + random.nextGaussian() * 0.025
                val pitch = pitchOf(riff, index) ?: return@forEachIndexed
                val sameString = riff.notes.drop(index + 1).firstOrNull { it.tabNote.stringIndex == note.tabNote.stringIndex }
                val held = sameString?.let { pulse.secondsAtStep(it.step) - pulse.secondsAtStep(note.step) - TOUCH_SECONDS } ?: LONGEST_RING_SECONDS
                val string = RoughBass.play(listOf(pitch), minOf(held, LONGEST_RING_SECONDS), seed * 100L + index)
                val start = (at * RoughBass.SAMPLE_RATE).toInt()
                for (sample in string.indices) if (start + sample < room.size) room[start + sample] += string[sample] * minOf(1f, (string.size - sample) / STOP_SAMPLES)
            }
            val listener = BassListener(RoughBass.SAMPLE_RATE)
            val judge = RiffJudge(riff, pulse, START_SECONDS)
            (BassListener.SAMPLES_PER_READING..room.size step BassListener.SAMPLES_PER_READING).flatMap { end ->
                listener.hear(room.copyOfRange(end - BassListener.SAMPLES_PER_READING, end), end.toDouble() / RoughBass.SAMPLE_RATE)
                judge.judge(listener)
            }.filter { isCounted(riff, it.noteIndex) }
        }
        return results.count { it.isHit } to results.size
    }

    @Test
    fun aNoteIsHeardOverTheStringBeforeIt() {
        val (hits, notes) = played({ riff, index -> riff.notes[index].midiNumber }, { _, _ -> true })

        assertTrue("$hits of $notes", hits >= notes - 1)
    }

    /** Every second note goes wrong while the right one before it, on another string, rings on. */
    @Test
    fun aWrongOrMissingNoteOverTheStringBeforeItDoesNotCount() {
        val mistakes = mapOf<String, (Riff, Int) -> Int?>(
            "a semitone high" to { riff, index -> riff.notes[index].midiNumber + 1 },
            "a tone high" to { riff, index -> riff.notes[index].midiNumber + 2 },
            "left out" to { _, _ -> null },
            "the one before again" to { riff, index -> riff.notes[index - 1].midiNumber }
        )
        val counted = mistakes.mapValues { (_, mistake) ->
            played({ riff, index -> if (index % 2 == 0) riff.notes[index].midiNumber else mistake(riff, index) }) { riff, index ->
                index % 2 == 1 && riff.notes[index - 1].tabNote.stringIndex != riff.notes[index].tabNote.stringIndex &&
                    riff.notes[index - 1].midiNumber != riff.notes[index].midiNumber
            }
        }

        assertTrue("$counted", counted.values.all { (hits, notes) -> notes > 0 && hits == 0 })
    }

    private companion object {
        const val START_SECONDS = 1.0
        const val TOUCH_SECONDS = 0.04
        const val LONGEST_RING_SECONDS = 3.0
        const val STOP_SAMPLES = 400f
    }
}
