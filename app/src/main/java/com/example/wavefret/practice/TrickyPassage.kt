package com.example.wavefret.practice

/**
 * The few notes of a run where it went wrong, to practise on their own
 * instead of playing the whole piece again.
 *
 * @property lesson Those notes, at the speed they were just played. Type: Exercise
 * @property missedNoteIndices Which of them were missed. Type: Set<Int>
 */
data class TrickyPassage(val lesson: Exercise, val missedNoteIndices: Set<Int>) {

    companion object {
        /** Anything shorter is as quick to repeat whole. */
        private const val SHORTEST_PIECE_NOTES = 12
        private const val MOST_HITS_BETWEEN = 2
        private const val FEWEST_MISSES = 2
        private const val NOTES_BEFORE = 2
        private const val NOTES_AFTER = 1
        private const val SHORTEST_NOTES = 4
        private const val LONGEST_NOTES = 8

        /** Triplets do not add up to whole beats exactly. */
        private const val ROUNDING = 0.01

        /**
         * @param run What was played, at the speed it was played. Type: Exercise
         * @param missedNoteIndices Its notes that were missed. Type: Set<Int>
         * @return Its tricky bit, or null if there isn't one. Type: TrickyPassage?
         */
        fun of(run: Exercise, missedNoteIndices: Set<Int>): TrickyPassage? {
            val range = rangeOf(run.noteCount, missedNoteIndices) ?: return null
            val part = run.excerpt(range)
            // Off-beat notes must stay between the clicks, so the passage starts as far into a beat as it did in the piece.
            val restBefore = (LessonTimeline(run).noteStartBeat(range.first) % 1.0).takeIf { it in ROUNDING..1 - ROUNDING } ?: 0.0
            return TrickyPassage(
                lesson = part.copy(
                    noteOnsetsMillis = null,
                    rhythm = part.rhythm?.let { it.copy(
                            restBeatsBefore = listOf(restBefore) + it.restBeatsBefore.drop(1),
                            pickupBeats = it.pickupFrom(-restBefore)
                        ) }
                ),
                missedNoteIndices = missedNoteIndices.filter { it in range }.map { it - range.first }.toSet()
            )
        }

        /**
         * Finds the most misses close together. One stumble often causes the
         * misses after it, so a long stretch keeps its start, not its end.
         *
         * @param noteCount Notes in the piece. Type: Int
         * @param missedNoteIndices Notes that were missed. Type: Set<Int>
         * @return First and last note to practise, or null if misses are few or scattered. Type: IntRange?
         */
        fun rangeOf(noteCount: Int, missedNoteIndices: Set<Int>): IntRange? {
            if (noteCount < SHORTEST_PIECE_NOTES) return null
            val groups = mutableListOf<MutableList<Int>>()
            for (miss in missedNoteIndices.sorted()) {
                val group = groups.lastOrNull()
                if (group != null && miss - group.last() - 1 <= MOST_HITS_BETWEEN) group += miss else groups += mutableListOf(miss)
            }
            val worst = groups.maxByOrNull { it.size }?.takeIf { it.size >= FEWEST_MISSES } ?: return null
            val first = (worst.first() - NOTES_BEFORE).coerceAtLeast(0)
            val last = (worst.last() + NOTES_AFTER).coerceIn(first + SHORTEST_NOTES - 1, first + LONGEST_NOTES - 1)
            return first..last.coerceAtMost(noteCount - 1)
        }
    }
}
