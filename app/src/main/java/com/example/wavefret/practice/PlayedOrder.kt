package com.example.wavefret.practice

/**
 * A song as it is played: every repeated part written out as often as its
 * signs say. Editing, sharing and printing keep the signs; hearing and
 * practising use this. First and second endings are not supported.
 *
 * @param written Song with its signs. Type: Exercise
 */
class PlayedOrder(written: Exercise) {

    /** The song without signs, the very same one if it repeats nothing. Type: Exercise */
    val lesson: Exercise

    /** For each note as played, the written one. Type: List<Int> */
    val writtenIndices: List<Int>

    init {
        val stretches = stretchesOf(written)
        if (stretches == null) {
            lesson = written
            writtenIndices = written.notes.indices.toList()
        } else {
            val source = BarCopier.filledToTheBarLine(written)
            val tempoMap = source.tempoMap
            val copier = BarCopier(source, keepsSource = false)
            stretches.forEachIndexed { index, stretch ->
                val firstNote = copier.noteCount
                copier.copy(stretch.start, stretch.end) { notation, isCut ->
                    if (isCut) notation.withoutBarSigns else notation.copy(startsRepeat = false, repeatTimes = null)
                }
                // Going back also goes back to the tempo there
                val tempoBefore = if (index == 0) tempoMap.startBpm else tempoMap.bpmAt(stretches[index - 1].end - ROUNDING_BEATS)
                val tempoHere = tempoMap.bpmAt(stretch.start + ROUNDING_BEATS)
                if (index > 0 && tempoHere != tempoBefore && copier.noteCount > firstNote) copier.writeTempo(firstNote, tempoHere)
            }
            lesson = copier.song()
            writtenIndices = copier.copiedFrom.toList()
        }
    }

    /**
     * @param writtenIndex A note of the written song. Type: Int
     * @return Where it is played for the first time. Type: Int
     */
    fun firstPlayed(writtenIndex: Int): Int = writtenIndices.indexOf(writtenIndex).coerceAtLeast(0)

    /**
     * Beats of the written song played in one go.
     *
     * @property start Type: Double
     * @property end Type: Double
     */
    private data class Stretch(val start: Double, val end: Double)

    private companion object {
        const val ROUNDING_BEATS = 1e-3

        /**
         * @param written Song with its signs. Type: Exercise
         * @return What to play in order, or null if nothing is repeated. Type: List<Stretch>?
         */
        fun stretchesOf(written: Exercise): List<Stretch>? {
            if (written.notes.none { it.notation.repeatTimes != null }) return null
            val bars = BarLines(written)
            if (!bars.areKnown) return null
            val starts = written.notes.indices.filter { written.notes[it].notation.startsRepeat }.map { bars.startOf(requireNotNull(bars.barOf(it))) }
            val timesByEnd = sortedMapOf<Double, Int>()
            written.notes.forEachIndexed { index, note ->
                note.notation.repeatTimes?.let { timesByEnd.merge(bars.startOf(requireNotNull(bars.barOf(index)) + 1), it, ::maxOf) }
            }
            val stretches = mutableListOf<Stretch>()
            var playedTo = 0.0
            // Without a sign to go back to, it is the last repeat or the first full bar
            var goBackTo = bars.startOf(0)
            for ((end, times) in timesByEnd) {
                stretches.goOn(playedTo, end)
                val start = starts.filter { it < end && it >= goBackTo }.maxOrNull() ?: goBackTo.takeIf { it < end } ?: 0.0
                repeat(times - 1) { stretches += Stretch(start, end) }
                playedTo = end
                goBackTo = end
            }
            val total = LessonTimeline(written).totalBeats
            if (total - playedTo > ROUNDING_BEATS) stretches.goOn(playedTo, total)
            return stretches
        }

        /**
         * Plays on: a note held over the bar line is not cut.
         *
         * @param from Where the last stretch ended, in beats. Type: Double
         * @param to Where to play to. Type: Double
         * @return Unit
         */
        fun MutableList<Stretch>.goOn(from: Double, to: Double) {
            val last = popLast()
            this += if (last == null) Stretch(from, to) else last.copy(end = to)
        }

        /** @return The last stretch, taken out, or null if there is none. Type: Stretch? */
        fun MutableList<Stretch>.popLast(): Stretch? = if (isEmpty()) null else removeAt(size - 1)
    }
}
