package com.example.wavefret.eartraining

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class EarTrainingQuizTest {

    private val openE = 28

    private fun quiz() = EarTrainingQuiz(Random(42))

    /** Answers the next question right. */
    private fun EarTrainingQuiz.answerRight(): EarTrainingAnswer = answer(nextQuestion().targetMidi)

    @Test
    fun everyQuestionStartsFromTheOpenEString() {
        assertEquals(openE, quiz().nextQuestion().referenceMidi)
    }

    @Test
    fun theFirstLevelAsksForNotesNearTheOpenEStringWithThreeChoices() {
        val quiz = quiz()

        repeat(20) {
            val question = quiz.nextQuestion()
            assertTrue(question.targetMidi in 28..33)
            assertEquals(3, question.choiceMidis.size)
            assertTrue(question.targetMidi in question.choiceMidis)
            assertEquals(question.choiceMidis.sorted().distinct(), question.choiceMidis)
            quiz.answer(question.choiceMidis.first { it != question.targetMidi })
        }
    }

    @Test
    fun aRightAnswerScoresAndBuildsTheStreak() {
        val quiz = quiz()

        val answer = quiz.answerRight()

        assertTrue(answer.isCorrect)
        assertEquals(1, quiz.correctCount)
        assertEquals(1, quiz.streak)
    }

    @Test
    fun aWrongAnswerResetsTheStreakAndTellsTheRightNote() {
        val quiz = quiz()
        quiz.answerRight()
        val question = quiz.nextQuestion()

        val answer = quiz.answer(question.choiceMidis.first { it != question.targetMidi })

        assertFalse(answer.isCorrect)
        assertEquals(question.targetMidi, answer.targetMidi)
        assertEquals(0, quiz.streak)
        assertEquals(2, quiz.answeredCount)
    }

    @Test
    fun fiveRightInARowMovesUpALevelWithMoreNotesAndChoices() {
        val quiz = quiz()
        val answers = List(5) { quiz.answerRight() }

        val question = quiz.nextQuestion()

        assertTrue(answers.last().leveledUp)
        assertEquals(EarTrainingLevel.WIDER_RANGE, quiz.level)
        assertEquals(5, question.choiceMidis.size)
    }

    @Test
    fun theTopLevelOffersAllTwelveNotes() {
        val quiz = quiz()
        repeat(10) { quiz.answerRight() }

        assertEquals(EarTrainingLevel.ALL_TWELVE_NOTES, quiz.level)
        assertEquals((28..39).toList(), quiz.nextQuestion().choiceMidis)
    }

    @Test
    fun aPlayedNoteCountsInAnyOctave() {
        val quiz = quiz()
        val question = quiz.nextQuestion()

        val answer = quiz.answerPlayed(question.targetMidi + 12)

        assertTrue(answer.isCorrect)
        assertEquals(1, quiz.correctCount)
    }

    @Test
    fun onlyTheFirstPlayedNoteCountsButTheRightNoteIsStillRecognised() {
        val quiz = quiz()
        val question = quiz.nextQuestion()

        quiz.answerPlayed(question.targetMidi + 1)
        val secondTry = quiz.answerPlayed(question.targetMidi)

        assertTrue(secondTry.isCorrect)
        assertEquals(1, quiz.answeredCount)
        assertEquals(0, quiz.correctCount)
        assertEquals(0, quiz.streak)
    }

    @Test
    fun showingTheNoteBeforePlayingCountsAsWrong() {
        val quiz = quiz()
        quiz.answerRight()
        val question = quiz.nextQuestion()

        val revealed = quiz.reveal()

        assertEquals(question.targetMidi, revealed.targetMidi)
        assertFalse(revealed.isCorrect)
        assertEquals(2, quiz.answeredCount)
        assertEquals(0, quiz.streak)
    }

    @Test
    fun showingTheNoteAfterPlayingItRightDoesNotCountAgain() {
        val quiz = quiz()
        val question = quiz.nextQuestion()
        quiz.answerPlayed(question.targetMidi)

        quiz.reveal()

        assertEquals(1, quiz.answeredCount)
        assertEquals(1, quiz.correctCount)
    }
}
