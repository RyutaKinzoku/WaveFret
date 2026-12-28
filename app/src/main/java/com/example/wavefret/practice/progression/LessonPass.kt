package com.example.wavefret.practice.progression

import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.practice.PracticeSpeed

/**
 * How far a lesson is from passed. Bad runs never take a dot away.
 *
 * @property dotsBeforeToday Runs all right that counted on earlier days. Type: Int
 * @property dotsToday Runs all right that count today. Type: Int
 * @property runsToday Runs with the metronome today, however they went. Type: Int
 * @property firstDay Local day of the first run with the metronome, or null before any. Type: Long?
 * @property lastRunAtMillis When the latest one ended, or null before any. Type: Long?
 */
data class LessonProgress(
    private val dotsBeforeToday: Int = 0,
    private val dotsToday: Int = 0,
    private val runsToday: Int = 0,
    val firstDay: Long? = null,
    val lastRunAtMillis: Long? = null
) {
    /** Runs all right so far, up to [LessonPass.RUNS_NEEDED]. Type: Int */
    val dots: Int get() = minOf(dotsBeforeToday + dotsToday, LessonPass.RUNS_NEEDED)

    /** Type: Boolean */
    val isPassed: Boolean get() = dots == LessonPass.RUNS_NEEDED

    /** Whether it was passed on an earlier day. Type: Boolean */
    val wasPassedBeforeToday: Boolean get() = dotsBeforeToday >= LessonPass.RUNS_NEEDED

    /** Whether it was played with the metronome today. Type: Boolean */
    val wasPlayedToday: Boolean get() = runsToday > 0

    /** Whether more of it today would only be tedious. Type: Boolean */
    val isDoneForToday: Boolean get() = dotsToday >= LessonPass.RUNS_COUNTED_PER_DAY || runsToday >= LessonPass.MOST_RUNS_A_DAY
}

/**
 * The one rule for passing a lesson: three runs all right with the
 * metronome, at medium speed or faster, and not all on one day, because
 * playing it again after a night is what shows it was learned. Slow runs are
 * how to get there: at half speed a song is hard to recognise, and a band
 * does not wait.
 */
object LessonPass {

    /** Type: Int */
    const val RUNS_NEEDED = 3

    /** Type: Int */
    const val RUNS_COUNTED_PER_DAY = 2

    /** Runs with the metronome after which another lesson is suggested. Type: Int */
    const val MOST_RUNS_A_DAY = 4

    /** The microphone misses about one note in thirty; this leaves room for twice that. */
    private const val NOTES_PER_MISS_ALLOWED = 15
    private const val NOTES_TO_ALLOW_A_MISS = 8

    /**
     * @param noteCount Notes in the lesson. Type: Int
     * @return Notes that may be missed in a run that is still all right. Type: Int
     */
    fun missesAllowed(noteCount: Int): Int =
        if (noteCount < NOTES_TO_ALLOW_A_MISS) 0 else maxOf(1, noteCount / NOTES_PER_MISS_ALLOWED)

    /**
     * @param run A finished run. Type: PracticeResult
     * @return Whether its notes were right, however they were timed. Type: Boolean
     */
    fun hasRightNotes(run: PracticeResult): Boolean =
        run.hitCount > 0 && run.missCount <= missesAllowed(run.hitCount + run.missCount)

    /**
     * @param run A finished run. Type: PracticeResult
     * @return Whether it had the right notes, evenly, with the metronome. Type: Boolean
     */
    fun isAllRight(run: PracticeResult): Boolean = run.practiceMode == PracticeMode.TEMPO && run.isSteady && hasRightNotes(run)

    /**
     * @param lessonTitle A lesson's title. Type: String
     * @param results Practice history. Type: List<PracticeResult>
     * @param today Local day number. Type: Long
     * @return How far the lesson is from passed. Type: LessonProgress
     */
    fun progressOf(lessonTitle: String, results: List<PracticeResult>, today: Long): LessonProgress {
        val titles = PracticeSpeed.entries.map { it.resultTitle(lessonTitle) }
        val runs = results.filter { it.practiceMode == PracticeMode.TEMPO && it.exerciseTitle in titles }
        val runsByDay = runs.groupBy { LocalDay.of(it.completedAtMillis) }
        val slowTitle = PracticeSpeed.SLOW.resultTitle(lessonTitle)
        val dotsByDay = runsByDay.mapValues { (_, dayRuns) ->
            if (dayRuns.any { it.passesAlone && it.exerciseTitle == lessonTitle && isAllRight(it) }) RUNS_NEEDED else minOf(dayRuns.count { it.exerciseTitle != slowTitle && isAllRight(it) }, RUNS_COUNTED_PER_DAY)
        }
        return LessonProgress(
            dotsBeforeToday = dotsByDay.filterKeys { it != today }.values.sum(),
            dotsToday = dotsByDay[today] ?: 0,
            runsToday = runsByDay[today]?.size ?: 0,
            firstDay = runsByDay.keys.minOrNull(),
            lastRunAtMillis = runs.maxOfOrNull { it.completedAtMillis }
        )
    }
}
