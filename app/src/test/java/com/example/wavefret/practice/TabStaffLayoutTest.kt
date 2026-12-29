package com.example.wavefret.practice

import org.junit.Assert.assertEquals
import org.junit.Test

class TabStaffLayoutTest {

    private val tabStaffLayout = TabStaffLayout(
        noteSpacingPx = 100f,
        playheadXPx = 200f,
        topPaddingPx = 20f,
        stringSpacingPx = 50f
    )

    @Test
    fun theSlotAtThePlayheadIsDrawnAtThePlayheadLine() {
        assertEquals(200f, tabStaffLayout.slotCenterXPx(slot = 3.0, playheadSlot = 3.0), 1e-4f)
    }

    @Test
    fun laterSlotsAreDrawnToTheRightByOneSpacingPerSlot() {
        assertEquals(450f, tabStaffLayout.slotCenterXPx(slot = 5.0, playheadSlot = 2.5), 1e-4f)
    }

    @Test
    fun earlierSlotsScrollOffToTheLeft() {
        assertEquals(-100f, tabStaffLayout.slotCenterXPx(slot = 0.0, playheadSlot = 3.0), 1e-4f)
    }

    @Test
    fun roomBeforeASlotMovesOnlyWhatComesAfterIt() {
        val withRoom = TabStaffLayout(100f, 200f, 20f, 50f, roomBeforeSlotPx = mapOf(2 to 60f))

        assertEquals(listOf(200f, 300f, 460f, 560f), (0..3).map { withRoom.slotCenterXPx(it.toDouble(), 0.0) })
        assertEquals("it scrolls past without a jump", 380f, withRoom.slotCenterXPx(1.5, 0.0), 1e-3f)
        assertEquals("and to the left", listOf(-60f, 40f, 200f), (0..2).map { withRoom.slotCenterXPx(it.toDouble(), 2.0) })
    }

    @Test
    fun aTapFindsTheSlotDrawnThere() {
        val withRoom = TabStaffLayout(100f, 200f, 20f, 50f, roomBeforeSlotPx = mapOf(2 to 60f, 5 to 80f))

        for (first in listOf(0.0, 1.5, 4.0)) for (slot in 0..8) assertEquals(slot, withRoom.slotAtXPx(withRoom.slotCenterXPx(slot.toDouble(), first), first))
    }

    @Test
    fun highestStringIsDrawnOnTopLikeStandardTab() {
        assertEquals(20f, tabStaffLayout.stringLineYPx(stringIndex = 3, stringCount = 4), 1e-4f)
    }

    @Test
    fun lowestStringIsDrawnAtTheBottom() {
        assertEquals(170f, tabStaffLayout.stringLineYPx(stringIndex = 0, stringCount = 4), 1e-4f)
    }

    @Test
    fun aRestsSlotIsPlacedLikeANoteOneSpacingPerSlot() {
        assertEquals(350f, tabStaffLayout.slotCenterXPx(slot = 4.0, playheadSlot = 2.5), 1e-4f)
    }

    @Test
    fun aSlotIsVisibleWhenItsCenterFitsOnScreenWithAMargin() {
        assertEquals(true, tabStaffLayout.isSlotVisible(slot = 9.0, playheadSlot = 4.0, viewWidthPx = 600f))
        assertEquals(false, tabStaffLayout.isSlotVisible(slot = 10.0, playheadSlot = 4.0, viewWidthPx = 600f))
        assertEquals(false, tabStaffLayout.isSlotVisible(slot = 0.5, playheadSlot = 4.0, viewWidthPx = 600f))
    }
}
