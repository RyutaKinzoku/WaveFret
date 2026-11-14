package com.example.wavefret.practice


/**
 * Geometry for the scrolling tab staff: notes and rests move right-to-left
 * past a fixed playhead line, one spacing per slot of the [LessonTimeline],
 * with the highest string on top as in standard bass tab.
 *
 * @property noteSpacingPx Horizontal distance between consecutive slots. Type: Float
 * @property playheadXPx Horizontal position of the playhead line. Type: Float
 * @property topPaddingPx Vertical position of the top string line. Type: Float
 * @property stringSpacingPx Vertical distance between string lines. Type: Float
 */
class TabStaffLayout(
    private val noteSpacingPx: Float,
    private val playheadXPx: Float,
    private val topPaddingPx: Float,
    private val stringSpacingPx: Float
) {

    /**
     * @param slot Place of a note or rest on the staff, as laid out by [LessonTimeline]. Type: Double
     * @param playheadSlot Slot the staff is scrolled to. Type: Double
     * @return Horizontal center of what is in that slot. Type: Float
     */
    fun slotCenterXPx(slot: Double, playheadSlot: Double): Float {
        return playheadXPx + ((slot - playheadSlot) * noteSpacingPx).toFloat()
    }

    /**
     * @param slot Place of a note or rest on the staff. Type: Double
     * @param playheadSlot Slot the staff is scrolled to. Type: Double
     * @param viewWidthPx Width of the staff view. Type: Float
     * @return True if its center lies on screen, with one spacing of margin on each side. Type: Boolean
     */
    fun isSlotVisible(slot: Double, playheadSlot: Double, viewWidthPx: Float): Boolean =
        slotCenterXPx(slot, playheadSlot) in -noteSpacingPx..viewWidthPx + noteSpacingPx

    /**
     * @param stringIndex String to place, 0 being the lowest. Type: Int
     * @param stringCount Strings in the tuning. Type: Int
     * @return Vertical position of that string's line. Type: Float
     */
    fun stringLineYPx(stringIndex: Int, stringCount: Int): Float {
        return topPaddingPx + (stringCount - 1 - stringIndex) * stringSpacingPx
    }
}
