package com.example.wavefret.practice.showpiece

import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.memorize.MemorizeDrill
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult
import kotlin.math.roundToInt

/**
 * A riff the player is learning to play for other people, and how far they
 * have come. Steps already done are never taken back.
 *
 * @property title Title of its lesson. Type: String
 * @property stepsDone Steps of [ShowStep] completed. Type: Int
 * @property firstPercent Score of the first run played in time, to compare with; null before it. Type: Int?
 * @property bestPercent Best score played in time, or null. Type: Int?
 * @property roughRuns Runs in a row that did not complete the current step. Type: Int
 * @property part First and last note to learn, or null for the whole lesson. Type: IntRange?
 * @property goodRuns Good runs at the current step; a bad one takes none away. Type: Int
 * @property daysFromMemory Different days on which it was played well from memory, up to [DAYS_TO_STICK]. Type: Int
 * @property lastDayFromMemory The latest of them, as a local day number, or null before any. Type: Long?
 * @property lastDayPlayedAgain Local day it was last played once ready, well or not, or null. Type: Long?
 * @property memorizedPhrases Its phrases, and pairs of them, played without the tab; see MemorizeDrill. Type: Set<Int>
 * @property comebacks Times in a row it was still known when it came back after a longer gap. Type: Int
 */
data class Showpiece(
    val title: String,
    val stepsDone: Int = 0,
    val firstPercent: Int? = null,
    val bestPercent: Int? = null,
    val roughRuns: Int = 0,
    val part: IntRange? = null,
    val goodRuns: Int = 0,
    val daysFromMemory: Int = 0,
    val lastDayFromMemory: Long? = null,
    val lastDayPlayedAgain: Long? = null,
    val memorizedPhrases: Set<Int> = emptySet(),
    val comebacks: Int = 0
) {
    /** The step to practise now, or null once all are done. Type: ShowStep? */
    val nextStep: ShowStep? get() = ShowStep.entries.getOrNull(stepsDone)

    /** Whether the player can play it from memory. Type: Boolean */
    val isReady: Boolean get() = nextStep == null

    /** Whether the same step has gone badly often enough to change the approach. Type: Boolean */
    val isStuck: Boolean get() = roughRuns >= ROUGH_RUNS_UNTIL_STUCK

    /**
     * Whether memorizing it would help now: after playing it in time once, and not while a hard part
     * is in the way; at the last step the notes are the hard part. Type: Boolean
     */
    val canBeMemorized: Boolean
        get() = stepsDone >= ShowStep.FROM_MEMORY.ordinal ||
            !isStuck && (stepsDone > ShowStep.SLOWLY.ordinal || (nextStep == ShowStep.SLOWLY && goodRuns > 0))

    /**
     * Knowing the whole song replaces the slow runs left. The runs at its
     * real speed stay, because speed is only learned by playing at it.
     *
     * @param known Passages known now. Type: Set<Int>
     * @param isEveryPhrase Whether that is the whole song. Type: Boolean
     * @return The riff after memorizing it. Type: Showpiece
     */
    fun withMemorized(known: Set<Int>, isEveryPhrase: Boolean): Showpiece {
        val learned = copy(memorizedPhrases = known)
        return if (isEveryPhrase && canBeMemorized && nextStep == ShowStep.SLOWLY) learned.copy(stepsDone = stepsDone + 1, goodRuns = 0, roughRuns = 0)
        else learned
    }

    /**
     * What is learned in one day fades; played again on other days, it stays.
     *
     * @param today Local day number. Type: Long
     * @return Whether it is ready and worth playing again today. Type: Boolean
     */
    fun isDue(today: Long): Boolean = isReady && today >= dueDay

    /** Day to play it from memory again: the next one until it sticks, then after longer and longer gaps. Type: Long */
    val dueDay: Long
        get() = when {
            lastDayFromMemory == null -> Long.MIN_VALUE
            daysFromMemory < DAYS_TO_STICK -> lastDayFromMemory + 1
            else -> lastDayFromMemory + COMEBACK_GAPS_DAYS[comebacks.coerceIn(COMEBACK_GAPS_DAYS.indices)]
        }

    /**
     * A riff played before it is due doesn't earn a longer gap, and one
     * that was forgotten when it came back starts again at the shortest.
     *
     * @param today Local day number of a good run from memory. Type: Long
     * @return The riff after it. Type: Showpiece
     */
    fun playedFromMemory(today: Long): Showpiece {
        if (lastDayFromMemory == today) return this
        val lastTry = lastDayPlayedAgain
        val newComebacks = when {
            daysFromMemory < DAYS_TO_STICK || !isDue(today) -> comebacks
            lastTry != null && lastTry in dueDay until today -> 0
            else -> comebacks + 1
        }
        return copy(daysFromMemory = minOf(daysFromMemory + 1, DAYS_TO_STICK), lastDayFromMemory = today, comebacks = newComebacks)
    }

    /** @return The next run at it; one from memory if it is ready. Type: ShowpieceAttempt */
    fun attempt(): ShowpieceAttempt = ShowpieceAttempt(this, nextStep ?: ShowStep.FROM_MEMORY)

    /**
     * @param lesson The riff's lesson. Type: Exercise
     * @return Whether it is too long to play for someone, so the player should pick a part, or all of it, first. Type: Boolean
     */
    fun needsPart(lesson: Exercise): Boolean = part == null && lesson.noteCount > LONGEST_WHOLE_NOTES

    /**
     * @param lesson The riff's lesson. Type: Exercise
     * @return What to practise of it; all of it if the part no longer fits. Type: Exercise
     */
    fun lessonFrom(lesson: Exercise): Exercise = if (part != null && part.last < lesson.noteCount) lesson.excerpt(part) else lesson

    /**
     * @param lesson The riff's lesson. Type: Exercise
     * @return Whether every phrase and pair of what is learned of it is memorized. Type: Boolean
     */
    fun knowsEverything(lesson: Exercise): Boolean = MemorizeDrill(lessonFrom(lesson), memorizedPhrases).knowsEverything

    /**
     * Without the tab, a song only half memorized is a test of what was never
     * learned. Whoever has played it well that way already needs no phrases.
     *
     * @param lesson The riff's lesson. Type: Exercise
     * @return Whether its phrases come before playing it whole. Type: Boolean
     */
    fun isMemorizedNext(lesson: Exercise): Boolean = nextStep == ShowStep.FROM_MEMORY && goodRuns == 0 && !knowsEverything(lesson)

    /**
     * Each good run a step takes counts the same, and so does each third of
     * the phrases to memorize. Nothing here is ever taken back, so a bad day
     * never lowers it.
     *
     * @param lesson The riff's lesson. Type: Exercise
     * @return How far it is from being played from memory, 100 only once it is ready. Type: Int
     */
    fun readyPercent(lesson: Exercise): Int {
        if (isReady) return PERCENT
        val runsDone = ShowStep.entries.take(stepsDone).sumOf { it.goodRunsNeeded } + goodRuns
        val runsNeeded = ShowStep.entries.sumOf { it.goodRunsNeeded }
        val memorized = MemorizeDrill(lessonFrom(lesson), memorizedPhrases).knownShare * MEMORIZING_WORTH_RUNS
        return ((runsDone + memorized) * PERCENT / (runsNeeded + MEMORIZING_WORTH_RUNS)).toInt().coerceAtMost(PERCENT - 1)
    }

    companion object {
        /**
         * Only the first step can be told from the history: slow practice there is slower than the slow step.
         *
         * @param title Title of its lesson. Type: String
         * @param results Practice history. Type: List<PracticeResult>
         * @return The riff as it joins the list, with its notes found if the player has been through them all. Type: Showpiece
         */
        fun startedFrom(title: String, results: List<PracticeResult>): Showpiece {
            val hasFoundNotes = results.any { it.exerciseTitle == title && it.practiceMode == ShowStep.NOTES.practiceMode }
            return Showpiece(title, stepsDone = if (hasFoundNotes) ShowStep.SLOWLY.ordinal else ShowStep.NOTES.ordinal)
        }

        private const val PERCENT = 100

        /** Memorizing every phrase is as much of the way as this many good runs. */
        private const val MEMORIZING_WORTH_RUNS = 3

        /** Longest song learned whole unless the player picks a part. Type: Int */
        const val LONGEST_WHOLE_NOTES = 60

        /** Different days a riff is played from memory before it is asked for less often. Type: Int */
        const val DAYS_TO_STICK = 3

        /** Days until a riff that stuck is asked for again; the last gap repeats. Type: List<Long> */
        private val COMEBACK_GAPS_DAYS = listOf(14L, 30L, 60L)

        /** Runs in a row without a good one after which the next is slower. Type: Int */
        const val ROUGH_RUNS_UNTIL_STUCK = 3
    }
}

/**
 * One run at a showpiece.
 *
 * @property piece The piece before the run. Type: Showpiece
 * @property step What is practised. Type: ShowStep
 */
data class ShowpieceAttempt(val piece: Showpiece, val step: ShowStep) {

    /**
     * @param lessonTempoBpm The riff's real tempo. Type: Int
     * @return The tempo to play this run at; slower than the step's own when the player is stuck. Type: Int
     */
    fun tempoBpm(lessonTempoBpm: Int): Int {
        val easedShare = if (piece.isStuck) EASED_SHARE else 1.0
        // Once learned it is only asked for as people would hear it
        val stepShare = if (piece.isReady) 1.0 else step.tempoShareAfter(piece.goodRuns)
        return (lessonTempoBpm * stepShare * easedShare).roundToInt().coerceAtLeast(1)
    }

    /**
     * @param scorePercent How the run went. Type: Int
     * @param today Local day number. Type: Long
     * @param isSteady Whether the notes came evenly. Type: Boolean
     * @param hasRightNotes Whether so few were missed that the microphone may have missed them. Type: Boolean
     * @return The piece after it, and what changed. Type: ShowpieceResult
     */
    fun finish(scorePercent: Int, today: Long, isSteady: Boolean = true, hasRightNotes: Boolean = true): ShowpieceResult {
        val measured = if (step.practiceMode != PracticeMode.TEMPO) piece else piece.copy(
            firstPercent = piece.firstPercent ?: scorePercent,
            bestPercent = maxOf(piece.bestPercent ?: 0, scorePercent)
        )
        val isPassed = scorePercent >= step.passPercent
        val result = when {
            piece.isReady && isPassed -> ShowpieceResult(measured.playedFromMemory(today).copy(lastDayPlayedAgain = today), ShowpieceOutcome.STILL_READY)
            piece.isReady -> ShowpieceResult(measured.copy(lastDayPlayedAgain = today), ShowpieceOutcome.FORGOTTEN)
            // Neither good nor rough: the speed stays until the notes come evenly
            isPassed && !isSteady -> ShowpieceResult(measured, ShowpieceOutcome.UNEVEN)
            isPassed && piece.isStuck -> ShowpieceResult(measured.copy(roughRuns = 0), ShowpieceOutcome.UNSTUCK)
            isPassed && piece.goodRuns + 1 < step.goodRunsNeeded ->
                ShowpieceResult(measured.copy(goodRuns = piece.goodRuns + 1, roughRuns = 0), ShowpieceOutcome.GOOD_RUN)
            isPassed -> {
                val advanced = measured.copy(stepsDone = piece.stepsDone + 1, goodRuns = 0, roughRuns = 0)
                if (advanced.isReady) ShowpieceResult(advanced.playedFromMemory(today), ShowpieceOutcome.READY)
                else ShowpieceResult(advanced, ShowpieceOutcome.STEP_DONE)
            }
            else -> {
                // A run that fell apart was too fast; two more like it would only teach the mistakes
                val roughRuns = if (scorePercent < FELL_APART_PERCENT) Showpiece.ROUGH_RUNS_UNTIL_STUCK else piece.roughRuns + 1
                val rough = measured.copy(roughRuns = roughRuns)
                ShowpieceResult(rough, if (rough.isStuck) ShowpieceOutcome.STUCK else ShowpieceOutcome.NOT_YET)
            }
        }
        val isFasterNext = result.piece.attempt().tempoBpm(ANY_TEMPO_BPM) > tempoBpm(ANY_TEMPO_BPM)
        return if (isFasterNext && !hasRightNotes) ShowpieceResult(measured, ShowpieceOutcome.MISSED_SOME) else result
    }

    private companion object {
        const val FELL_APART_PERCENT = 60

        /** To compare speeds, which are shares of it. */
        const val ANY_TEMPO_BPM = 100

        /** Share of a step's tempo when it needs another way in. Type: Double */
        const val EASED_SHARE = 0.8
    }
}

/**
 * @property piece The piece after a run. Type: Showpiece
 * @property outcome What the run changed. Type: ShowpieceOutcome
 */
data class ShowpieceResult(val piece: Showpiece, val outcome: ShowpieceOutcome)

/** What a run at a showpiece changed. */
enum class ShowpieceOutcome {
    /** One of the good runs the step takes. */
    GOOD_RUN,

    /** The step is done; the next one is waiting. */
    STEP_DONE,

    /** The right notes, but too unevenly to go faster. */
    UNEVEN,

    /** Good enough to go on, but not to go faster. */
    MISSED_SOME,

    /** The step needs another go. */
    NOT_YET,

    /** Several goes did not do it, or one fell apart, so the next one is slower. */
    STUCK,

    /** The slower go went well, so the next one is at the step's own speed. */
    UNSTUCK,

    /** Played from memory for the first time. */
    READY,

    /** Played well again after it was ready. */
    STILL_READY,

    /** Not remembered this time; it stays ready. */
    FORGOTTEN
}
