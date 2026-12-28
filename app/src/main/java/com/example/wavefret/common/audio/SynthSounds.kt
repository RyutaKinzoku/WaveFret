package com.example.wavefret.common.audio

import kotlin.math.pow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.withIndex

private const val MILLIS_PER_SECOND = 1_000L
private const val SEMITONES_PER_OCTAVE = 12.0

/** The note is heard first, then pushed up. */
private const val BEND_SECONDS = 0.4
private const val VIBRATO_AFTER_SECONDS = 0.15
private const val VIBRATO_PER_SECOND = 5.0

/** About a third of a fret. */
private const val VIBRATO_RATIO = 1.02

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
            (first..last).flatMap {
                val glideSamples = (notes[it].glideMillis ?: 0) * sampleRate / MILLIS_PER_SECOND
                val ratio = notes[it].stringsHz()[string] / hz
                val arrival = if (it == first) emptyList() else listOf(PluckedStringSynthesizer.Bend(starts[it - first], glideSamples.toInt(), ratio))
                arrival + handBends(notes[it].touch, ratio, starts[it - first], lengths[it - first], sampleRate)
            }
        }
        val touch = notes[first].touch
        // Only a note by itself is cut short: one that slides on must keep sounding
        val sounding = if (first == last) (lengths.single() * touch.soundingShare).toInt() else starts.last()
        val sound = synthesizer.pluckTogether(strings, sounding, sampleRate, strokeIndex = first, bends, touch).copyOf(starts.last())
        for (part in lengths.indices) emit(sound.copyOfRange(starts[part], starts[part + 1]))
        first = last + 1
    }
}

/**
 * Makes the sound of a whole song, silences included, to be written to a file.
 *
 * @param notes Notes in order of their start times. Type: List<SynthNote>
 * @param synthesizer Makes the sound. Type: PluckedStringSynthesizer
 * @param sampleRate Samples per second. Type: Int
 * @return The song, piece after piece. Type: Flow<FloatArray>
 */
fun songSoundOf(notes: List<SynthNote>, synthesizer: PluckedStringSynthesizer, sampleRate: Int): Flow<FloatArray> = flow {
    var made = 0L
    soundsOf(notes, synthesizer, sampleRate).withIndex().collect { (position, sound) ->
        val rest = notes[position].startMillis * sampleRate / MILLIS_PER_SECOND - made
        if (rest > 0) emit(FloatArray(rest.toInt()))
        emit(sound)
        made += maxOf(rest, 0) + sound.size
    }
    emit(FloatArray(sampleRate / 2))
}

/**
 * @param touch How the note is played. Type: NoteTouch
 * @param ratio Its pitch, as a multiple of the plucked one. Type: Double
 * @param start When it starts, in samples. Type: Int
 * @param length How long it lasts, in samples. Type: Int
 * @param sampleRate Samples per second. Type: Int
 * @return What the fretting hand does to its pitch while it rings. Type: List<PluckedStringSynthesizer.Bend>
 */
internal fun handBends(touch: NoteTouch, ratio: Double, start: Int, length: Int, sampleRate: Int): List<PluckedStringSynthesizer.Bend> {
    val top = ratio * 2.0.pow(touch.bendSemitones / SEMITONES_PER_OCTAVE)
    val bendEnd = minOf(length * 2 / 3, (sampleRate * BEND_SECONDS).toInt())
    val bend = if (touch.bendSemitones == 0) emptyList() else listOf(PluckedStringSynthesizer.Bend(start + bendEnd, bendEnd / 2, top))
    if (!touch.hasVibrato) return bend
    val swing = (sampleRate / VIBRATO_PER_SECOND / 2).toInt()
    val from = if (bend.isEmpty()) (sampleRate * VIBRATO_AFTER_SECONDS).toInt() else bendEnd
    val vibrato = (from + swing..length step swing).mapIndexed { index, at ->
        PluckedStringSynthesizer.Bend(start + at, swing, if (index % 2 == 0) top * VIBRATO_RATIO else top)
    }
    return bend + vibrato
}

/** @return Every pitch of the note, the lowest first. Type: List<Double> */
private fun SynthNote.stringsHz(): List<Double> = listOf(frequencyHz) + chordHz
