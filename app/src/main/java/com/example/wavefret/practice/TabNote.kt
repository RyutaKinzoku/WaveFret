package com.example.wavefret.practice

import com.example.wavefret.common.music.BassString
import com.example.wavefret.common.music.BassTuning
import com.example.wavefret.common.music.fretFrequencyHz

/**
 * One note of a tab: which string to play and at which fret. Strings are
 * indexed low to high, matching [BassTuning.strings] ordering, so the same
 * tab can be resolved against any tuning.
 *
 * @property stringIndex Zero-based string index, 0 being the lowest string. Type: Int
 * @property fret Fret number, 0 being the open string. Type: Int
 * @property chordTones Notes plucked together with it, each on a higher string than the one before. Type: List<TabNote>
 * @property notation What is written on it. Type: Notation
 * @property arrival How it is reached without a pluck, as written; [Exercise.arrivalAt] says whether it can be. Type: Arrival?
 */
data class TabNote(
    val stringIndex: Int,
    val fret: Int,
    val chordTones: List<TabNote> = emptyList(),
    val arrival: Arrival? = null,
    val notation: Notation = Notation()
) {
    init {
        require(stringIndex >= 0) { "String index must not be negative, was $stringIndex" }
        require(fret >= 0) { "Fret must not be negative, was $fret" }
        require(chordTones.none { it.isChord }) { "The notes of a chord are single notes" }
        require((listOf(stringIndex) + chordTones.map { it.stringIndex }).zipWithNext().all { (lower, higher) -> lower < higher }) {
            "Each note of a chord needs its own string, lowest first"
        }
    }

    /** Whether several strings are plucked at once. Type: Boolean */
    val isChord: Boolean get() = chordTones.isNotEmpty()

    /** Every note to pluck, lowest string first. Type: List<TabNote> */
    val allTones: List<TabNote>
        get() = listOf(TabNote(stringIndex, fret, notation = if (NoteMark.HARMONIC in marks) HARMONIC else Notation())) + chordTones

    /** The marks that can be played here; a harmonic moved to another fret is just that fret. Type: Set<NoteMark> */
    val marks: Set<NoteMark> get() = if (notation.marks.isEmpty()) emptySet() else notation.marks.filterTo(mutableSetOf()) { it.canBeOn(this) }

    /** Whether it only clicks, without a pitch to listen for. Type: Boolean */
    val isDead: Boolean get() = NoteMark.DEAD in marks

    /**
     * @param index Zero-based string index. Type: Int
     * @return Whether that string is plucked. Type: Boolean
     */
    fun usesString(index: Int): Boolean = allTones.any { it.stringIndex == index }

    /**
     * @param tuning Tuning the tab is played in. Type: BassTuning
     * @return The pitch this note should sound at, in Hz. Type: Double
     */
    fun expectedFrequencyHz(tuning: BassTuning): Double {
        val openHz = stringIn(tuning).frequencyHz
        if (NoteMark.HARMONIC in marks) return openHz * NoteMark.HARMONIC_MULTIPLES.getValue(fret)
        return fretFrequencyHz(openHz, fret)
    }

    /**
     * @param tuning Tuning the tab is played in. Type: BassTuning
     * @return Pitches plucked together with this one, in Hz; none for a single note. Type: List<Double>
     */
    fun chordHz(tuning: BassTuning): List<Double> = chordTones.map { it.expectedFrequencyHz(tuning) }

    /**
     * @param tuning Tuning the tab is played in. Type: BassTuning
     * @return Display name of the string this note is played on. Type: String
     */
    fun stringName(tuning: BassTuning): String = stringIn(tuning).name

    /**
     * @param tuning Tuning to look the string up in. Type: BassTuning
     * @return The string this note is played on. Type: BassString
     */
    private fun stringIn(tuning: BassTuning): BassString {
        require(stringIndex < tuning.strings.size) {
            "String index $stringIndex is outside the ${tuning.strings.size}-string ${tuning.name} tuning"
        }
        return tuning.strings[stringIndex]
    }

    private companion object {
        val HARMONIC = Notation(marks = setOf(NoteMark.HARMONIC))
    }
}
