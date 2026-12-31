package com.example.wavefret.practice.hands

import com.example.wavefret.practice.TabNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HandCardTest {

    private fun cardsFor(notes: List<TabNote>): List<HandCard> {
        val seen = mutableSetOf<HandCard>()
        return generateSequence { HandCard.nextFor(HandNeeds.of(notes), seen)?.also { seen += it } }.toList()
    }

    @Test
    fun cardsComeOneAtATimeInTheOrderTheyAreNeeded() {
        assertEquals(HandCard.entries.toList(), cardsFor(listOf(TabNote(0, 0), TabNote(1, 3))))
    }

    @Test
    fun aCardWaitsForAPieceThatNeedsIt() {
        assertEquals("open notes on one string", listOf(HandCard.HOLD, HandCard.PLUCK), cardsFor(listOf(TabNote(0, 0))))
        assertEquals("two open strings", listOf(HandCard.HOLD, HandCard.PLUCK, HandCard.MUTE), cardsFor(listOf(TabNote(0, 0), TabNote(1, 0))))
        assertEquals("no finger is suggested", listOf(HandCard.HOLD, HandCard.PLUCK, HandCard.FRET), cardsFor(listOf(TabNote(0, 1), TabNote(0, 7))))
    }

    @Test
    fun aCardIsShownOnce() = assertNull(HandCard.nextFor(HandNeeds.of(listOf(TabNote(0, 3))), HandCard.entries.toSet()))

    @Test
    fun theReminderChangesEveryDayAndOnlyRepeatsWhatWasShown() {
        val seen = setOf(HandCard.HOLD, HandCard.FRET)
        val everything = HandNeeds(isFretted = true, hasFingers = true, usesSeveralStrings = true)

        assertEquals(seen, (10L..11L).map { HandCard.reminderOn(it, everything, seen) }.toSet())
        assertNull(HandCard.reminderOn(10, everything, emptySet()))
        assertEquals(HandCard.entries.toSet(), (0L..4L).map { HandCard.reminderOn(it, everything, HandCard.entries.toSet()) }.toSet())
    }

    @Test
    fun theReminderIsAboutWhatIsPlayed() {
        val openString = HandNeeds.of(listOf(TabNote(0, 0)))

        assertEquals(setOf(HandCard.HOLD, HandCard.PLUCK), (0L..9L).map { HandCard.reminderOn(it, openString, HandCard.entries.toSet()) }.toSet())
    }
}
