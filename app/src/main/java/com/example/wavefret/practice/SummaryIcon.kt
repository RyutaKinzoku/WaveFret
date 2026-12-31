package com.example.wavefret.practice

import androidx.annotation.DrawableRes
import com.example.wavefret.R
import com.example.wavefret.common.audio.Chime
import com.example.wavefret.practice.progression.PerformanceRating
import com.example.wavefret.practice.progression.PracticeSummary
import com.example.wavefret.practice.showpiece.ShowpieceOutcome

/** The picture on the end-of-run card. The trophy is kept for what the player has just made their own. */
object SummaryIcon {

    /**
     * @param practiceSummary How a lesson's run went. Type: PracticeSummary
     * @return A trophy for a lesson just mastered, a tick for a good run, otherwise "again". Type: Int
     */
    @DrawableRes
    fun forLesson(practiceSummary: PracticeSummary): Int = when {
        practiceSummary.isJustMastered -> R.drawable.ic_trophy
        practiceSummary.rating >= PerformanceRating.GREAT -> R.drawable.ic_check_circle
        else -> R.drawable.ic_replay
    }

    /**
     * @param outcome What a run at a riff changed. Type: ShowpieceOutcome
     * @return A trophy for a riff just learned, a tick for a step done, otherwise "again". Type: Int
     */
    @DrawableRes
    fun forRiff(outcome: ShowpieceOutcome): Int = when (outcome) {
        ShowpieceOutcome.READY -> R.drawable.ic_trophy
        ShowpieceOutcome.GOOD_RUN, ShowpieceOutcome.STEP_DONE, ShowpieceOutcome.UNSTUCK, ShowpieceOutcome.STILL_READY -> R.drawable.ic_check_circle
        ShowpieceOutcome.UNEVEN, ShowpieceOutcome.MISSED_SOME, ShowpieceOutcome.NOT_YET, ShowpieceOutcome.STUCK, ShowpieceOutcome.FORGOTTEN -> R.drawable.ic_replay
    }

    /**
     * @param icon A picture from here. Type: Int
     * @return The sound that says the same, or null for "again". Type: Chime?
     */
    fun chimeFor(@DrawableRes icon: Int): Chime? = when (icon) {
        R.drawable.ic_trophy -> Chime.ALL_DONE
        R.drawable.ic_check_circle -> Chime.RIGHT
        else -> null
    }
}
