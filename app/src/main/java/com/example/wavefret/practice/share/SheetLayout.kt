package com.example.wavefret.practice.share

import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.LessonTimeline
import com.example.wavefret.practice.NoteValue
import com.example.wavefret.practice.StaffScore

/**
 * Shares a song out over the lines of a printed sheet, whole bars at a time.
 *
 * All lengths are in half spaces of the staff, from the end of the clef and signatures.
 *
 * @param song Song to print. Type: Exercise
 * @param firstLineWidth Room on the first line, which also has the time signature. Type: Float
 * @param lineWidth Room on every other line. Type: Float
 * @param roomForKey Room the signs of a new key need before a note or rest, 0 where the key stays. Type: (StaffScore, Int) -> Float
 * @param roomForWords Room the words and names of a note need after it. Type: (Int) -> Float
 */
internal class SheetLayout(
    song: Exercise, firstLineWidth: Float, lineWidth: Float, roomForKey: (StaffScore, Int) -> Float = { _, _ -> 0f }, roomForWords: (Int) -> Float = { 0f }
) {

    /**
     * One written symbol; a note held over a bar line has several.
     *
     * @property event The note or rest it belongs to. Type: LessonTimeline.Event
     * @property piece Its length and bar. Type: StaffScore.Piece
     * @property pieceIndex Which one it is of the note's symbols. Type: Int
     * @property left Where its room begins, and a bar line may be. Type: Float
     * @property x Middle of the symbol. Type: Float
     * @property right Where its room ends. Type: Float
     * @property keyRoom How much of it is for the signs of a new key, from its left. Type: Float
     */
    data class Symbol(
        val event: LessonTimeline.Event, val piece: StaffScore.Piece, val pieceIndex: Int, val left: Float, val x: Float, val right: Float, val keyRoom: Float = 0f
    )

    /** The song as written music. Type: StaffScore */
    val score = StaffScore(song)

    /** What each line has, in order. Type: List<List<Symbol>> */
    val lines: List<List<Symbol>>

    init {
        val bars = mutableListOf<MutableList<Symbol>>(mutableListOf())
        for (event in LessonTimeline(song).events) score.pieces[event.slot].forEachIndexed { index, piece ->
            if (piece.startsBar) bars += mutableListOf<Symbol>()
            val keyRoom = if (index == 0) roomForKey(score, event.slot) else 0f
            val before = keyRoom + if (index == 0) roomBefore(event, song) else 0f
            val usualRoom = USUAL_ROOM + (EXTRA_ROOM[piece.symbol.value] ?: 0f)
            val words = if (event is LessonTimeline.NoteEvent && index == 0) roomForWords(event.noteIndex) else 0f
            // They start at the note, so all the room they need is after it
            val after = maxOf(usualRoom / 2, words)
            val room = usualRoom / 2 + after
            bars.last() += Symbol(event, piece, index, 0f, before + usualRoom / 2, before + room, keyRoom)
        }
        val filling = mutableListOf<MutableList<Symbol>>(mutableListOf())
        var used = 0f

        /** @return Room on the line being filled. Type: Float */
        fun room() = if (filling.size == 1) firstLineWidth else lineWidth
        for (bar in bars.filter { it.isNotEmpty() }) {
            val isTooLong = bar.widthOf() > lineWidth
            for (part in if (isTooLong) bar.map { listOf(it) } else listOf(bar)) {
                if (used + part.widthOf() > room() && filling.last().isNotEmpty()) {
                    filling += mutableListOf<Symbol>()
                    used = 0f
                }
                // The clef of a new line already shows the new key
                val placed = if (filling.last().isEmpty()) listOf(part.first().withoutKeyRoom()) + part.drop(1) else part
                filling.last() += placed
                used += placed.widthOf()
            }
        }
        lines = filling.mapIndexed { index, line -> spread(line, if (index == 0) firstLineWidth else lineWidth, isLast = index == filling.lastIndex) }
    }

    /**
     * @param line Symbols with only their own width. Type: List<Symbol>
     * @param width Room on the line. Type: Float
     * @param isLast Whether the song ends there. Type: Boolean
     * @return The symbols one after another, filling the line unless it is the last. Type: List<Symbol>
     */
    private fun spread(line: List<Symbol>, width: Float, isLast: Boolean): List<Symbol> {
        val stretch = width / line.widthOf()
        // A short ending pulled across the page would be hard to read, but one too wide must still fit
        val scale = if (isLast) minOf(1f, stretch) else stretch
        var left = 0f
        return line.map { symbol ->
            symbol.copy(left = left, x = left + symbol.x * scale, right = left + symbol.right * scale).also { left = it.right }
        }
    }

    /** @return It without room for a new key. Type: Symbol */
    private fun Symbol.withoutKeyRoom(): Symbol = copy(x = x - keyRoom, right = right - keyRoom, keyRoom = 0f)

    /** @return Room these symbols need. Type: Float */
    private fun List<Symbol>.widthOf(): Float = sumOf { it.right.toDouble() }.toFloat()

    /**
     * @param event A note or rest. Type: LessonTimeline.Event
     * @param song The song it is in. Type: Exercise
     * @return Room for what is written before it: a sign, or how it is reached. Type: Float
     */
    private fun roomBefore(event: LessonTimeline.Event, song: Exercise): Float {
        if (event !is LessonTimeline.NoteEvent) return 0f
        val signs = if (score.shownHeads[event.noteIndex].any { it.accidental != null }) ROOM_FOR_SIGN else 0f
        return signs + if (song.arrivalAt(event.noteIndex) != null) ROOM_FOR_ARRIVAL else 0f
    }

    private companion object {
        const val USUAL_ROOM = 5.5f
        val EXTRA_ROOM = mapOf(NoteValue.WHOLE to 4f, NoteValue.HALF to 2.5f, NoteValue.QUARTER to 1f)
        const val ROOM_FOR_SIGN = 2f
        const val ROOM_FOR_ARRIVAL = 4f
    }
}
