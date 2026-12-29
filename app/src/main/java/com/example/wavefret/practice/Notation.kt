package com.example.wavefret.practice

/**
 * What is written on a note besides where it is played. A tempo, a
 * key and the repeat signs belong to the whole bar the note is in.
 *
 * @property marks How to play it, as written; [TabNote.marks] says which can be. Type: Set<NoteMark>
 * @property chordName Chord written above it, or null. Type: String?
 * @property lyric Words sung on it, or null. Type: String?
 * @property tempoBpm Tempo from its bar on, or null to go on as before. Type: Int?
 * @property keyFifths Sharps of the key signature from its bar on, or flats when negative; 0 for no signs, null to go on as before. Type: Int?
 * @property startsRepeat Whether a repeated part starts with its bar. Type: Boolean
 * @property repeatTimes How often the part that ends with its bar is played, or null if none does. Type: Int?
 */
data class Notation(
    val marks: Set<NoteMark> = emptySet(),
    val chordName: String? = null,
    val lyric: String? = null,
    val tempoBpm: Int? = null,
    val keyFifths: Int? = null,
    val startsRepeat: Boolean = false,
    val repeatTimes: Int? = null
) {
    init {
        require(chordName == null || chordName.isNotBlank() && chordName.length <= LONGEST_CHORD_NAME) { "A chord name needs 1 to $LONGEST_CHORD_NAME letters" }
        require(lyric == null || lyric.isNotBlank() && lyric.length <= LONGEST_LYRIC) { "The words need 1 to $LONGEST_LYRIC letters" }
        require(tempoBpm == null || tempoBpm > 0) { "A tempo must be positive" }
        require(keyFifths == null || keyFifths in KeySignature.RANGE) { "There is no key signature with $keyFifths signs" }
        require(repeatTimes == null || repeatTimes in REPEAT_TIMES) { "A part is played $REPEAT_TIMES times" }
    }

    /**
     * @param mark A way to play the note. Type: NoteMark
     * @return The same with it added, in place of those it excludes, or taken out. Type: Notation
     */
    fun toggle(mark: NoteMark): Notation = copy(marks = if (mark in marks) marks - mark else marks - mark.excluded + mark)

    /** The same without what belongs to the bar. Type: Notation */
    val withoutBarSigns: Notation get() = copy(tempoBpm = null, keyFifths = null, startsRepeat = false, repeatTimes = null)

    /**
     * @param leaving What was written on a note that goes away. Type: Notation
     * @return This with its chord name and its bar's signs, where there are none yet. Type: Notation
     */
    fun inheriting(leaving: Notation): Notation = copy(
        chordName = chordName ?: leaving.chordName,
        tempoBpm = tempoBpm ?: leaving.tempoBpm,
        keyFifths = keyFifths ?: leaving.keyFifths,
        startsRepeat = startsRepeat || leaving.startsRepeat,
        repeatTimes = repeatTimes ?: leaving.repeatTimes
    )

    companion object {
        /** Type: Int */
        const val LONGEST_CHORD_NAME = 12

        /** Type: Int */
        const val LONGEST_LYRIC = 40

        /** How often a repeated part can be played. Type: IntRange */
        val REPEAT_TIMES = 2..9

        /** Tempos that can be written on a bar. Type: IntRange */
        val TEMPO_RANGE_BPM = 20..300
    }
}
