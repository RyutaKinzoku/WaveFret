package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Slides, hammer-ons and pull-offs through the pipeline the practice screen listens with. */
class SlidPracticeTest : PluckedLessons() {

    private val tabs = listOf(
        "A5 /A7 A5", "A3 /A5 /A7 E3", "E3 /E15 A5", "A7 /A5 D5", "A0 ^A2 A3", "A2 ^A0 E3",
        "A5+D5+G4 /A17+D17+G16 E3", "E3+A5 /E5+A7 E3+A5", "E8+G9 /E10+G11 E8+G9"
    )

    /** Plucks what is plucked, a second apart, and slides to the rest. */
    private fun played(slides: Boolean): List<Pluck> {
        val plucks = mutableListOf<Pluck>()
        for (index in lesson.notes.indices) {
            val at = index + 1.0
            if (lesson.arrivalAt(index) == null) plucks += Pluck(at, index, 9.0)
            else if (slides) plucks.last().let { plucks[plucks.lastIndex] = Pluck(it.atSeconds, it.noteIndex, it.heldSeconds, slidesTo = it.slidesTo + (at to index)) }
        }
        return plucks
    }

    @Test
    fun whatIsReachedWithoutAPluckCountsWhenItSounds() = runTest {
        for (tab in tabs) for (isTempo in listOf(true, false)) {
            lesson = TabTextParser(BassTunings.STANDARD).parse("tempo: 60\n$tab")
            val hits = hitTimes(played(slides = true), isTempo)
            if (hits.size != lesson.noteCount || hits.indices.any { hits[it] - (it + 1.0) !in -0.1..0.35 }) wrong += "$tab tempo=$isTempo: $hits"
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    @Test
    fun aSlideThatIsNotPlayedDoesNotCount() = runTest {
        for (tab in tabs) {
            lesson = TabTextParser(BassTunings.STANDARD).parse("tempo: 60\n$tab").excerpt(0..1)
            val hits = play(played(slides = false), isTempo = false).last().hitCount
            if (hits != 1) wrong += "$tab: $hits counted"
        }
        assertEquals("", wrong.joinToString("\n"))
        assertTrue(lesson.noteCount == 2)
    }
}
