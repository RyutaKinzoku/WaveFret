package com.example.wavefret.practice

/**
 * Which part of a song shows while writing it. It moves only as far as it
 * must, so the notes already written stay in sight.
 */
class WritingScroll {

    /** Slot at the left edge. Type: Double */
    var firstSlot = 0.0
        private set

    /**
     * Shows the selected note, one before it and one after it.
     *
     * @param selectedSlot Slot of the selected note or rest. Type: Int
     * @param columns Slots that fit side by side. Type: Double
     * @return Unit
     */
    fun keepInSight(selectedSlot: Int, columns: Double) {
        val furthest = (selectedSlot - 1.0).coerceAtLeast(0.0)
        val nearest = selectedSlot + 2 - columns
        // Where three don't fit, the selected one goes first
        firstSlot = if (nearest > furthest) selectedSlot.toDouble().coerceAtMost(nearest) else firstSlot.coerceIn(nearest, furthest)
    }

    /**
     * @param slots How far to move on, negative for back. Type: Double
     * @param columns Slots that fit side by side. Type: Double
     * @param slotCount Slots of the song, with the empty place after it. Type: Int
     * @return Unit
     */
    fun dragBy(slots: Double, columns: Double, slotCount: Int) {
        firstSlot = (firstSlot + slots).coerceIn(0.0, (slotCount - columns).coerceAtLeast(0.0))
    }
}
