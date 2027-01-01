package com.example.wavefret.practice.neck

import com.example.wavefret.practice.TabNote
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Learning which note is at each fret, one string at a time, both ways round. */
class NeckCourseTest {

    private val openE = TabNote(0, 0)
    private val lowF = TabNote(0, 1)
    private val lowG = TabNote(0, 3)

    private fun course(memory: Map<TabNote, PlaceMemory> = emptyMap()) = NeckCourse(memory, Random(1))

    private fun known(vararg levels: NeckLevel) = levels.flatMap { it.places }.associateWith { PlaceMemory(found = 2, named = 2) }

    private fun NeckCourse.answerRight() = answer(NeckPlaces.midiOf(question.place))

    @Test
    fun newPlacesAreShownBeforeTheyAreAsked() {
        val course = course()
        val shown = mutableSetOf<TabNote>()
        repeat(40) {
            val question = course.next(canListen = true)
            if (question.kind == NeckQuestionKind.MEET) assertTrue(shown.add(question.place)) else assertTrue(question.place in shown)
            course.answerRight()
        }
    }

    @Test
    fun itStartsOnTheThickestStringWithItsPlainNotes() {
        val course = course()
        assertEquals(NeckLevel.E_STRING, course.level)
        assertEquals(NeckQuestion(NeckQuestionKind.MEET, openE), course.next(canListen = true))
        assertEquals(listOf(openE, lowF, lowG), NeckLevel.E_STRING.places)
    }

    @Test
    fun everyPlainNoteOfTheFirstFretsIsTaughtOnItsString() {
        val names = NeckLevel.entries.take(4).map { level -> level.places.map { NeckPlaces.nameOf(it) } }
        assertEquals(listOf(listOf("E", "F", "G"), listOf("A", "B", "C"), listOf("D", "E", "F"), listOf("G", "A", "B")), names)
        assertEquals("C♯/D♭", NeckPlaces.nameOf(TabNote(1, 4)))
    }

    @Test
    fun theSamePitchIsNeverAskedTwiceInARow() {
        val course = course(known(*NeckLevel.entries.toTypedArray()))
        var before = 0
        repeat(300) {
            val midi = NeckPlaces.midiOf(course.next(canListen = true).place)
            assertNotEquals(before, midi)
            before = midi
            course.answerRight()
        }
    }

    @Test
    fun bothWaysAreAskedAndWithoutListeningOnlyNames() {
        fun kinds(canListen: Boolean) = course(known(NeckLevel.E_STRING)).let { course ->
            List(60) { course.next(canListen).kind.also { course.answerRight() } }.toSet()
        }
        assertEquals(NeckQuestionKind.entries.toSet(), kinds(canListen = true))
        assertEquals(setOf(NeckQuestionKind.MEET, NeckQuestionKind.NAME), kinds(canListen = false))
    }

    /** "Which note is the open E string?" answers itself. */
    @Test
    fun anOpenStringIsNeverAskedByName() {
        val course = course()
        repeat(300) {
            val question = course.next(canListen = it % 3 != 0)
            assertFalse(question.kind == NeckQuestionKind.NAME && question.place.fret == 0)
            course.answerRight()
        }
    }

    @Test
    fun aPlaceIsKnownAfterThreeRightAnswers() {
        assertFalse(PlaceMemory(found = 1, named = 1).isKnownAt(lowF))
        assertTrue(PlaceMemory(found = 2, named = 1).isKnownAt(lowF))
        assertTrue("an open string has the string's own name", PlaceMemory().isKnownAt(openE))
    }

    @Test
    fun aMissedNoteDoesNotCountAndComesBackMoreOften() {
        val course = course(known(NeckLevel.E_STRING, NeckLevel.A_STRING, NeckLevel.D_STRING, NeckLevel.G_STRING, NeckLevel.SHARPS_AND_FLATS, NeckLevel.UP_TO_FRET_12))
        val missed = course.next(canListen = true).place
        val before = course.memory.getValue(missed)
        assertFalse(course.answer(NeckPlaces.midiOf(missed) + 1))
        assertTrue(course.answerRight())
        assertEquals("nothing learned is lost", before.copy(isWeak = true), course.memory.getValue(missed))

        fun timesAsked(isWeak: Boolean): Int {
            val fresh = NeckCourse(course.memory + (missed to before.copy(isWeak = isWeak)), Random(2))
            return (1..400).count { (fresh.next(canListen = true).place == missed).also { _ -> fresh.giveUp() } }
        }
        assertTrue(timesAsked(isWeak = true) > timesAsked(isWeak = false) * 2)
    }

    @Test
    fun aStringThatIsKnownOpensTheNextOne() {
        val course = course()
        var answers = 0
        while (course.level == NeckLevel.E_STRING) {
            course.next(canListen = true)
            if (course.level == NeckLevel.E_STRING) course.answerRight()
            answers++
            assertTrue("a few minutes at most", answers < 40)
        }
        assertEquals(NeckLevel.A_STRING, course.level)
        assertEquals(3, course.knownPlaces(NeckLevel.E_STRING))
    }

    @Test
    fun itGoesOnWhereThePlayerStoppedAndAnyStringCanBeChosen() {
        val course = course(known(NeckLevel.E_STRING))
        assertEquals(NeckLevel.A_STRING, course.level)
        course.choose(NeckLevel.G_STRING)
        assertEquals(TabNote(3, 0), course.next(canListen = true).place)
        course.choose(NeckLevel.E_STRING)
        repeat(10) { course.next(canListen = true); course.answerRight() }
        assertEquals("a known string can be played again", NeckLevel.E_STRING, course.level)
    }

    @Test
    fun whatWasLearnedIsAskedAgainAmongTheNewNotes() {
        val course = course(known(NeckLevel.E_STRING))
        val strings = List(40) { course.next(canListen = true).place.stringIndex.also { course.answerRight() } }
        assertTrue(0 in strings)
    }
}
