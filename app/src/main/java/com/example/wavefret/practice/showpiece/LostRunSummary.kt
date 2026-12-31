package com.example.wavefret.practice.showpiece

import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import com.example.wavefret.R
import com.google.android.material.button.MaterialButton

/** Rewords the end card of a run that fell apart without the tab: why the score is so low, and what helps now. */
object LostRunSummary {

    /**
     * @param sheetView The end card, already filled in. Type: View
     * @param lostRun What helps. Type: LostRun
     * @param nextName What the day goes on with, or null when it is done. Type: String?
     * @param onNext Opens what the main button offers. Type: () -> Unit
     * @param onRunAgain Plays the song again. Type: () -> Unit
     * @return Unit
     */
    fun bind(sheetView: View, lostRun: LostRun, nextName: String?, onNext: () -> Unit, onRunAgain: () -> Unit) {
        val resources = sheetView.resources
        sheetView.findViewById<TextView>(R.id.practiceSummaryRatingTextView).setText(R.string.lost_headline)
        val advice = when (lostRun) {
            LostRun.MEMORIZE -> R.string.lost_memorize
            LostRun.SLOWER -> R.string.lost_slower
            LostRun.ENOUGH -> R.string.lost_enough
        }
        sheetView.findViewById<TextView>(R.id.practiceSummaryMessageTextView).text =
            listOf(R.string.lost_message, advice).joinToString("\n", transform = resources::getString)
        // The advice says it already
        sheetView.findViewById<View>(R.id.practiceSummaryDailyTextView).isVisible = false
        sheetView.findViewById<MaterialButton>(R.id.practiceSummaryNextButton).apply {
            text = when {
                lostRun == LostRun.MEMORIZE -> resources.getString(R.string.memorize_open)
                lostRun == LostRun.SLOWER -> resources.getString(R.string.summary_try_again)
                nextName == null -> resources.getString(R.string.daily_done_button)
                else -> resources.getString(R.string.daily_next, nextName)
            }
            setOnClickListener { if (lostRun == LostRun.SLOWER) onRunAgain() else onNext() }
        }
        sheetView.findViewById<MaterialButton>(R.id.practiceSummaryTryAgainButton).apply {
            isVisible = lostRun != LostRun.SLOWER
            setText(R.string.summary_try_again)
            setOnClickListener { onRunAgain() }
        }
    }
}
