package com.example.wavefret.practice

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Keeps what is written on a note as one line of WaveFret's text format,
 * such as `slap tempo=90 chord=F%23m7`. Names and words are encoded, since
 * they can hold spaces and the sign that starts a comment.
 */
internal object NotationText {

    private const val CHARSET = "UTF-8"
    private const val VALUE_SIGN = '='
    private const val CHORD = "chord"
    private const val LYRIC = "lyric"
    private const val TEMPO = "tempo"
    private const val KEY = "key"
    private const val REPEAT_START = "repeat-start"
    private const val REPEAT_END = "repeat-end"
    private val WHITESPACE = Regex("\\s+")

    /**
     * @param notation What is written on a note. Type: Notation
     * @return It as text, empty if there is nothing. Type: String
     */
    fun write(notation: Notation): String = buildList {
        notation.marks.sorted().mapTo(this, ::nameOf)
        if (notation.startsRepeat) add(REPEAT_START)
        notation.repeatTimes?.let { add("$REPEAT_END$VALUE_SIGN$it") }
        notation.tempoBpm?.let { add("$TEMPO$VALUE_SIGN$it") }
        notation.keyFifths?.let { add("$KEY$VALUE_SIGN$it") }
        notation.chordName?.let { add("$CHORD$VALUE_SIGN${URLEncoder.encode(it, CHARSET)}") }
        notation.lyric?.let { add("$LYRIC$VALUE_SIGN${URLEncoder.encode(it, CHARSET)}") }
    }.joinToString(" ")

    /**
     * @param text What [write] made. Type: String
     * @return What is written on the note. Type: Notation
     * @throws IllegalArgumentException If it holds anything else.
     */
    fun read(text: String): Notation = text.trim().split(WHITESPACE).fold(Notation()) { notation, word ->
        val value = word.substringAfter(VALUE_SIGN, missingDelimiterValue = "")
        when (word.substringBefore(VALUE_SIGN)) {
            REPEAT_START -> notation.copy(startsRepeat = true)
            REPEAT_END -> notation.copy(repeatTimes = numberIn(value, Notation.REPEAT_TIMES))
            TEMPO -> notation.copy(tempoBpm = numberIn(value, Notation.TEMPO_RANGE_BPM))
            KEY -> notation.copy(keyFifths = numberIn(value, KeySignature.RANGE))
            CHORD -> notation.copy(chordName = URLDecoder.decode(value, CHARSET))
            LYRIC -> notation.copy(lyric = URLDecoder.decode(value, CHARSET))
            else -> notation.copy(marks = notation.marks + requireNotNull(NoteMark.entries.find { nameOf(it) == word }) { "'$word' is not a mark" })
        }
    }

    /**
     * @param mark A mark. Type: NoteMark
     * @return Its name in the file. Type: String
     */
    private fun nameOf(mark: NoteMark): String = mark.name.lowercase().replace('_', '-')

    /**
     * @param text A number. Type: String
     * @param range What it can be. Type: IntRange
     * @return It. Type: Int
     */
    private fun numberIn(text: String, range: IntRange): Int = requireNotNull(text.toIntOrNull()?.takeIf { it in range }) { "'$text' is not in $range" }
}
