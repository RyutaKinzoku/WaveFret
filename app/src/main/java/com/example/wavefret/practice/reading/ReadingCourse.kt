package com.example.wavefret.practice.reading

import kotlin.random.Random

/**
 * Asks for written notes one at a time. A row of notes read right at the
 * first try unlocks the next level.
 *
 * @param level Where to start. Type: ReadingLevel
 * @param random Picks the notes; seeded in tests. Type: Random
 */
class ReadingCourse(level: ReadingLevel = ReadingLevel.OPEN_STRINGS, private val random: Random = Random.Default) {

    /** Notes being asked for. Type: ReadingLevel */
    var level: ReadingLevel = level
        private set

    /** Notes in a row read right at the first try. Type: Int */
    var streak = 0
        private set

    /** Whether the latest answer opened a new level. Type: Boolean */
    var hasJustUnlocked = false
        private set
    private var target: Int? = null
    private var isFirstTry = true

    /** @return The next note to read, never the same as the one before, as a MIDI note number. Type: Int */
    fun next(): Int {
        isFirstTry = true
        hasJustUnlocked = false
        return level.notes.filter { it != target }.random(random).also { target = it }
    }

    /**
     * @param midiNumber Note the player played. Type: Int
     * @return How it compares with the written one. Type: ReadingAnswer
     */
    fun play(midiNumber: Int): ReadingAnswer {
        val written = checkNotNull(target) { "Ask for a note first" }
        if (midiNumber != written) {
            giveUp()
            return when {
                (midiNumber - written).mod(SEMITONES_PER_OCTAVE) == 0 -> ReadingAnswer.WRONG_OCTAVE
                written > midiNumber -> ReadingAnswer.HIGHER_THAN_PLAYED
                else -> ReadingAnswer.LOWER_THAN_PLAYED
            }
        }
        if (isFirstTry) streak++
        isFirstTry = false
        if (streak == NOTES_TO_UNLOCK && level != ReadingLevel.entries.last()) {
            level = ReadingLevel.entries[level.ordinal + 1]
            streak = 0
            hasJustUnlocked = true
        }
        return ReadingAnswer.RIGHT
    }

    /** The player asked where the note is: it no longer counts as read. */
    fun giveUp() {
        isFirstTry = false
        streak = 0
    }

    companion object {
        /** Notes in a row that open the next level. */
        const val NOTES_TO_UNLOCK = 8
        private const val SEMITONES_PER_OCTAVE = 12
    }
}
