package com.example.wavefret.practice

import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import com.example.wavefret.R
import com.example.wavefret.common.music.LatinNoteNames
import com.google.android.material.button.MaterialButton

/** Fits the end-of-run card to a tricky bit: offering to practise it, and saying how that went. */
object TrickySummary {

    /**
     * Shows the notes and offers to practise them. For a riff that is the
     * one thing to do next; for a lesson it sits beside the usual choices.
     *
     * @param sheetView The end-of-run card, already filled in. Type: View
     * @param trickyPassage What went wrong. Type: TrickyPassage
     * @param isRiff Whether the piece is learned step by step. Type: Boolean
     * @param onPractise Starts practising it. Type: () -> Unit
     * @return Unit
     */
    fun bindOffer(sheetView: View, trickyPassage: TrickyPassage, isRiff: Boolean, onPractise: () -> Unit) {
        val resources = sheetView.resources
        val lesson = trickyPassage.lesson
        val missCount = trickyPassage.missedNoteIndices.size
        val result = PracticeProgress(
            lesson.noteCount, lesson.noteCount, lesson.noteCount - missCount, missCount, PitchReading.SILENT,
            missedNoteIndices = trickyPassage.missedNoteIndices
        )
        sheetView.findViewById<View>(R.id.practiceSummaryTrickyGroup).isVisible = true
        sheetView.findViewById<TabStaffView>(R.id.practiceSummaryTrickyTabStaffView).apply {
            showsWholeLesson = true
            render(lesson, PracticeDisplayFormatter().format(lesson, result))
        }
        NotationPreference.bindSwitch(
            sheetView.findViewById(R.id.practiceSummaryNotationButton), sheetView.findViewById(R.id.practiceSummaryTrickyTabStaffView)
        )
        sheetView.findViewById<TextView>(R.id.practiceSummaryTrickyTextView).text =
            resources.getQuantityString(R.plurals.tricky_promise, TrickyDrill.CLEAN_PASSES_NEEDED, TrickyDrill.CLEAN_PASSES_NEEDED)
        // The notes say more than the picture and the encouragement, which would talk about repeating it all.
        sheetView.findViewById<View>(R.id.practiceSummaryIconImageView).isVisible = false
        sheetView.findViewById<View>(R.id.practiceSummaryMessageTextView).isVisible = false

        val trickyButton = sheetView.findViewById<MaterialButton>(R.id.practiceSummaryTrickyButton)
        trickyButton.isVisible = !isRiff
        trickyButton.setOnClickListener { onPractise() }
        if (!isRiff) return
        val nextButton = sheetView.findViewById<MaterialButton>(R.id.practiceSummaryNextButton)
        val wholeRiffButton = sheetView.findViewById<MaterialButton>(R.id.practiceSummaryTryAgainButton)
        nextButton.setText(R.string.tricky_practice)
        nextButton.setOnClickListener { onPractise() }
        wholeRiffButton.isVisible = true
        wholeRiffButton.setText(R.string.tricky_whole_riff)
        sheetView.findViewById<TextView>(R.id.practiceSummaryPluckTextView).apply {
            setText(R.string.tricky_pluck)
            LatinNoteNames.showIn(this)
        }
    }

    /**
     * @param sheetView An empty end-of-run card. Type: View
     * @param trickyDrill The practice that has ended. Type: TrickyDrill
     * @param isRiff Whether the piece is learned step by step. Type: Boolean
     * @param onPlayWhole Plays the whole piece. Type: () -> Unit
     * @return Unit
     */
    fun bindEnding(sheetView: View, trickyDrill: TrickyDrill, isRiff: Boolean, onPlayWhole: () -> Unit) {
        val resources = sheetView.resources
        val hasGotIt = trickyDrill.ending == TrickyEnding.GOT_IT
        listOf(
            R.id.practiceSummaryScoreTextView, R.id.practiceSummaryHitsTextView, R.id.practiceSummaryTimingTextView,
            R.id.practiceSummaryBadgeGroup, R.id.practiceSummaryTryAgainButton
        ).forEach { sheetView.findViewById<View>(it).isVisible = false }
        sheetView.findViewById<ImageView>(R.id.practiceSummaryIconImageView).setImageResource(R.drawable.ic_check_circle)
        sheetView.findViewById<TextView>(R.id.practiceSummaryRatingTextView).setText(if (hasGotIt) R.string.tricky_got_it else R.string.summary_good)
        val fastestBpm = trickyDrill.fastestCleanBpm.takeUnless { hasGotIt }
        sheetView.findViewById<TextView>(R.id.practiceSummaryMessageTextView).apply {
            isVisible = true
            text = listOfNotNull(
                resources.getString(if (hasGotIt) R.string.tricky_now_whole else R.string.tricky_enough),
                fastestBpm?.let { resources.getString(R.string.tricky_fastest, it) }
            ).joinToString("\n")
        }
        sheetView.findViewById<MaterialButton>(R.id.practiceSummaryNextButton).apply {
            setText(if (isRiff) R.string.tricky_whole_riff else R.string.tricky_whole_song)
            setOnClickListener { onPlayWhole() }
        }
    }
}
