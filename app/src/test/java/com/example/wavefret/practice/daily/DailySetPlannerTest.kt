package com.example.wavefret.practice.daily

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.BuiltInExercises
import com.example.wavefret.practice.TabTextParser
import com.example.wavefret.practice.progression.DifficultyScorer
import com.example.wavefret.practice.progression.ExerciseProgression
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult
import com.example.wavefret.practice.showpiece.Setlist
import com.example.wavefret.practice.showpiece.Showpiece
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.TimeZone
import kotlin.random.Random

class DailySetPlannerTest {

    private val lessons = BuiltInExercises(TabTextParser(BassTunings.STANDARD)).all()
    private val planner = DailySetPlanner(ExerciseProgression(DifficultyScorer()))
    private val usualTimeZone = TimeZone.getDefault()
    private val today = 200L

    private val learning = Setlist(listOf(Showpiece("Jingle Bells", stepsDone = 1)))
    private val owned = Showpiece("Habanera", stepsDone = 4, daysFromMemory = 3, lastDayFromMemory = 150, lastDayPlayedAgain = 150)

    @Before
    fun useUtc() = TimeZone.setDefault(TimeZone.getTimeZone("UTC"))

    @After
    fun restoreTimeZone() = TimeZone.setDefault(usualTimeZone)

    private fun run(title: String, score: Int = 90, mode: PracticeMode = PracticeMode.TEMPO, day: Long = today, isSteady: Boolean = true) =
        PracticeResult(title, mode, score, hitCount = score / 5, missCount = 20 - score / 5, completedAtMillis = day * 86_400_000 + 3_600_000, isSteady = isSteady)

    private val jam = run(DailySet.JAM_TITLE)

    private fun plan(vararg results: PracticeResult, setlist: Setlist = learning, gig: Gig? = null, day: Long = today) =
        planner.plan(results.toList(), day, setlist, lessons, gig)

    @Test
    fun anEmptyDayHasThreePartsInOrder() {
        val day = plan()

        assertEquals(emptySet<DailyPart>(), day.done)
        assertEquals(DailyPart.WARM_UP, day.next)
        assertFalse(day.isDone)
    }

    @Test
    fun aBrandNewPlayerWarmsUpOnTheEasiestLessonAndLearnsTheFirstRiff() {
        val day = plan(setlist = Setlist(), day = 201)

        assertEquals(DailyPiece("Counting rests", isRiff = false), day.pieceFor(DailyPart.WARM_UP))
        assertEquals(DailyPiece("Shave and a Haircut", isRiff = true), day.pieceFor(DailyPart.NEW))
    }

    /** Day 201 is a day for a new lesson. */
    @Test
    fun aRiffDueForReviewWarmsUpADayWithANewLesson() {
        val due = Showpiece("Ode to Joy", stepsDone = 4, daysFromMemory = 1, lastDayFromMemory = 199)

        assertEquals("Ode to Joy", plan(setlist = Setlist(listOf(owned, due)), day = 201).pieceFor(DailyPart.WARM_UP)?.title)
    }

    @Test
    fun otherwiseTheOwnedRiffLeftLongestDoes() {
        val settled = owned.copy(lastDayFromMemory = 195)
        val recent = settled.copy(title = "Ode to Joy", lastDayPlayedAgain = 190)

        assertEquals(DailyPiece("Habanera", isRiff = true), plan(setlist = Setlist(listOf(recent, settled)), day = 201).pieceFor(DailyPart.WARM_UP))
    }

    private fun passed(title: String, lastDay: Long) = Array(6) { run(title, score = 100, day = lastDay - 5 + it) }

    @Test
    fun aDayWithANewRiffWarmsUpOnThePassedLessonLeftLongest() {
        val day = plan(*passed("Staccato eighths", 180), *passed("Octave jumps", 190), setlist = Setlist(listOf(owned)))

        assertEquals(DailyPiece("Staccato eighths", isRiff = false), day.pieceFor(DailyPart.WARM_UP))
    }

    /** Lessons open waiting for each note, so such a run has to count as played. */
    @Test
    fun aWarmUpPlayedWithoutTheMetronomeLetsTheNextLessonHaveItsTurn() {
        val warmUp = run("Staccato eighths", mode = PracticeMode.WAIT, day = 198)
        val day = plan(*passed("Staccato eighths", 180), *passed("Octave jumps", 190), warmUp)

        assertEquals("Octave jumps", day.pieceFor(DailyPart.WARM_UP)?.title)
    }

    @Test
    fun theWarmUpIsOfTheOtherKindWhenThereIsNoneOfItsOwn() {
        assertEquals("no lesson passed", DailyPiece("Habanera", isRiff = true), plan(setlist = Setlist(listOf(owned))).pieceFor(DailyPart.WARM_UP))
        assertEquals("no riff known", DailyPiece("Octave jumps", isRiff = false), plan(*passed("Octave jumps", 190), day = 201).pieceFor(DailyPart.WARM_UP))
    }

    /** A date brings a new riff every day, which must not keep the known ones from coming back. */
    @Test
    fun knownRiffsAlsoComeBackWhilePreparingForADate() {
        val gig = Gig("Party", day = 260, startDay = 195, titles = listOf("Ode to Joy"))
        val day = plan(*passed("Octave jumps", 190), setlist = Setlist(listOf(owned)), gig = gig, day = 201)

        assertEquals("Habanera", day.pieceFor(DailyPart.WARM_UP)?.title)
    }

    @Test
    fun anyFinishedRunIsTheWarmUpWhateverItsScoreOrSpeed() {
        val slow = run("Open strings (slow)", score = 20)

        assertEquals(setOf(DailyPart.WARM_UP), plan(slow).done)
        assertEquals(DailyPart.NEW, plan(slow).next)
        assertEquals("a jam is not a warm-up", setOf(DailyPart.JAM), plan(jam).done)
    }

    @Test
    fun yesterdaysRunsAreYesterdays() = assertEquals(emptySet<DailyPart>(), plan(run("Jingle Bells", day = today - 1)).done)

    @Test
    fun threeGoodRunsFinishTheNewPart() {
        val good = run("Jingle Bells (part)")

        assertFalse(DailyPart.NEW in plan(good, good).done)
        assertTrue(DailyPart.NEW in plan(good, good, good).done)
        assertFalse("uneven runs are not good", DailyPart.NEW in plan(good, good, good.copy(isSteady = false)).done)
        assertFalse("three pieces once each", DailyPart.NEW in plan(good, run("Ode to Joy"), run("Habanera")).done)
    }

    @Test
    fun goingThroughASongMemorizeIsEnoughForOneDay() {
        val memorize = run("Jingle Bells" + PracticeResult.MEMORIZED_SUFFIX, score = 60, mode = PracticeMode.WAIT)
        assertEquals(setOf(DailyPart.WARM_UP, DailyPart.NEW), plan(memorize).done)
        assertEquals("for a song owned for long it is a warm-up", setOf(DailyPart.WARM_UP), plan(run("Habanera" + PracticeResult.MEMORIZED_SUFFIX), setlist = Setlist(listOf(owned))).done)
    }

    @Test
    fun eightTriesAreEnoughForOneDay() {
        val rough = Array(8) { run(if (it < 3) "Jingle Bells (part)" else "Jingle Bells", score = 30) }

        assertFalse(DailyPart.NEW in plan(*rough.drop(1).toTypedArray()).done)
        assertTrue(DailyPart.NEW in plan(*rough).done)
    }

    @Test
    fun aLessonsOwnDailyLimitFinishesIt() {
        val right = run("Root-fifth groove", score = 100)

        assertFalse(DailyPart.NEW in plan(right).done)
        assertTrue(DailyPart.NEW in plan(right, right).done)
    }

    @Test
    fun passingALessonTodayFinishesIt() {
        val earlier = Array(2) { run("Root-fifth groove", score = 100, day = today - 1) }

        assertTrue(DailyPart.NEW in plan(*earlier, run("Root-fifth groove", score = 100)).done)
    }

    @Test
    fun aRiffThatBecameReadyTodayFinishesIt() {
        val ready = Setlist(listOf(Showpiece("Jingle Bells", stepsDone = 4, daysFromMemory = 1, lastDayFromMemory = today), Showpiece("Ode to Joy")))

        assertTrue(DailyPart.NEW in plan(run("Jingle Bells"), setlist = ready).done)
    }

    @Test
    fun withoutADateRiffsAndLessonsTakeTurns() {
        val earlier = run("Open strings", day = 100)
        val pieces = listOf(plan(earlier, day = 200), plan(earlier, day = 201)).map { it.pieceFor(DailyPart.NEW)!!.isRiff }

        assertEquals(setOf(true, false), pieces.toSet())
    }

    @Test
    fun aDateDecidesWhatIsNew() {
        val gig = Gig("Party", day = 260, startDay = 200, titles = listOf("Happy Birthday", "Celebration waltz"))

        assertEquals(DailyPiece("Happy Birthday", isRiff = true), plan(gig = gig).pieceFor(DailyPart.NEW))
        assertEquals("Celebration waltz", plan(gig = gig, day = 226).pieceFor(DailyPart.NEW)?.title)
        assertFalse(plan(gig = gig).isRehearsal)
    }

    @Test
    fun beforeTheDateEverySongIsPlayedOnceADay() {
        val gig = Gig("Party", day = 205, startDay = 150, titles = listOf("Happy Birthday", "Ode to Joy"))

        val day = plan(run("Happy Birthday", score = 10), gig = gig)
        assertTrue(day.isRehearsal)
        assertEquals("Ode to Joy", day.pieceFor(DailyPart.NEW)?.title)
        assertFalse(DailyPart.NEW in day.done)
        assertTrue(DailyPart.NEW in plan(run("Happy Birthday", score = 10), run("Ode to Joy"), gig = gig).done)
    }

    @Test
    fun aPastDateOrOneWithoutItsSongsChangesNothing() {
        val past = Gig("Party", day = 199, startDay = 150, titles = listOf("Happy Birthday"))

        assertEquals(plan(), plan(gig = past))
        assertEquals(plan(), plan(gig = past.copy(day = 205, titles = listOf("Deleted song"))))
    }

    @Test
    fun allThreePartsFinishTheDay() {
        val good = run("Jingle Bells (part)")
        val day = plan(good, good, good, jam)

        assertTrue(day.isDone)
        assertNull(day.next)
    }

    /** What the player sees filled must stay filled, or finished work looks lost. */
    @Test
    fun loopingARiffOwnedForLongIsWarmingUpNotSomethingNew() {
        val runs = Array(8) { run("Habanera") }

        assertFalse(DailyPart.NEW in plan(*runs, setlist = Setlist(listOf(owned, Showpiece("Jingle Bells", stepsDone = 1)))).done)
    }

    @Test
    fun loopingALessonPassedBeforeIsWarmingUpNotSomethingNew() {
        val passed = listOf(run("Open strings", score = 100, day = 190), run("Open strings", score = 100, day = 191), run("Open strings", score = 100, day = 192))
        val runs = List(8) { run("Open strings") }

        assertFalse(DailyPart.NEW in plan(*(passed + runs).toTypedArray()).done)
    }

    @Test
    fun playingMoreNeverEmptiesADot() {
        val random = Random(4)
        val titles = listOf("Jingle Bells", "Jingle Bells (part)", "Habanera", "Open strings", "Open strings (slow)", DailySet.JAM_TITLE)
        val gigs = listOf(null, Gig("Party", 260, 200, listOf("Habanera")), Gig("Party", 203, 150, listOf("Habanera", "Jingle Bells")))
        repeat(60) {
            val results = List(12) { run(titles.random(random), score = listOf(40, 85, 100).random(random), isSteady = random.nextBoolean()) }
            val gig = gigs.random(random)
            val days = (0..results.size).map { plan(*results.take(it).toTypedArray(), gig = gig).done }
            days.zipWithNext().forEach { (before, after) -> assertTrue("$results", after.containsAll(before)) }
        }
    }

    private fun atLastStep(known: Set<Int> = setOf(0, 2), goodRuns: Int = 0) =
        Setlist(listOf(Showpiece("Happy Birthday", stepsDone = 3, memorizedPhrases = known, goodRuns = goodRuns)))

    /** Sent to the whole song without the tab, a player who knows half the phrases only gets lost. */
    @Test
    fun aRiffHalfMemorizedGoesOnWithItsPhrases() {
        assertEquals(DailyPiece("Happy Birthday", isRiff = true, isMemorized = true), plan(setlist = atLastStep()).pieceFor(DailyPart.NEW))
        val wholeSong = DailyPiece("Happy Birthday", isRiff = true)
        assertEquals("every phrase and pair known", wholeSong, plan(setlist = atLastStep(known = (0..5).toSet())).pieceFor(DailyPart.NEW))
        assertEquals("already played well without the tab", wholeSong, plan(setlist = atLastStep(goodRuns = 1)).pieceFor(DailyPart.NEW))
    }

    @Test
    fun gettingLostTwiceInASongKnownIsEnoughForTheDay() {
        val known = atLastStep(known = (0..5).toSet())
        val lost = run("Happy Birthday (part)", score = 20)
        assertFalse(DailyPart.NEW in plan(lost, setlist = known).done)
        assertTrue(DailyPart.NEW in plan(lost, lost, setlist = known).done)
        assertFalse("its phrases are still to learn", DailyPart.NEW in plan(lost, lost, setlist = atLastStep()).done)
    }
}
