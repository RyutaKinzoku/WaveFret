package com.example.wavefret.eartraining

/**
 * One ear-training question: the reference note is played, then the
 * mystery note, and the player names the mystery note.
 *
 * @property referenceMidi Note played first, as a MIDI number. Type: Int
 * @property targetMidi Note to recognize, as a MIDI number. Type: Int
 * @property choiceMidis Notes offered as answers, low to high, the target among them. Type: List<Int>
 */
data class EarTrainingQuestion(
    val referenceMidi: Int,
    val targetMidi: Int,
    val choiceMidis: List<Int>
)
