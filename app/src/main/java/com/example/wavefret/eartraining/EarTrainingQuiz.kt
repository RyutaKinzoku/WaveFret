package com.example.wavefret.eartraining

import kotlin.random.Random

/**
 * Trains the ear to recognize notes by relative pitch: each question plays
 * the open E string, then a mystery note, and the player picks its name
 * or plays it back on the bass. Only the first answer to a question
 * counts; later tries are still told whether they are right.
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
    private var isCurrentQuestionScored = false

    /** @return A new question at the current level. Type: EarTrainingQuestion */
    fun nextQuestion(): EarTrainingQuestion {
        val targetMidi = level.notes.random(random)
        val otherChoices = level.notes.filter { it != targetMidi }.shuffled(random).take(level.choiceCount - 1)
        return EarTrainingQuestion(OPEN_E_MIDI, targetMidi, (otherChoices + targetMidi).sorted())
            .also {
                currentQuestion = it
                isCurrentQuestionScored = false
            }
    }

    /**
     * @param chosenMidi Note the player picked, as a MIDI number. Type: Int
     * @return Whether it was right, the right note, and whether the level went up. Type: EarTrainingAnswer
     * @throws IllegalStateException If no question was asked.
     */
    fun answer(chosenMidi: Int): EarTrainingAnswer {
        val question = askedQuestion()
        return scoreFirstAnswer(question, chosenMidi == question.targetMidi)
    }

    /**
     * @param playedMidi Note the player played on the bass, as a MIDI number. Type: Int
     * @return Whether it is the mystery note in any octave, the right note, and whether the level went up. Type: EarTrainingAnswer
     * @throws IllegalStateException If no question was asked.
     */
    fun answerPlayed(playedMidi: Int): EarTrainingAnswer {
        val question = askedQuestion()
        return scoreFirstAnswer(question, Math.floorMod(playedMidi - question.targetMidi, SEMITONES_PER_OCTAVE) == 0)
    }

    /**
     * Gives the answer away; it counts as wrong if the question was not answered yet.
     *
     * @return The right note. Type: EarTrainingAnswer
     * @throws IllegalStateException If no question was asked.
     */
    fun reveal(): EarTrainingAnswer = scoreFirstAnswer(askedQuestion(), isCorrect = false)

    /** @return The question being answered. Type: EarTrainingQuestion */
    private fun askedQuestion(): EarTrainingQuestion = checkNotNull(currentQuestion) { "Ask a question before answering" }

    /**
     * @param question The question being answered. Type: EarTrainingQuestion
     * @param isCorrect Whether this answer is right. Type: Boolean
     * @return The answer, scored if it is the question's first. Type: EarTrainingAnswer
     */
    private fun scoreFirstAnswer(question: EarTrainingQuestion, isCorrect: Boolean): EarTrainingAnswer {
        if (isCurrentQuestionScored) return EarTrainingAnswer(isCorrect, question.targetMidi, leveledUp = false)
        isCurrentQuestionScored = true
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
        const val SEMITONES_PER_OCTAVE = 12
    }
}
