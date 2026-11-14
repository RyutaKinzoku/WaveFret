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
