package com.example.wavefret.practice.showpiece

import android.content.res.Resources
import androidx.annotation.StringRes
import com.example.wavefret.R
import com.example.wavefret.practice.Exercise

/** Puts the steps of learning a riff into words. */
object ShowpieceTexts {

    /**
     * @param step A step. Type: ShowStep
     * @return Its short name. Type: Int
     */
    @StringRes
    fun nameOf(step: ShowStep): Int = when (step) {
        ShowStep.NOTES -> R.string.show_step_notes
        ShowStep.SLOWLY -> R.string.show_step_slowly
        ShowStep.FULL_SPEED -> R.string.show_step_full_speed
        ShowStep.FROM_MEMORY -> R.string.show_step_from_memory
    }

    /**
     * @param attempt The run about to start. Type: ShowpieceAttempt
     * @return What to do in it. Type: Int
     */
    @StringRes
    fun helpFor(attempt: ShowpieceAttempt): Int = when {
        attempt.piece.isStuck -> R.string.show_help_stuck
        attempt.step == ShowStep.NOTES -> R.string.show_help_notes
        attempt.step == ShowStep.SLOWLY -> R.string.show_help_slowly
        attempt.step == ShowStep.FULL_SPEED -> R.string.show_help_full_speed
        else -> R.string.show_help_from_memory
    }

    /**
     * @param resources The app's resources. Type: Resources
     * @param piece The riff after the run. Type: Showpiece
     * @param title The riff's title as shown. Type: String
     * @param outcome What the run changed. Type: ShowpieceOutcome
     * @return A headline for it. Type: String
     */
    fun headlineFor(resources: Resources, piece: Showpiece, title: String, outcome: ShowpieceOutcome): String = when (outcome) {
        ShowpieceOutcome.STEP_DONE -> resources.getString(R.string.show_headline_step_done, piece.stepsDone, ShowStep.entries.size)
        ShowpieceOutcome.NOT_YET -> resources.getString(R.string.show_headline_not_yet)
        ShowpieceOutcome.STUCK -> resources.getString(R.string.show_headline_stuck)
        ShowpieceOutcome.UNSTUCK -> resources.getString(R.string.show_headline_unstuck)
        ShowpieceOutcome.READY -> resources.getString(R.string.show_headline_ready, title)
        ShowpieceOutcome.STILL_READY -> resources.getString(R.string.show_headline_still_ready)
    }

    /**
     * @param resources The app's resources. Type: Resources
     * @param piece The riff after the run. Type: Showpiece
     * @param outcome What the run changed. Type: ShowpieceOutcome
     * @return What it means, with the player's own numbers as proof where there are any. Type: String
     */
    fun messageFor(resources: Resources, piece: Showpiece, outcome: ShowpieceOutcome): String {
        val first = piece.firstPercent
        val best = piece.bestPercent
        val proof = if (first != null && best != null && best > first) resources.getString(R.string.show_proof, first, best) else null
        val message = when (outcome) {
            ShowpieceOutcome.STEP_DONE -> piece.nextStep?.let { resources.getString(R.string.show_message_step_done, resources.getString(nameOf(it))) }
            ShowpieceOutcome.NOT_YET -> resources.getString(R.string.show_message_not_yet)
            ShowpieceOutcome.STUCK -> resources.getString(R.string.show_message_stuck)
            ShowpieceOutcome.UNSTUCK -> resources.getString(R.string.show_message_unstuck)
            ShowpieceOutcome.READY -> resources.getString(R.string.show_message_ready)
            ShowpieceOutcome.STILL_READY -> resources.getString(R.string.show_message_still_ready)
        }
        return listOfNotNull(message, proof).joinToString("\n")
    }

    /**
     * @param resources The app's resources. Type: Resources
     * @param lesson A riff. Type: Exercise
     * @return Where its first note is, the one thing worth a reminder. Type: String
     */
    fun startOf(resources: Resources, lesson: Exercise): String {
        val note = lesson.notes.first()
        val stringName = note.stringName(lesson.tuning)
        return if (note.fret == 0) resources.getString(R.string.show_starts_open, stringName)
        else resources.getString(R.string.show_starts_on, stringName, note.fret)
    }
}
