package com.example.wavefret.practice

import kotlin.math.abs


/**
 * Geometry for the scrolling tab staff: notes and rests move right-to-left
 * past a fixed playhead line, one spacing per slot of the [LessonTimeline] and extra room where a new key is written,
 * with the highest string on top as in standard bass tab.
 *
 * @property noteSpacingPx Horizontal distance between consecutive slots. Type: Float
 * @property playheadXPx Horizontal position of the playhead line. Type: Float
 * @property topPaddingPx Vertical position of the top string line. Type: Float
 * @property stringSpacingPx Vertical distance between string lines. Type: Float
 * @property roomBeforeSlotPx Extra distance before some slots. Type: Map<Int, Float>
 */
class TabStaffLayout(
    val noteSpacingPx: Float,
    private val playheadXPx: Float,
    private val topPaddingPx: Float,
    private val stringSpacingPx: Float,
    private val roomBeforeSlotPx: Map<Int, Float> = emptyMap()
) {

    /**
     * @param slot Place of a note or rest on the staff, as laid out by [LessonTimeline]. Type: Double
     * @param playheadSlot Slot the staff is scrolled to. Type: Double
     * @return Horizontal center of what is in that slot. Type: Float
     */
    fun slotCenterXPx(slot: Double, playheadSlot: Double): Float {
        return playheadXPx + (distanceTo(slot) - distanceTo(playheadSlot)).toFloat()
    }

    /**
     * @param slot A place on the staff. Type: Double
     * @return How far it is from slot 0, passing any extra room little by little. Type: Double
     */
    private fun distanceTo(slot: Double): Double =
        slot * noteSpacingPx + roomBeforeSlotPx.entries.sumOf { (roomySlot, room) -> room * (slot - roomySlot + 1).coerceIn(0.0, 1.0) }

    /**
     * @param slot A note or rest. Type: Int
     * @return Extra room before it. Type: Float
     */
    fun roomBefore(slot: Int): Float = roomBeforeSlotPx[slot] ?: 0f

    /** The most extra room before any slot. Type: Float */
    val mostRoomPx: Float = roomBeforeSlotPx.values.maxOrNull() ?: 0f

    /**
     * @param xPx A horizontal position. Type: Float
     * @param playheadSlot Slot the staff is scrolled to. Type: Double
     * @return The slot whose center is nearest, negative before the first. Type: Int
     */
    fun slotAtXPx(xPx: Float, playheadSlot: Double): Int {
        val distance = distanceTo(playheadSlot) + xPx - playheadXPx
        val furthest = (distance / noteSpacingPx).toInt() + 1
        return (-1..maxOf(furthest, 0)).minBy { abs(distanceTo(it.toDouble()) - distance) }
    }

    /**
     * @param slot Place of a note or rest on the staff. Type: Double
     * @param playheadSlot Slot the staff is scrolled to. Type: Double
     * @param viewWidthPx Width of the staff view. Type: Float
     * @return True if its center lies on screen, with one spacing of margin on each side. Type: Boolean
     */
    fun isSlotVisible(slot: Double, playheadSlot: Double, viewWidthPx: Float): Boolean =
        slotCenterXPx(slot, playheadSlot) in -noteSpacingPx..viewWidthPx + noteSpacingPx + roomBefore(slot.toInt())

    /**
     * @param stringIndex String to place, 0 being the lowest. Type: Int
     * @param stringCount Strings in the tuning. Type: Int
     * @return Vertical position of that string's line. Type: Float
     */
    fun stringLineYPx(stringIndex: Int, stringCount: Int): Float {
        return topPaddingPx + (stringCount - 1 - stringIndex) * stringSpacingPx
    }
}
