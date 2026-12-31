package com.example.wavefret.practice.showpiece

import com.example.wavefret.practice.progression.PracticeMode

/**
 * The steps from never having seen a riff to playing it for someone. Help
 * is taken away one piece at a time; only the last step, without the tab,
 * proves the player can really do it.
 *
 * Each step in time takes three good runs, because one can be luck, and
 * its runs speed up a little at a time.
 *
 * @property practiceMode How the step is practised. Type: PracticeMode
 * @property tempoShares Share of the riff's tempo for each good run it takes. Type: List<Double>
 * @property passPercent Score that makes a run a good one. Type: Int
 * @property hidesTab Whether the player has to remember the notes. Type: Boolean
 */
enum class ShowStep(val practiceMode: PracticeMode, private val tempoShares: List<Double>, val passPercent: Int, val hidesTab: Boolean = false) {
    /** Find every note, in the player's own time. Getting to the end once is enough. */
    NOTES(PracticeMode.WAIT, tempoShares = listOf(1.0), passPercent = 0),

    /** Play it in time, slowly. */
    SLOWLY(PracticeMode.TEMPO, tempoShares = listOf(0.6, 0.7, 0.7), passPercent = 80),

    /** Work up to its real speed. */
    FULL_SPEED(PracticeMode.TEMPO, tempoShares = listOf(0.8, 0.9, 1.0), passPercent = 85),

    /** Play it without the tab, up to its real speed: from phrases without a clock, that at once is too big a jump. */
    FROM_MEMORY(PracticeMode.TEMPO, tempoShares = listOf(0.7, 0.85, 1.0), passPercent = 85, hidesTab = true);

    /** Good runs it takes. Type: Int */
    val goodRunsNeeded: Int get() = tempoShares.size

    /**
     * @param goodRuns Good runs so far. Type: Int
     * @return Share of the riff's tempo to play the next one at. Type: Double
     */
    fun tempoShareAfter(goodRuns: Int): Double = tempoShares[goodRuns.coerceIn(tempoShares.indices)]
}
