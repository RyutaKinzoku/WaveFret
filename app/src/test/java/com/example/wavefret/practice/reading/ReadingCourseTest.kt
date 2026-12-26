package com.example.wavefret.practice.reading

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.StaffPitch
import com.example.wavefret.practice.StaffScore
import com.example.wavefret.practice.songimport.FretboardPositionFinder
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Learning to read: find the written note on the bass, a few new ones at a time. */
class ReadingCourseTest {

    private val course = ReadingCourse(random = Random(1))

    @Test
    fun itStartsWithTheOpenStrings() {
        repeat(20) { assertTrue(course.next() in listOf(28, 33, 38, 43)) }
    }

    @Test
    fun theSameNoteIsNeverAskedTwiceInARow() {
        var before = course.next()
        repeat(50) { val now = course.next(); assertNotEquals(before, now); before = now }
    }

    @Test
    fun onlyTheWrittenOctaveIsRight() {
        val target = course.next()

        assertEquals(ReadingAnswer.WRONG_OCTAVE, course.play(target + 12))
        assertEquals(ReadingAnswer.LOWER_THAN_PLAYED, course.play(target + 1))
        assertEquals(ReadingAnswer.HIGHER_THAN_PLAYED, course.play(target - 1))
        assertEquals(ReadingAnswer.RIGHT, course.play(target))
    }

    @Test
    fun onlyNotesReadAtOnceAreCounted() {
        val target = course.next()
        course.play(target + 1)
        course.play(target)

        assertEquals(0, course.streak)
        course.play(course.next())
        assertEquals(1, course.streak)
    }

    @Test
    fun aRowOfRightNotesUnlocksMore() {
        repeat(ReadingCourse.NOTES_TO_UNLOCK - 1) { course.play(course.next()); assertFalse(course.hasJustUnlocked) }
        course.play(course.next())

        assertTrue(course.hasJustUnlocked)
        assertEquals(ReadingLevel.LOW_NATURALS, course.level)
        course.next()
        assertFalse(course.hasJustUnlocked)
        assertEquals(0, course.streak)
    }

    @Test
    fun askingWhereItIsStartsTheRowAgain() {
        course.play(course.next())
        course.next()
        course.giveUp()

        assertEquals(0, course.streak)
    }

    @Test
    fun onlyTheSignsLevelHasSigns() {
        for (level in ReadingLevel.entries) {
            val hasSigns = level.notes.any { StaffPitch.of(it, prefersFlat = false).accidental != null }
            assertEquals("$level", level == ReadingLevel.SHARPS_AND_FLATS, hasSigns)
        }
    }

    @Test
    fun theSignsLevelShowsBothSharpsAndFlats() {
        val finder = FretboardPositionFinder(BassTunings.STANDARD)
        val signs = ReadingLevel.SHARPS_AND_FLATS.notes.mapNotNull { midi ->
            val lesson = Exercise("Note", BassTunings.STANDARD, 60, listOf(finder.positionFor(midi, previousNote = null)))
            StaffScore(lesson).heads.single().single().accidental
        }

        assertEquals(setOf(StaffPitch.Accidental.SHARP, StaffPitch.Accidental.FLAT), signs.toSet())
    }
}
