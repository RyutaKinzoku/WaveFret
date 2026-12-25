package com.example.wavefret.practice.jam

import com.example.wavefret.practice.TabNote

/**
 * A place on the neck relative to a riff's home note. In standard tuning a
 * shape sounds the same wherever it is moved, so one list serves every key.
 *
 * @property strings Strings up from the home note (negative for down). Type: Int
 * @property frets Frets up from the home note (negative for down). Type: Int
 */
data class Interval(val strings: Int, val frets: Int) {

    /**
     * @param home The home note. Type: TabNote
     * @return The place it names, or null if it is off the neck. Type: TabNote?
     */
    fun from(home: TabNote): TabNote? {
        val stringIndex = home.stringIndex + strings
        val fret = home.fret + frets
        return if (stringIndex in 0 until STRING_COUNT && fret >= 0) TabNote(stringIndex, fret) else null
    }

    private companion object {
        const val STRING_COUNT = 4
    }
}

/**
 * The ingredients of riffs that practise one skill.
 *
 * @property homes Home notes to start from. Type: List<TabNote>
 * @property shape Places the riff may use, the home note included. Type: List<Interval>
 * @property featured Places other than home of which every riff uses at least one: what the skill is about. Type: List<Interval>
 * @property rhythms One-bar rhythms: "x" starts a note on that half beat. Type: List<String>
 * @property quality The chord behind it. Type: ChordQuality
 * @property movesUpAString True if the second row plays the same shape one string up, over the next chord. Type: Boolean
 */
data class RiffRecipe(
    val homes: List<TabNote>,
    val shape: List<Interval>,
    val featured: List<Interval>,
    val rhythms: List<String>,
    val quality: ChordQuality = ChordQuality.MINOR_SEVENTH,
    val movesUpAString: Boolean = false
) {
    companion object {
        private val HOME = Interval(0, 0)
        private val FOURTH = Interval(1, 0)
        private val FOURTH_BELOW = Interval(-1, 0)
        private val MINOR_THIRD = Interval(0, 3)
        private val MINOR_SIXTH = Interval(1, 3)
        private val SEVENTH_BELOW = Interval(-1, 3)
        private val MAJOR_THIRD = Interval(1, -1)
        private val MAJOR_SIXTH = Interval(2, -1)
        private val FLAT_FIFTH = Interval(1, 1)
        private val FIFTH = Interval(1, 2)
        private val SEVENTH = Interval(2, 0)
        private val OCTAVE = Interval(2, 2)

        private val OPEN_HOMES = listOf(TabNote(0, 0), TabNote(1, 0))
        private val OPEN_SHAPE = listOf(HOME, FOURTH, FOURTH_BELOW)
        private val PENTATONIC = listOf(HOME, MINOR_THIRD, FOURTH, FIFTH, SEVENTH, OCTAVE)

        private val ON_THE_BEAT = listOf("x.x.x.x.", "x.x.x...", "x...x.x.", "x.x...x.", "x...x...")
        private val WITH_GAPS = listOf("xx..x...", "xx..xx..", "x.x.xx..", "x.xx....", "xx....x.", "x...xx..")
        private val SYNCOPATED = listOf("x..x..x.", "x..xx.x.", "x.xx.xx.", "x..x.x..", "xx.x..x.", "x..xx...")
        private val RUNNING = listOf("xxxxxxxx", "xxxxxxx.", "xxxx.xxx", "x.xxxxxx", "xxx.xxxx")

        private val RECIPES = mapOf(
            JamSkill.OPEN_STRINGS to RiffRecipe(OPEN_HOMES, OPEN_SHAPE, OPEN_SHAPE.drop(1), ON_THE_BEAT),
            JamSkill.SILENCE to RiffRecipe(OPEN_HOMES, OPEN_SHAPE, OPEN_SHAPE.drop(1), WITH_GAPS),
            JamSkill.THIRD_FRET to RiffRecipe(
                OPEN_HOMES, OPEN_SHAPE + listOf(MINOR_THIRD, MINOR_SIXTH, SEVENTH_BELOW), listOf(MINOR_THIRD, SEVENTH_BELOW), ON_THE_BEAT + WITH_GAPS
            ),
            JamSkill.SECOND_FRET to RiffRecipe(OPEN_HOMES, PENTATONIC, listOf(FIFTH, OCTAVE), ON_THE_BEAT + WITH_GAPS),
            JamSkill.OFF_BEAT to RiffRecipe(OPEN_HOMES, PENTATONIC + SEVENTH_BELOW, PENTATONIC.drop(1), SYNCOPATED),
            JamSkill.OCTAVES to RiffRecipe(
                listOf(TabNote(0, 0), TabNote(1, 0), TabNote(0, 3), TabNote(0, 5)), listOf(HOME, OCTAVE, SEVENTH, FIFTH), listOf(OCTAVE),
                WITH_GAPS + SYNCOPATED
            ),
            JamSkill.MOVING_SHAPES to RiffRecipe(
                listOf(TabNote(0, 3), TabNote(0, 5)), listOf(HOME, MINOR_THIRD, FOURTH, FIFTH, SEVENTH), listOf(FIFTH, SEVENTH),
                WITH_GAPS + SYNCOPATED, movesUpAString = true
            ),
            JamSkill.UP_THE_NECK to RiffRecipe(
                listOf(TabNote(0, 5), TabNote(0, 7), TabNote(0, 8), TabNote(1, 5), TabNote(1, 7)), PENTATONIC + SEVENTH_BELOW, PENTATONIC.drop(1),
                WITH_GAPS + SYNCOPATED
            ),
            JamSkill.RUNNING_EIGHTHS to RiffRecipe(
                listOf(TabNote(0, 0), TabNote(1, 0), TabNote(0, 5), TabNote(1, 5)), PENTATONIC, PENTATONIC.drop(1), RUNNING
            ),
            JamSkill.WALKING to RiffRecipe(
                listOf(TabNote(0, 3), TabNote(0, 5), TabNote(0, 7), TabNote(1, 3), TabNote(1, 5)), listOf(HOME, MAJOR_THIRD, FIFTH, Interval(1, 4), OCTAVE), listOf(MAJOR_THIRD),
                listOf("x.x.x.x."), ChordQuality.DOMINANT_SEVENTH, movesUpAString = true
            ),
            JamSkill.MAJOR_SOUND to RiffRecipe(
                listOf(TabNote(0, 3), TabNote(0, 5), TabNote(1, 3), TabNote(1, 5)), listOf(HOME, MAJOR_THIRD, FOURTH, FIFTH, MAJOR_SIXTH, OCTAVE),
                listOf(MAJOR_THIRD), WITH_GAPS + SYNCOPATED, ChordQuality.DOMINANT_SEVENTH
            ),
            JamSkill.BLUE_NOTE to RiffRecipe(
                listOf(TabNote(0, 3), TabNote(0, 5), TabNote(0, 7), TabNote(1, 5)), PENTATONIC + FLAT_FIFTH, listOf(FLAT_FIFTH), WITH_GAPS + SYNCOPATED
            ),
            JamSkill.DISCO_OCTAVES to RiffRecipe(
                listOf(TabNote(0, 0), TabNote(1, 0), TabNote(0, 3), TabNote(0, 5), TabNote(1, 3)), listOf(HOME, FIFTH, SEVENTH, OCTAVE), listOf(OCTAVE), RUNNING
            ),
            JamSkill.DRIVING_CHANGES to RiffRecipe(
                listOf(TabNote(0, 3), TabNote(0, 5), TabNote(0, 7)), listOf(HOME, MINOR_THIRD, FOURTH, FIFTH, SEVENTH), listOf(FIFTH, SEVENTH),
                RUNNING, movesUpAString = true
            ),
            JamSkill.FULL_SPEED to RiffRecipe(
                listOf(TabNote(0, 7), TabNote(0, 8), TabNote(0, 9), TabNote(1, 5), TabNote(1, 7)), PENTATONIC + FLAT_FIFTH + SEVENTH_BELOW,
                PENTATONIC.drop(1) + FLAT_FIFTH, RUNNING
            )
        )

        /**
         * @param skill A skill. Type: JamSkill
         * @return The ingredients of its riffs. Type: RiffRecipe
         */
        fun of(skill: JamSkill): RiffRecipe = RECIPES.getValue(skill)
    }
}
