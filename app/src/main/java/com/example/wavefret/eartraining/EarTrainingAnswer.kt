package com.example.wavefret.eartraining

/**
 * What happened when the player answered a question.
 *
 * @property isCorrect True if they named the right note. Type: Boolean
 * @property targetMidi The right note, to show after a wrong answer. Type: Int
 * @property leveledUp True if this answer moved them up a level. Type: Boolean
 */
data class EarTrainingAnswer(
    val isCorrect: Boolean,
    val targetMidi: Int,
    val leveledUp: Boolean
)
