package com.example.wavefret.practice.accompany

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.LessonRhythm
import com.example.wavefret.practice.songimport.FretboardPositionFinder

/** Writes a bass part under any chords, one bar each, low on the neck, ending on a held root. */
class BassLineWriter {

    private val positionFinder = FretboardPositionFinder(BassTunings.STANDARD)

    /**
     * @param midiNumber Pitch as it sounds. Type: Int
     * @param beats How long it lasts. Type: Double
     */
    private data class LineNote(val midiNumber: Int, val beats: Double)

    /**
     * @param title Name of the lesson. Type: String
     * @param chords The song's chords, one per bar. Type: List<ChordSymbol>
     * @param style How to accompany them. Type: BassLineStyle
     * @param beatsPerBar Beats in a bar, 3 or 4. Type: Int
     * @param tempoBpm Speed. Type: Int
     * @return The bass part as a lesson. Type: Exercise
     */
    fun write(title: String, chords: List<ChordSymbol>, style: BassLineStyle, beatsPerBar: Int, tempoBpm: Int): Exercise {
        val notes = chords.dropLast(1).flatMapIndexed { bar, chord ->
            when (style) {
                BassLineStyle.ROOTS -> rootsOf(chord, beatsPerBar)
                BassLineStyle.ROOT_AND_FIFTH -> rootAndFifthOf(chord, beatsPerBar)
                BassLineStyle.WALKING -> walkFrom(chord, chords[bar + 1], beatsPerBar)
            }
        } + LineNote(rootMidi(chords.last()), beatsPerBar.toDouble())
        return Exercise(
            title, BassTunings.STANDARD, tempoBpm,
            notes.map { positionFinder.positionFor(it.midiNumber, previousNote = null) },
            rhythm = LessonRhythm(notes.map { it.beats }, notes.map { 0.0 }, 0.0, beatsPerBar = beatsPerBar)
        )
    }

    /**
     * @param chords Chords, one per bar. Type: List<ChordSymbol>
     * @param beatsPerBar Beats in a bar. Type: Int
     * @param tempoBpm Speed. Type: Int
     * @return Where each one's bass note is, held for its whole bar. Type: Exercise
     */
    fun places(chords: List<ChordSymbol>, beatsPerBar: Int, tempoBpm: Int): Exercise = Exercise(
        "", BassTunings.STANDARD, tempoBpm,
        chords.map { positionFinder.positionFor(rootMidi(it), previousNote = null) },
        rhythm = LessonRhythm(chords.map { beatsPerBar.toDouble() }, chords.map { 0.0 }, 0.0, beatsPerBar = beatsPerBar)
    )

    /**
     * @param chord A chord. Type: ChordSymbol
     * @param beatsPerBar Beats in its bar. Type: Int
     * @return Its root, once in a waltz and twice otherwise. Type: List<LineNote>
     */
    private fun rootsOf(chord: ChordSymbol, beatsPerBar: Int): List<LineNote> =
        if (beatsPerBar == WALTZ_BEATS) listOf(LineNote(rootMidi(chord), 3.0)) else List(2) { LineNote(rootMidi(chord), 2.0) }

    /**
     * @param chord A chord. Type: ChordSymbol
     * @param beatsPerBar Beats in its bar. Type: Int
     * @return Its root answered by its fifth. Type: List<LineNote>
     */
    private fun rootAndFifthOf(chord: ChordSymbol, beatsPerBar: Int): List<LineNote> {
        val root = rootMidi(chord)
        val fifth = near(root, chord.rootPitchClass + chord.kind.semitones[FIFTH])
        return if (beatsPerBar == WALTZ_BEATS) listOf(LineNote(root, 1.0), LineNote(fifth, 1.0), LineNote(fifth, 1.0))
        else listOf(LineNote(root, 2.0), LineNote(fifth, 2.0))
    }

    /**
     * @param chord A chord. Type: ChordSymbol
     * @param next The one after it. Type: ChordSymbol
     * @param beatsPerBar Beats in its bar. Type: Int
     * @return One note per beat up the chord, the last a half step from the next root. Type: List<LineNote>
     */
    private fun walkFrom(chord: ChordSymbol, next: ChordSymbol, beatsPerBar: Int): List<LineNote> {
        val root = rootMidi(chord)
        val nextRoot = rootMidi(next)
        val chordRoot = if (chord.bassPitchClass == chord.rootPitchClass) root else above(root, chord.rootPitchClass)
        val climb = listOf(root, chordRoot + chord.kind.semitones[THIRD], chordRoot + chord.kind.semitones[FIFTH])
        val approach = when {
            nextRoot == root -> root + PITCH_CLASSES
            nextRoot > LOWEST_MIDI -> nextRoot - 1
            else -> nextRoot + 1
        }
        return (climb.take(beatsPerBar - 1) + approach).map { LineNote(it, 1.0) }
    }

    /**
     * @param chord A chord. Type: ChordSymbol
     * @return The lowest place on the bass for the note under it. Type: Int
     */
    private fun rootMidi(chord: ChordSymbol): Int = above(LOWEST_MIDI, chord.bassPitchClass)

    /**
     * @param midiNumber Lowest pitch allowed. Type: Int
     * @param pitchClass Note wanted. Type: Int
     * @return The first one from there up. Type: Int
     */
    private fun above(midiNumber: Int, pitchClass: Int): Int = midiNumber + (pitchClass - midiNumber).mod(PITCH_CLASSES)

    /**
     * @param midiNumber A pitch. Type: Int
     * @param pitchClass Note wanted. Type: Int
     * @return It above low roots and below higher ones, so the hand stays put. Type: Int
     */
    private fun near(midiNumber: Int, pitchClass: Int): Int {
        val higher = above(midiNumber, pitchClass)
        return if (midiNumber < HIGH_ROOT_MIDI) higher else maxOf(higher - PITCH_CLASSES, above(LOWEST_MIDI, pitchClass))
    }

    private companion object {
        const val LOWEST_MIDI = 28

        /** From B up, the fifth below is nearer. */
        const val HIGH_ROOT_MIDI = 35
        const val PITCH_CLASSES = 12
        const val WALTZ_BEATS = 3
        const val THIRD = 1
        const val FIFTH = 2
    }
}
