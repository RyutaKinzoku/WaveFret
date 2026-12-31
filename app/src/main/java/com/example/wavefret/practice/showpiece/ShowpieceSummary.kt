package com.example.wavefret.practice.showpiece

import android.view.View
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import com.example.wavefret.R
import com.example.wavefret.practice.ShownNames
import com.google.android.material.button.MaterialButton

/**
 * Rewords the practice summary for a riff learned step by step: what
 * changed, the player's own numbers as proof, and the one thing to do next.
 */
object ShowpieceSummary {

    /**
     * @param sheetView The practice summary's contents. Type: View
     * @param result The riff after the run and what changed. Type: ShowpieceResult
     * @param onNextStep Moves on to the next step. Type: () -> Unit
     * @param onRunAgain Plays the same step again. Type: () -> Unit
     * @param onDone Leaves a riff the player can play. Type: () -> Unit
     * @param onMemorize Memorizes it, if that comes next; playing on with the tab stays a choice. Type: (() -> Unit)?
     * @return Unit
     */
    fun bind(sheetView: View, result: ShowpieceResult, onNextStep: () -> Unit, onRunAgain: () -> Unit, onDone: () -> Unit, onMemorize: (() -> Unit)? = null) {
        val (piece, outcome) = result
        val resources = sheetView.resources
        sheetView.findViewById<TextView>(R.id.practiceSummaryRatingTextView).text =
            ShowpieceTexts.headlineFor(resources, piece, ShownNames.of(resources, piece.title), outcome)
        sheetView.findViewById<TextView>(R.id.practiceSummaryMessageTextView).apply {
            isVisible = true
            text = ShowpieceTexts.messageFor(resources, piece, outcome)
        }
        sheetView.findViewById<View>(R.id.practiceSummaryBadgeGroup).isVisible = false
        val againButton = sheetView.findViewById<MaterialButton>(R.id.practiceSummaryTryAgainButton)
        againButton.isVisible = piece.isReady
        againButton.setOnClickListener { onRunAgain() }
        val nextButton = sheetView.findViewById<MaterialButton>(R.id.practiceSummaryNextButton)
        when {
            onMemorize != null -> {
                bindNext(nextButton, R.string.memorize_open, onMemorize)
                againButton.isVisible = true
                againButton.setText(R.string.show_play_again)
            }
            piece.isReady -> bindNext(nextButton, R.string.summary_done, onDone)
            outcome == ShowpieceOutcome.STEP_DONE || outcome == ShowpieceOutcome.UNSTUCK ->
                bindNext(nextButton, R.string.show_next_step, onNextStep)
            outcome in setOf(ShowpieceOutcome.GOOD_RUN, ShowpieceOutcome.UNEVEN, ShowpieceOutcome.MISSED_SOME) -> bindNext(nextButton, R.string.show_play_again, onRunAgain)
            else -> bindNext(nextButton, R.string.summary_try_again, onRunAgain)
        }
    }

    /**
     * @param result The riff after the run and what changed. Type: ShowpieceResult
     * @param isMemorizedNext Whether phrases are missing at the last step. Type: Boolean
     * @return Whether the notes come next: after a good run with none memorized yet, before the last step with
     *   some missing, or once a known riff was forgotten. Type: Boolean
     */
    fun leadsToMemorizing(result: ShowpieceResult, isMemorizedNext: Boolean): Boolean = result.outcome == ShowpieceOutcome.FORGOTTEN ||
        result.outcome == ShowpieceOutcome.STEP_DONE && isMemorizedNext ||
        result.outcome in setOf(ShowpieceOutcome.GOOD_RUN, ShowpieceOutcome.STEP_DONE) && result.piece.canBeMemorized && result.piece.memorizedPhrases.isEmpty()

    /**
     * @param button The one thing to do next. Type: MaterialButton
     * @param label What it says. Type: Int
     * @param onClick What it does. Type: () -> Unit
     * @return Unit
     */
    private fun bindNext(button: MaterialButton, @StringRes label: Int, onClick: () -> Unit) {
        button.setText(label)
        button.setOnClickListener { onClick() }
    }
}
