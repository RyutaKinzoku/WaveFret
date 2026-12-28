package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Notes played the way their marks say, through the pipeline the practice screen listens with. */
class MarkedPracticeTest : PluckedLessons() {

    private val places = listOf("A5", "D7", "E3")

    private fun songWith(mark: String, place: String) =
        TabTextParser(BassTunings.STANDARD).parse("tempo: 60\n$place A2 $place A2\nmark: 1 $mark\nmark: 3 $mark")

    @Test
    fun everyMarkedNoteCountsWhenItIsPlayedAsWritten() = runTest {
        for (mark in NoteMark.entries - NoteMark.DEAD) for (isTempo in listOf(true, false)) {
            for (place in if (mark == NoteMark.HARMONIC) listOf("A12", "D7", "E5") else places) {
                lesson = songWith(mark.name.lowercase().replace('_', '-'), place)
                val end = play(wholeLesson(), isTempo).last()
                if (end.hitCount != 4 || end.missCount != 0) wrong += "$mark $place tempo=$isTempo: ${end.hitCount} hit, ${end.missCount} missed"
            }
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    @Test
    fun theSameNoteOnBothSidesOfADeadOneNeedsTwoPlucks() = runTest {
        for (isTempo in listOf(true, false)) {
            lesson = TabTextParser(BassTunings.STANDARD).parse("tempo: 60\nA3 A3 A3\nmark: 2 dead")
            val played = play(wholeLesson(), isTempo).last()
            if (played.hitCount != 2 || played.missCount != 0) wrong += "all played tempo=$isTempo: ${played.hitCount} hit, ${played.missCount} missed"
            val onlyFirst = play(wholeLesson().take(1), isTempo).last()
            if (onlyFirst.hitCount != 1) wrong += "one played tempo=$isTempo: ${onlyFirst.hitCount} hit"
        }
        assertEquals("", wrong.joinToString("\n"))
    }
}
