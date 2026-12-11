package com.example.wavefret.eartraining

import kotlin.random.Random

/**
 * Trains the ear to recognize notes by relative pitch: each question plays
 * the open E string, then a mystery note, and the player picks its name.
 * It starts with three nearby notes and moves up a level, with more notes
 * and more names to choose from, after every five right answers in a row.
 *
 * @property random Picks the questions; seeded in tests. Type: Random
 */
class EarTrainingQuiz(private val random: Random = Random.Default) {

    /** Current level. Type: EarTrainingLevel */
    var level: EarTrainingLevel = EarTrainingLevel.NEAR_OPEN_E
        private set

    /** Right answers in a row. Type: Int */
    var streak: Int = 0
        private set

    /** Right answers so far. Type: Int */
    var correctCount: Int = 0
        private set

    /** Questions answered so far. Type: Int */
    var answeredCount: Int = 0
        private set

    private var currentQuestion: EarTrainingQuestion? = null

    /** @return A new question at the current level. Type: EarTrainingQuestion */
    fun nextQuestion(): EarTrainingQuestion {
        val targetMidi = level.notes.random(random)
        val otherChoices = level.notes.filter { it != targetMidi }.shuffled(random).take(level.choiceCount - 1)
        return EarTrainingQuestion(OPEN_E_MIDI, targetMidi, (otherChoices + targetMidi).sorted())
            .also { currentQuestion = it }
    }

    /**
     * @param chosenMidi Note the player picked, as a MIDI number. Type: Int
     * @return Whether it was right, the right note, and whether the level went up. Type: EarTrainingAnswer
     * @throws IllegalStateException If no question was asked.
     */
    fun answer(chosenMidi: Int): EarTrainingAnswer {
        val question = checkNotNull(currentQuestion) { "Ask a question before answering" }
        val isCorrect = chosenMidi == question.targetMidi
        answeredCount++
        var leveledUp = false
        if (isCorrect) {
            correctCount++
            streak++
            if (streak % LEVEL_UP_STREAK == 0 && level.next() != level) {
                level = level.next()
                leveledUp = true
            }
        } else {
            streak = 0
        }
        return EarTrainingAnswer(isCorrect, question.targetMidi, leveledUp)
    }

    private companion object {
        const val OPEN_E_MIDI = 28
        const val LEVEL_UP_STREAK = 5
    }
}
