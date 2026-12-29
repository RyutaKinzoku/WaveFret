package com.example.wavefret.practice

import kotlin.math.abs


/**
 * Geometry for the scrolling tab staff: notes and rests move right-to-left
 * past a fixed playhead line, one spacing per slot of the [LessonTimeline], or as much as each lasts, and extra room
 * where a new key is written, with the highest string on top as in standard bass tab.
 *
 * @property noteSpacingPx Horizontal distance between consecutive slots. Type: Float
 * @property playheadXPx Horizontal position of the playhead line. Type: Float
 * @property topPaddingPx Vertical position of the top string line. Type: Float
 * @property stringSpacingPx Vertical distance between string lines. Type: Float
 * @property roomBeforeSlotPx Room needed before some slots, besides their own. Type: Map<Int, Float>
 * @property beforeStartPx Distance between slots before the first one, where each is a beat. Type: Float
 * @property slotWidthsPx Distance from each slot to the next one; empty for the same spacing everywhere. Type: List<Float>
 */
class TabStaffLayout(
    val noteSpacingPx: Float,
    private val playheadXPx: Float,
    private val topPaddingPx: Float,
    private val stringSpacingPx: Float,
    private val roomBeforeSlotPx: Map<Int, Float> = emptyMap(),
    private val slotWidthsPx: List<Float> = emptyList(),
    private val beforeStartPx: Float = noteSpacingPx
) {

    /** How far each slot is from slot 0; after the last one the spacing stays the same. */
    private val starts: DoubleArray = DoubleArray(maxOf(slotWidthsPx.size, (roomBeforeSlotPx.keys.maxOrNull() ?: 0) + 1)).also { starts ->
        for (slot in 1 until starts.size) {
            val width = widthOf(slot - 1)
            // A long note may leave enough room by itself, and then nothing moves out of time
            starts[slot] = starts[slot - 1] + width + extraRoomPx(roomBefore(slot), width)
        }
    }

    /**
     * @param roomPx Room needed between two slots besides their own. Type: Float
     * @param widthPx Distance between them. Type: Float
     * @return What is missing. Type: Float
     */
    private fun extraRoomPx(roomPx: Float, widthPx: Float): Float = if (roomPx == 0f) 0f else (roomPx - (widthPx - noteSpacingPx)).coerceAtLeast(0f)

    /**
     * @param slot A slot. Type: Int
     * @return Distance to the next one, in px, without extra room. Type: Float
     */
    private fun widthOf(slot: Int): Float = slotWidthsPx.getOrNull(slot) ?: slotWidthsPx.lastOrNull() ?: noteSpacingPx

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
    private fun distanceTo(slot: Double): Double {
        if (slot <= 0) return slot * beforeStartPx
        val whole = slot.toInt()
        if (whole >= starts.lastIndex) return starts.last() + (slot - starts.lastIndex) * widthOf(starts.lastIndex)
        return starts[whole] + (slot - whole) * (starts[whole + 1] - starts[whole])
    }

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

    companion object {
        /** Notes shorter than this share of the usual one are drawn closer than they would like. */
        private const val SHORTEST_SHARE = 0.25

        /**
         * One distance per beat for the whole lesson, so that it goes by as steadily as the click.
         *
         * @param beats How long each slot lasts. Type: List<Double>
         * @param usualPx Distance after a slot of the most common length, if the short ones fit too. Type: Float
         * @param neededPx Least distance after a slot. Type: (Int) -> Float
         * @return Distance of one beat. Type: Float
         */
        fun beatWidth(beats: List<Double>, usualPx: Float, neededPx: (Int) -> Float): Float {
            val commonBeats = beats.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key?.takeIf { it > 0 } ?: return usualPx
            val shortest = commonBeats * SHORTEST_SHARE
            return maxOf(usualPx / commonBeats, beats.indices.maxOf { neededPx(it) / maxOf(beats[it], shortest) }).toFloat()
        }

        /**
         * @param beats How long each slot lasts. Type: List<Double>
         * @param usualPx Distance after a slot of the most common length, if the short ones fit too. Type: Float
         * @param neededPx Least distance after a slot. Type: (Int) -> Float
         * @return Distance from each slot to the next. Type: List<Float>
         */
        fun slotWidthsInTime(beats: List<Double>, usualPx: Float, neededPx: (Int) -> Float): List<Float> {
            val beatPx = beatWidth(beats, usualPx, neededPx)
            return beats.map { (it * beatPx).toFloat() }
        }
    }
}
