package com.example.wavefret.practice.showpiece

import com.example.wavefret.practice.progression.PracticeMode

/**
 * The steps from never having seen a riff to playing it for someone. Help
 * is taken away one piece at a time; only the last step, without the tab,
 * proves the player can really do it.
 *
 * @property practiceMode How the step is practised. Type: PracticeMode
 * @property tempoShare Share of the riff's tempo it is played at. Type: Double
 * @property passPercent Score that completes it. Type: Int
 * @property hidesTab Whether the player has to remember the notes. Type: Boolean
 */
enum class ShowStep(val practiceMode: PracticeMode, val tempoShare: Double, val passPercent: Int, val hidesTab: Boolean = false) {
    /** Find every note, in the player's own time. Getting to the end is enough. */
    NOTES(PracticeMode.WAIT, tempoShare = 1.0, passPercent = 0),

    /** Play it in time, slowly. */
    SLOWLY(PracticeMode.TEMPO, tempoShare = 0.7, passPercent = 80),

    /** Play it at its real speed. */
    FULL_SPEED(PracticeMode.TEMPO, tempoShare = 1.0, passPercent = 85),

    /** Play it at its real speed without the tab. */
    FROM_MEMORY(PracticeMode.TEMPO, tempoShare = 1.0, passPercent = 85, hidesTab = true)
}
