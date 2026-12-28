package com.example.wavefret.common.audio

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

private const val MILLIS_PER_SECOND = 1_000L

/**
 * Makes the sound of each note, one after another as they are asked for. A
 * note that glides from the one before is the same pluck going on, so both
 * are made as one sound and cut where the second starts.
 *
 * @param notes Notes in order. Type: List<SynthNote>
 * @param synthesizer Makes the sound. Type: PluckedStringSynthesizer
 * @param sampleRate Samples per second. Type: Int
 * @return One sound for each note, as long as it lasts. Type: Flow<FloatArray>
 */
fun soundsOf(notes: List<SynthNote>, synthesizer: PluckedStringSynthesizer, sampleRate: Int): Flow<FloatArray> = flow {
    var first = 0
    while (first < notes.size) {
        val strings = notes[first].stringsHz()
        val last = (first + 1..notes.lastIndex).takeWhile { notes[it].glideMillis != null && notes[it].chordHz.size == notes[first].chordHz.size }.lastOrNull() ?: first
        val lengths = (first..last).map { (notes[it].durationMillis * sampleRate / MILLIS_PER_SECOND).toInt() }
        val starts = lengths.runningFold(0, Int::plus)
        val bends = strings.mapIndexed { string, hz ->
            (first + 1..last).map {
                val glideSamples = (notes[it].glideMillis ?: 0) * sampleRate / MILLIS_PER_SECOND
                PluckedStringSynthesizer.Bend(starts[it - first], glideSamples.toInt(), notes[it].stringsHz()[string] / hz)
            }
        }
        val sound = synthesizer.pluckTogether(strings, starts.last(), sampleRate, strokeIndex = first, bends)
        for (part in lengths.indices) emit(sound.copyOfRange(starts[part], starts[part + 1]))
        first = last + 1
    }
}

/** @return Every pitch of the note, the lowest first. Type: List<Double> */
private fun SynthNote.stringsHz(): List<Double> = listOf(frequencyHz) + chordHz
