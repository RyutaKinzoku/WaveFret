package com.example.wavefret.practice

import com.example.wavefret.R
import com.example.wavefret.common.audio.Chime
import com.example.wavefret.practice.progression.PerformanceRating
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult
import com.example.wavefret.practice.progression.PracticeSummary
import com.example.wavefret.practice.showpiece.ShowpieceOutcome
import org.junit.Assert.assertEquals
import org.junit.Test

/** A trophy means something only if it is not handed out for everything. */
class SummaryIconTest {

    private fun lessonIcon(scorePercent: Int, isJustMastered: Boolean = false): Int = SummaryIcon.forLesson(
        PracticeSummary(
            PracticeResult("Test", PracticeMode.TEMPO, scorePercent, hitCount = 0, missCount = 0, completedAtMillis = 0),
            PerformanceRating.forScore(scorePercent), isNewBest = true, isJustMastered = isJustMastered, nextExercise = null
        )
    )

    @Test
    fun theTrophyIsForARiffJustLearned() {
        val iconByOutcome = ShowpieceOutcome.entries.associateWith(SummaryIcon::forRiff)

        assertEquals(setOf(ShowpieceOutcome.READY), iconByOutcome.filterValues { it == R.drawable.ic_trophy }.keys)
        assertEquals(setOf(ShowpieceOutcome.UNEVEN, ShowpieceOutcome.MISSED_SOME, ShowpieceOutcome.NOT_YET, ShowpieceOutcome.STUCK, ShowpieceOutcome.FORGOTTEN), iconByOutcome.filterValues { it == R.drawable.ic_replay }.keys)
        assertEquals(R.drawable.ic_check_circle, iconByOutcome[ShowpieceOutcome.STEP_DONE])
    }

    @Test
    fun theTrophyIsForALessonJustMastered() {
        assertEquals(R.drawable.ic_trophy, lessonIcon(95, isJustMastered = true))
        assertEquals(R.drawable.ic_check_circle, lessonIcon(100))
        assertEquals(R.drawable.ic_check_circle, lessonIcon(80))
        assertEquals(R.drawable.ic_replay, lessonIcon(79))
    }

    @Test
    fun theCardSoundsLikeItLooks() {
        assertEquals(Chime.ALL_DONE, SummaryIcon.chimeFor(R.drawable.ic_trophy))
        assertEquals(Chime.RIGHT, SummaryIcon.chimeFor(R.drawable.ic_check_circle))
        assertEquals(null, SummaryIcon.chimeFor(R.drawable.ic_replay))
    }
}
