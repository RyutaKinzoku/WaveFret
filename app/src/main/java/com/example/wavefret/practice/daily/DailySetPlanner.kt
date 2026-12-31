package com.example.wavefret.practice.daily

import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.PracticeSpeed
import com.example.wavefret.practice.progression.ExerciseProgression
import com.example.wavefret.practice.progression.LessonPass
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult
import com.example.wavefret.practice.showpiece.LostRun
import com.example.wavefret.practice.showpiece.PartyRiffs
import com.example.wavefret.practice.showpiece.Setlist
import com.example.wavefret.practice.showpiece.ShowStep

/**
 * Plans a day's practice: something known to warm up, one new thing, and
 * the jam. One new thing, because a second one learned the same day seems
 * to undo part of what sleep does for the first.
 *
 * What is done comes only from today's finished runs, never from what is
 * suggested, which changes while playing; so a finished part stays
 * finished, and runs started anywhere in the app count.
 *
 * @property exerciseProgression Decides which lesson comes next. Type: ExerciseProgression
 */
class DailySetPlanner(private val exerciseProgression: ExerciseProgression) {

    /**
     * @param results Practice history. Type: List<PracticeResult>
     * @param today Local day number of now. Type: Long
     * @param setlist The player's riffs. Type: Setlist
     * @param lessons Every lesson. Type: List<Exercise>
     * @param gig The date being prepared for, if any. Type: Gig?
     * @return Today's practice. Type: DailySet
     */
    fun plan(results: List<PracticeResult>, today: Long, setlist: Setlist, lessons: List<Exercise>, gig: Gig?): DailySet {
        val lessonTitles = lessons.map { it.title }.toSet()
        val playable = gig?.takeUnless { it.isOver(today) }?.let { it.copy(titles = it.titles.filter(lessonTitles::contains)) }?.takeIf { it.titles.isNotEmpty() }
        val rehearsal = playable?.takeIf { it.isRehearsal(today) }
        val resultsToday = results.filter { LocalDay.of(it.completedAtMillis) == today }
        val (jams, runsToday) = resultsToday.partition { it.exerciseTitle == DailySet.JAM_TITLE }
        val titlesToday = runsToday.map { titleOf(it) }.toSet()

        val isNewDone =
            if (rehearsal != null) titlesToday.containsAll(rehearsal.titles)
            else titlesToday.any { isEnough(it, runsToday, results, setlist, lessons, today) }
        val pieces = buildMap {
            warmUp(results, today, setlist, lessons)?.let { put(DailyPart.WARM_UP, it) }
            val new =
                if (rehearsal != null) rehearsal.titles.firstOrNull { it !in titlesToday }?.let { DailyPiece(it, isRiff = true) }
                else newPiece(results, today, setlist, lessons, playable)
            new?.let { put(DailyPart.NEW, it) }
        }
        val done = buildSet {
            if (runsToday.isNotEmpty()) add(DailyPart.WARM_UP)
            if (isNewDone) add(DailyPart.NEW)
            if (jams.isNotEmpty()) add(DailyPart.JAM)
        }
        return DailySet(done, pieces, isRehearsal = rehearsal != null)
    }

    /**
     * @param title What was played. Type: String
     * @param runsToday Today's runs, without jams. Type: List<PracticeResult>
     * @param results All of history. Type: List<PracticeResult>
     * @param setlist The player's riffs. Type: Setlist
     * @param lessons Every lesson. Type: List<Exercise>
     * @param today Local day number of now. Type: Long
     * @return True if it was worked on as much as helps in one day. Type: Boolean
     */
    private fun isEnough(
        title: String, runsToday: List<PracticeResult>, results: List<PracticeResult>, setlist: Setlist, lessons: List<Exercise>, today: Long
    ): Boolean {
        val runs = runsToday.filter { titleOf(it) == title }
        val piece = setlist.pieceNamed(title)
        // Known already, a riff or lesson is a warm-up however often it is played
        if (piece?.isReady == true) return piece.daysFromMemory == 1 && piece.lastDayFromMemory == today
        if (runs.any { it.exerciseTitle.endsWith(PracticeResult.MEMORIZED_SUFFIX) }) return true
        val lesson = lessons.lastOrNull { it.title == title }
        if (piece?.nextStep == ShowStep.FROM_MEMORY && lesson != null && piece.knowsEverything(lesson) && LostRun.isEnough(title, runs)) return true
        val progress = LessonPass.progressOf(title, results, today)
        if (progress.wasPassedBeforeToday && piece == null) return false
        val goodRuns = runs.count { it.practiceMode == PracticeMode.TEMPO && it.isSteady && it.scorePercent >= GOOD_PERCENT }
        if (goodRuns >= GOOD_RUNS_ENOUGH || runs.size >= TRIES_ENOUGH) return true
        return piece == null && (progress.isDoneForToday || progress.isPassed)
    }

    /**
     * Known riffs and passed lessons take turns, so neither is forgotten: a
     * day for a new riff warms up on a lesson, and the other way round.
     *
     * @param results Practice history. Type: List<PracticeResult>
     * @param today Local day number of now. Type: Long
     * @param setlist The player's riffs. Type: Setlist
     * @param lessons Every lesson. Type: List<Exercise>
     * @return Something the player knows, or for a beginner the easiest lesson. Type: DailyPiece?
     */
    private fun warmUp(results: List<PracticeResult>, today: Long, setlist: Setlist, lessons: List<Exercise>): DailyPiece? {
        val titles = lessons.map { it.title }.toSet()
        val riff = (setlist.dueOn(today)?.takeIf { it.title in titles }
            ?: setlist.ready.filter { it.title in titles }.minByOrNull { it.lastDayPlayedAgain ?: Long.MIN_VALUE })
            ?.let { DailyPiece(it.title, isRiff = true) }
        val lesson = passedLessonLeftLongest(results, today, titles - setlist.pieces.map { it.title }.toSet())?.let { DailyPiece(it, isRiff = false) }
        val known = if (isRiffDay(results, today)) lesson ?: riff else riff ?: lesson
        return known ?: exerciseProgression.recommendNext(lessons, emptyList(), today)?.let { DailyPiece(it.title, isRiff = false) }
    }

    /**
     * @param results Practice history. Type: List<PracticeResult>
     * @param today Local day number of now. Type: Long
     * @param titles Lessons to choose from. Type: Set<String>
     * @return The passed one not played for longest, in any mode or speed, or null if none is passed. Type: String?
     */
    private fun passedLessonLeftLongest(results: List<PracticeResult>, today: Long, titles: Set<String>): String? {
        val lastPlayed = results.groupBy(::titleOf).filterKeys(titles::contains).mapValues { (_, runs) -> runs.maxOf { it.completedAtMillis } }
        return lastPlayed.keys.sortedBy(lastPlayed::getValue).firstOrNull { LessonPass.progressOf(it, results, today).isPassed }
    }

    /**
     * @param results Practice history. Type: List<PracticeResult>
     * @param today Local day number of now. Type: Long
     * @return Whether a new riff has its turn today rather than a new lesson; always on the first day. Type: Boolean
     */
    private fun isRiffDay(results: List<PracticeResult>, today: Long): Boolean =
        today % 2 == 0L || results.none { LocalDay.of(it.completedAtMillis) < today }

    /**
     * @param results Practice history. Type: List<PracticeResult>
     * @param today Local day number of now. Type: Long
     * @param setlist The player's riffs. Type: Setlist
     * @param lessons Every lesson. Type: List<Exercise>
     * @param gig The date being prepared for, if any. Type: Gig?
     * @return A song for the date; without one, the next riff and the next lesson on alternate days, a
     *   riff first. Type: DailyPiece?
     */
    private fun newPiece(results: List<PracticeResult>, today: Long, setlist: Setlist, lessons: List<Exercise>, gig: Gig?): DailyPiece? {
        val lessonsByTitle = lessons.associateBy { it.title }
        fun riffNamed(title: String) =
            DailyPiece(title, isRiff = true, isMemorized = lessonsByTitle[title]?.let { setlist.pieceNamed(title)?.isMemorizedNext(it) } == true)
        gig?.songToLearn(today) { setlist.pieceNamed(it)?.isReady == true }?.let { return riffNamed(it) }
        val riffTitle = if (setlist.pieces.isEmpty()) PartyRiffs.all.first().title.takeIf(lessonsByTitle::containsKey)
        else setlist.learning.firstOrNull { piece -> lessonsByTitle[piece.title]?.let { !piece.needsPart(it) } == true }?.title
        val riff = riffTitle?.let(::riffNamed)
        val lesson = exerciseProgression.recommendNext(lessons, results, today)?.let { DailyPiece(it.title, isRiff = false) }
        return if (isRiffDay(results, today)) riff ?: lesson else lesson ?: riff
    }

    /**
     * @param result A run. Type: PracticeResult
     * @return Title of the lesson played, whatever the speed or part. Type: String
     */
    private fun titleOf(result: PracticeResult): String =
        result.exerciseTitle.removeSuffix(PracticeResult.PART_SUFFIX).removeSuffix(PracticeResult.MEMORIZED_SUFFIX).let { title ->
            PracticeSpeed.entries.fold(title) { shorter, speed -> shorter.removeSuffix(speed.resultTitle("")) }
        }

    private companion object {
        const val GOOD_PERCENT = 80
        const val GOOD_RUNS_ENOUGH = 3
        const val TRIES_ENOUGH = 8
    }
}
