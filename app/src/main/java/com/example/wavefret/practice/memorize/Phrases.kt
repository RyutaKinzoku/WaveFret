package com.example.wavefret.practice.memorize

import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.LessonTimeline
import kotlin.math.abs

/**
 * Cuts a song into phrases short enough to hold in mind: where a note is
 * long or a rest follows, where the bar stands as it did at the start, and
 * where the beginning comes back, which is how tunes breathe.
 */
object Phrases {

    private const val FEWEST_NOTES = 3
    private const val MOST_NOTES = 7

    /** A length that makes neighbours of about the same size when nothing else decides. */
    private const val USUAL_NOTES = 5
    private const val COST_OF_UNUSUAL_LENGTH = 0.02

    /** Beats a note has to last before cutting after it is better than not cutting. */
    private const val BEATS_WORTH_A_CUT = 1.5
    private const val LONGEST_BREATH_BEATS = 3.0
    private const val WORTH_OF_SAME_PLACE_IN_BAR = 0.25
    private const val WORTH_OF_THE_BEGINNING_AGAIN = 0.5
    private const val NOTES_THAT_SHOW_A_BEGINNING = 3
    private const val ROUNDING_BEATS = 1e-3

    /** Reached without plucking, so it cannot start a phrase. */
    private const val COST_INSIDE_A_SLIDE = 1_000.0

    /**
     * @param song A song, or the part of it being learned. Type: Exercise
     * @return First and last note of each phrase, in order. Type: List<IntRange>
     */
    fun of(song: Exercise): List<IntRange> {
        val count = song.noteCount
        if (count <= MOST_NOTES) return listOf(0 until count)
        val costOfCut = costsOfCutting(song)
        // Cheapest way to cut the first n notes, and where its last phrase starts
        val cheapest = DoubleArray(count + 1) { Double.POSITIVE_INFINITY }.also { it[0] = 0.0 }
        val lastStart = IntArray(count + 1)
        for (end in FEWEST_NOTES..count) {
            for (length in FEWEST_NOTES..minOf(MOST_NOTES, end)) {
                val start = end - length
                val unusual = (length - USUAL_NOTES) * (length - USUAL_NOTES) * COST_OF_UNUSUAL_LENGTH
                val cost = cheapest[start] + costOfCut[start] + unusual
                if (cost < cheapest[end]) {
                    cheapest[end] = cost
                    lastStart[end] = start
                }
            }
        }
        return generateSequence(count) { end -> lastStart[end].takeIf { it > 0 } }.map { end -> lastStart[end] until end }.toList().reversed()
    }

    /**
     * @param song The song. Type: Exercise
     * @return How bad it is to start a phrase at each note; negative where it is good. Type: List<Double>
     */
    private fun costsOfCutting(song: Exercise): List<Double> {
        val timeline = LessonTimeline(song)
        val starts = List(song.noteCount, timeline::noteStartBeat)
        val barBeats = song.rhythm?.barBeats
        val beginning = song.notes.take(NOTES_THAT_SHOW_A_BEGINNING)
        return starts.mapIndexed { note, start ->
            when {
                note == 0 -> 0.0
                song.arrivalAt(note) != null -> COST_INSIDE_A_SLIDE
                else -> {
                    val breath = minOf(start - starts[note - 1], LONGEST_BREATH_BEATS)
                    val isSamePlaceInBar = barBeats != null && abs((start - starts.first() + ROUNDING_BEATS).mod(barBeats)) < 2 * ROUNDING_BEATS
                    val isBeginningAgain = song.notes.drop(note).take(NOTES_THAT_SHOW_A_BEGINNING) == beginning
                    BEATS_WORTH_A_CUT - breath -
                        (if (isSamePlaceInBar) WORTH_OF_SAME_PLACE_IN_BAR else 0.0) -
                        (if (isBeginningAgain) WORTH_OF_THE_BEGINNING_AGAIN else 0.0)
                }
            }
        }
    }
}
