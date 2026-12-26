package com.example.wavefret.practice.daily

import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import com.example.wavefret.R
import com.google.android.material.button.MaterialButton

/** Adds the day to a run's end card: what the run finished, and what comes next. */
object DailySummary {

    /**
     * @param sheetView The card, already showing how the run went. Type: View
     * @param line What the run changed about the day, or null for nothing. Type: String?
     * @param nextName What to go on with, or null to keep the card's own buttons. Type: String?
     * @param isDayDone True if the run finished the day. Type: Boolean
     * @param onNext Opens the next part. Type: () -> Unit
     * @param onRunAgain Plays the same thing again. Type: () -> Unit
     * @param onDone Closes the screen. Type: () -> Unit
     * @return Unit
     */
    fun bind(sheetView: View, line: String?, nextName: String?, isDayDone: Boolean, onNext: () -> Unit, onRunAgain: () -> Unit, onDone: () -> Unit) {
        sheetView.findViewById<TextView>(R.id.practiceSummaryDailyTextView).apply {
            isVisible = line != null
            text = line
        }
        if (nextName == null && !isDayDone) return
        val nextButton = sheetView.findViewById<MaterialButton>(R.id.practiceSummaryNextButton)
        nextButton.isVisible = true
        nextButton.text = if (nextName == null) sheetView.resources.getString(R.string.daily_done_button) else sheetView.resources.getString(R.string.daily_next, nextName)
        nextButton.setOnClickListener { if (nextName == null) onDone() else onNext() }
        sheetView.findViewById<MaterialButton>(R.id.practiceSummaryTryAgainButton).apply {
            isVisible = !isDayDone
            setText(R.string.show_play_again)
            setOnClickListener { onRunAgain() }
        }
    }
}
