package com.example.wavefret.practice

/**
 * Suggests which finger of the fretting hand presses each note: 1 for the
 * index, 2 for the middle and 4 for the little finger, which spares a
 * beginner the stretch of one finger per fret on a bass's long low frets.
 *
 * It looks at the piece as a whole and suggests nothing unless the hand can
 * stay where it is, because a wrong finger is worse than none.
 */
object FingerNumbers {

    private val FIRST_FRETS = 1..3
    private const val INDEX = 1
    private const val MIDDLE = 2
    private const val LITTLE = 4

    /**
     * @param notes Notes of a piece, or of a bit of it. Type: List<TabNote>
     * @param indexFret Where the whole piece keeps the index finger; see [indexFretOf]. Type: Int?
     * @return The finger for each, or null for an open string; all null where no finger is certain. Type: List<Int?>
     */
    fun of(notes: List<TabNote>, indexFret: Int? = indexFretOf(notes)): List<Int?> =
        notes.map { note -> if (indexFret == null || note.fret == 0) null else fingerAt(note.fret - indexFret) }

    /**
     * @param notes Notes of a whole piece. Type: List<TabNote>
     * @return The fret its index finger stays at, or null where that isn't certain. Type: Int?
     */
    fun indexFretOf(notes: List<TabNote>): Int? {
        val frets = notes.map { it.fret }.filter { it > 0 }
        return when {
            frets.isEmpty() || notes.any(::needsMoreThanAFinger) -> null
            frets.all { it in FIRST_FRETS } -> FIRST_FRETS.first
            frets.max() - frets.min() == FIRST_FRETS.last - FIRST_FRETS.first -> frets.min()
            else -> null
        }
    }

    /**
     * @param fretsAboveIndex Frets between the note and the index finger. Type: Int
     * @return The finger that lies there. Type: Int
     */
    private fun fingerAt(fretsAboveIndex: Int): Int = when (fretsAboveIndex) {
        0 -> INDEX
        1 -> MIDDLE
        else -> LITTLE
    }

    /**
     * @param note A note. Type: TabNote
     * @return Whether its place alone doesn't say how it is fretted. Type: Boolean
     */
    private fun needsMoreThanAFinger(note: TabNote): Boolean =
        note.isChord || note.arrival != null || note.isDead || NoteMark.HARMONIC in note.marks
}
