package com.example.wavefret.practice

import android.content.Context
import android.content.res.Resources
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import com.example.wavefret.R
import com.example.wavefret.common.music.LatinNoteNames
import com.example.wavefret.practice.progression.LessonPass
import com.google.android.material.button.MaterialButton

/** Rewords the practice summary for a lesson: what the run was worth, why, and the one thing to do next. */
object LessonSummary {

    private const val DONE_MARK = "●"
    private const val TO_DO_MARK = "○"
    private const val MOST_NOTES_NAMED = 4
    private val GOOD_OUTCOMES = setOf(LessonOutcome.PASSED, LessonOutcome.ALL_RIGHT, LessonOutcome.READY_FOR_SPEED)

    /** What the card's buttons do. */
    interface Actions {
        /** @return Unit */
        fun playAgain()

        /**
         * @param speed Speed to try next. Type: PracticeSpeed
         * @return Unit
         */
        fun changeSpeed(speed: PracticeSpeed)

        /** @return Unit */
        fun useMetronome()

        /** @return Unit */
        fun openNext()
    }

    /**
     * @param sheetView The practice summary's contents. Type: View
     * @param verdict What the run was worth. Type: LessonVerdict
     * @param lesson The lesson at its own tempo. Type: Exercise
     * @param missedNoteIndices Notes missed in the run. Type: Set<Int>
     * @param isJustMastered Whether the run earned the trophy, which then stays on the card. Type: Boolean
     * @param nextLesson The next lesson's title as shown, or null if there is none today. Type: String?
     * @param isExperienced Whether one clean run at full speed passes lessons for this player. Type: Boolean
     * @param actions What the buttons do. Type: Actions
     * @return Unit
     */
    fun bind(
        sheetView: View, verdict: LessonVerdict, lesson: Exercise, missedNoteIndices: Set<Int>, isJustMastered: Boolean,
        nextLesson: String?, isExperienced: Boolean, actions: Actions
    ) {
        val resources = sheetView.resources
        if (verdict.outcome != LessonOutcome.NOTES_FOUND) {
            sheetView.findViewById<TextView>(R.id.practiceSummaryRatingTextView).text = headlineFor(resources, verdict, isExperienced)
            sheetView.findViewById<ImageView>(R.id.practiceSummaryIconImageView).setImageResource(
                when {
                    isJustMastered -> R.drawable.ic_trophy
                    verdict.outcome in GOOD_OUTCOMES -> R.drawable.ic_check_circle
                    else -> R.drawable.ic_replay
                }
            )
        }
        val reasons = listOfNotNull(
            reasonFor(sheetView.context, verdict, lesson, missedNoteIndices, isExperienced),
            resources.getString(R.string.lesson_message_enough).takeIf { verdict.progress.isDoneForToday && !verdict.progress.isPassed }
        )
        val dots = DONE_MARK.repeat(verdict.progress.dots) + TO_DO_MARK.repeat(LessonPass.RUNS_NEEDED - verdict.progress.dots)
        val dotsInWords = resources.getString(R.string.lesson_dots, verdict.progress.dots, LessonPass.RUNS_NEEDED)
        // Three runs are not what passes it for someone experienced
        val showsDots = !isExperienced || verdict.progress.isPassed
        val message = (listOf(dots).filter { showsDots } + reasons).joinToString("\n")
        val spokenMessage = (listOf(dotsInWords).filter { showsDots } + reasons).joinToString("\n")
        sheetView.findViewById<TextView>(R.id.practiceSummaryMessageTextView).apply {
            isVisible = message.isNotEmpty()
            text = message
            contentDescription = spokenMessage
        }
        bindButtons(sheetView, verdict, lesson, nextLesson, actions)
    }

    /**
     * @param sheetView The practice summary's contents. Type: View
     * @param verdict What the run was worth. Type: LessonVerdict
     * @param lesson The lesson at its own tempo. Type: Exercise
     * @param nextLesson The next lesson's title as shown, or null. Type: String?
     * @param actions What the buttons do. Type: Actions
     * @return Unit
     */
    private fun bindButtons(sheetView: View, verdict: LessonVerdict, lesson: Exercise, nextLesson: String?, actions: Actions) {
        val resources = sheetView.resources
        val nextButton = sheetView.findViewById<MaterialButton>(R.id.practiceSummaryNextButton)
        val againButton = sheetView.findViewById<MaterialButton>(R.id.practiceSummaryTryAgainButton)
        againButton.setOnClickListener { actions.playAgain() }
        val (label, action) = when {
            verdict.movesOn || verdict.outcome == LessonOutcome.PASSED ->
                (nextLesson?.let { resources.getString(R.string.summary_next, it) } ?: resources.getString(R.string.summary_done)) to actions::openNext
            verdict.outcome == LessonOutcome.NOTES_FOUND -> resources.getString(R.string.lesson_with_metronome) to actions::useMetronome
            verdict.nextSpeed != null -> {
                val speed = verdict.nextSpeed
                resources.getString(R.string.summary_try_speed, speed.tempoFor(lesson.tempoBpm)) to { actions.changeSpeed(speed) }
            }
            else -> {
                againButton.isVisible = false
                resources.getString(if (verdict.outcome == LessonOutcome.ALL_RIGHT) R.string.show_play_again else R.string.summary_try_again) to actions::playAgain
            }
        }
        nextButton.text = label
        nextButton.setOnClickListener { action() }
    }

    /**
     * @param resources The app's resources. Type: Resources
     * @param verdict What a run with the metronome was worth. Type: LessonVerdict
     * @param isExperienced Whether one clean run at full speed passes it. Type: Boolean
     * @return A headline for it. Type: String
     */
    private fun headlineFor(resources: Resources, verdict: LessonVerdict, isExperienced: Boolean): String = when (verdict.outcome) {
        LessonOutcome.PASSED -> resources.getString(R.string.lesson_headline_passed)
        LessonOutcome.ALL_RIGHT -> if (isExperienced && !verdict.progress.isPassed) resources.getString(R.string.lesson_headline_faster)
            else resources.getString(R.string.lesson_headline_all_right, verdict.progress.dots, LessonPass.RUNS_NEEDED)
        LessonOutcome.READY_FOR_SPEED -> resources.getString(R.string.lesson_headline_faster)
        LessonOutcome.UNEVEN -> resources.getString(R.string.show_headline_uneven)
        LessonOutcome.MISSED, LessonOutcome.NOTES_FOUND -> resources.getString(R.string.show_headline_not_yet)
    }

    /**
     * @param context The screen. Type: Context
     * @param verdict What the run was worth. Type: LessonVerdict
     * @param lesson The lesson played. Type: Exercise
     * @param missedNoteIndices Notes missed in the run. Type: Set<Int>
     * @param isExperienced Whether one clean run at full speed passes it. Type: Boolean
     * @return Why, or null if the headline says it all. Type: String?
     */
    private fun reasonFor(
        context: Context, verdict: LessonVerdict, lesson: Exercise, missedNoteIndices: Set<Int>, isExperienced: Boolean
    ): String? = when (verdict.outcome) {
        LessonOutcome.NOTES_FOUND -> context.getString(if (isExperienced) R.string.lesson_message_rule_once else R.string.lesson_message_rule).takeUnless { verdict.progress.isPassed }
        LessonOutcome.READY_FOR_SPEED -> context.getString(R.string.lesson_message_faster).takeUnless { verdict.progress.isPassed || verdict.movesOn }
        LessonOutcome.UNEVEN -> context.getString(
            if (verdict.nextSpeed == null) R.string.show_message_uneven else R.string.lesson_message_uneven_slower
        ).takeUnless { verdict.movesOn }
        LessonOutcome.MISSED -> missedNotes(context, lesson, missedNoteIndices)
        LessonOutcome.PASSED, LessonOutcome.ALL_RIGHT -> null
    }

    /**
     * @param context The screen. Type: Context
     * @param lesson The lesson played. Type: Exercise
     * @param missedNoteIndices Notes missed in the run. Type: Set<Int>
     * @return The first few places on the neck to look at, or null if unknown. Type: String?
     */
    private fun missedNotes(context: Context, lesson: Exercise, missedNoteIndices: Set<Int>): String? {
        val places = missedNoteIndices.sorted().mapNotNull(lesson.notes::getOrNull)
            .map { LatinNoteNames.inText(context, NotePlaceTexts.shortNameOf(context.resources, it, lesson.tuning)) }.distinct()
        if (places.isEmpty()) return null
        val ellipsis = if (places.size > MOST_NOTES_NAMED) "…" else ""
        return context.getString(R.string.lesson_message_missed, places.take(MOST_NOTES_NAMED).joinToString() + ellipsis)
    }
}
