package com.example.wavefret.practice

/**
 * A repeat sign at the edge of a bar.
 *
 * @property slot Slot it comes before, by [LessonTimeline.Event.slot]; one past the last at the end of the song. Type: Int
 * @property pieceIndex Symbol of that slot it comes before, since a long note can last several bars. Type: Int
 * @property isStart Whether the repeated part starts here; otherwise it ends. Type: Boolean
 * @property times How often the part that ends here is played, or null at a start. Type: Int?
 */
internal data class RepeatSign(val slot: Int, val pieceIndex: Int, val isStart: Boolean, val times: Int? = null) {

    companion object {

        /**
         * @param lesson Song as written. Type: Exercise
         * @return Its repeat signs, in order. Type: List<RepeatSign>
         */
        fun allIn(lesson: Exercise): List<RepeatSign> {
            if (lesson.notes.none { it.notation.startsRepeat || it.notation.repeatTimes != null } || !BarLines(lesson).areKnown) return emptyList()
            val timeline = LessonTimeline(lesson)
            val bars = listOf(0 to 0) + StaffScore(lesson).pieces.flatMapIndexed { slot, pieces -> pieces.indices.filter { pieces[it].startsBar }.map { slot to it } }
            val end = timeline.events.size to 0
            val signs = lesson.notes.flatMapIndexed { index, note ->
                val slot = timeline.slotOfNote(index).toInt()
                val bar = bars.indexOfLast { (barSlot, piece) -> barSlot < slot || barSlot == slot && piece == 0 }
                listOfNotNull(
                    bars[bar].takeIf { note.notation.startsRepeat }?.let { RepeatSign(it.first, it.second, isStart = true) },
                    note.notation.repeatTimes?.let { times -> (bars.getOrNull(bar + 1) ?: end).let { RepeatSign(it.first, it.second, isStart = false, times) } }
                )
            }
            // Two notes of a bar can carry the same sign
            return signs.groupBy { Triple(it.slot, it.pieceIndex, it.isStart) }.values
                .map { same -> same.maxBy { it.times ?: 0 } }.sortedWith(compareBy({ it.slot }, { it.pieceIndex }, { it.isStart }))
        }
    }
}
