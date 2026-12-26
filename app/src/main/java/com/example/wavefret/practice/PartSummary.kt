package com.example.wavefret.practice

import android.view.View
import com.example.wavefret.R
import com.google.android.material.button.MaterialButton

/** Fits the end-of-run card to one part of a song: again, or on to the next one. */
object PartSummary {

    /**
     * @param sheetView The end-of-run card, already filled in. Type: View
     * @param nextLabel What comes after this part, as shown. Type: String
     * @param onNext Goes on to it. Type: () -> Unit
     * @param onAgain Plays this part again. Type: () -> Unit
     * @return Unit
     */
    fun bind(sheetView: View, nextLabel: String, onNext: () -> Unit, onAgain: () -> Unit) {
        sheetView.findViewById<MaterialButton>(R.id.practiceSummaryNextButton).apply {
            text = nextLabel
            setOnClickListener { onNext() }
        }
        sheetView.findViewById<MaterialButton>(R.id.practiceSummaryTryAgainButton).setOnClickListener { onAgain() }
    }
}
