package com.example.wavefret.practice

import org.junit.Assert.assertEquals
import org.junit.Test

/** While writing, the notes before the selected one stay in sight. */
class WritingScrollTest {

    private val scroll = WritingScroll()

    @Test
    fun aShortSongDoesNotMove() {
        for (selected in 0..3) scroll.keepInSight(selected, columns = 5.0)

        assertEquals(0.0, scroll.firstSlot, 0.0)
    }

    @Test
    fun theSelectedNoteKeepsOneAfterItAndTheRestBefore() {
        scroll.keepInSight(selectedSlot = 9, columns = 5.0)

        assertEquals("slots 6 to 10 show", 6.0, scroll.firstSlot, 0.0)
    }

    @Test
    fun goingBackMovesNoFurtherThanNeeded() {
        scroll.keepInSight(9, columns = 5.0)
        scroll.keepInSight(8, columns = 5.0)
        assertEquals(6.0, scroll.firstSlot, 0.0)

        scroll.keepInSight(6, columns = 5.0)
        assertEquals("the one before it shows too", 5.0, scroll.firstSlot, 0.0)
    }

    @Test
    fun draggingStaysWithinTheSong() {
        scroll.keepInSight(9, columns = 5.0)
        scroll.dragBy(slots = -2.5, columns = 5.0, slotCount = 11)
        assertEquals(3.5, scroll.firstSlot, 0.0)

        scroll.dragBy(-10.0, columns = 5.0, slotCount = 11)
        assertEquals(0.0, scroll.firstSlot, 0.0)
        scroll.dragBy(100.0, columns = 5.0, slotCount = 11)
        assertEquals(6.0, scroll.firstSlot, 0.0)
    }

    @Test
    fun aVeryNarrowStaffStillShowsTheSelectedNote() {
        scroll.keepInSight(9, columns = 1.5)

        assertEquals(9.0, scroll.firstSlot, 0.5)
    }
}
