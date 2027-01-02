package com.example.wavefret.practice.showpiece

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SetlistRowsTest {

    private val lessons = setOf("Ode to Joy", "Jingle Bells", "My song")

    @Test
    fun aNewPlayerSeesWhereToStart() {
        val rows = SetlistRows.build(Setlist(), lessons)

        assertEquals(SetlistRow.Heading(SetlistSection.LEARNING), rows[0])
        assertEquals(SetlistRow.FirstRiff(PartyRiffs.all.first()), rows[1])
        assertEquals(SetlistRow.AddLesson, rows[2])
        assertEquals("the first riff is shown once", PartyRiffs.all.drop(1), rows.filterIsInstance<SetlistRow.Suggestion>().map { it.riff })
    }

    @Test
    fun whatThePlayerCanPlayComesFirst() {
        val setlist = Setlist().add("My song").update(Showpiece("Ode to Joy", stepsDone = 4))

        val rows = SetlistRows.build(setlist, lessons)

        assertEquals(SetlistRow.Heading(SetlistSection.READY), rows[0])
        assertEquals("Ode to Joy", (rows[1] as SetlistRow.Ready).piece.title)
        assertEquals(SetlistRow.Learning(Showpiece("My song"), hasLesson = true, isNext = true), rows[3])
    }

    @Test
    fun listedRiffsAreNotSuggestedAgain() {
        val rows = SetlistRows.build(Setlist().add("Ode to Joy"), lessons)

        assertFalse(rows.any { it is SetlistRow.Suggestion && it.riff.title == "Ode to Joy" })
    }

    @Test
    fun aFamousRiffWithoutALessonStillNeedsATab() {
        val rows = SetlistRows.build(Setlist().add("Lantern Street").add("My song"), lessons)
        val learning = rows.filterIsInstance<SetlistRow.Learning>()

        assertFalse(learning[0].hasLesson)
        assertTrue(learning[1].hasLesson)
        assertEquals(listOf(true, false), learning.map { it.isNext })
    }

    @Test
    fun aReadyRiffWhoseLessonWasDeletedIsNotShownAsPlayable() {
        val setlist = Setlist().update(Showpiece("Gone", stepsDone = 4))

        assertFalse(SetlistRows.build(setlist, lessons).any { it is SetlistRow.Ready })
    }
}
