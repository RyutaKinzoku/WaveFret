package com.example.wavefret.practice.accompany

/** Reads a list of chords, one per bar, in English (C, Am) or Spanish (Do, Lam) names. */
class ChordSymbolParser {

    /** What a text turned out to be. */
    sealed interface Parsed {
        /** @property chords The chords in order; never empty. Type: List<ChordSymbol> */
        data class Chords(val chords: List<ChordSymbol>) : Parsed

        /** @property word First word that is not a chord. Type: String */
        data class Unknown(val word: String) : Parsed

        /** Nothing was written. */
        data object Empty : Parsed
    }

    /**
     * @param text What the player typed or pasted. Type: String
     * @return The chords, or the first word that isn't one. Type: Parsed
     */
    fun parse(text: String): Parsed {
        val words = text.replace(BRACKETS_AND_BARS, " ").replace(DASH_BETWEEN_CHORDS, " ").split(BLANK).filter { it.isNotEmpty() && it !in LONE_DASHES }
        if (words.isEmpty()) return Parsed.Empty
        return Parsed.Chords(words.map { chordOf(it) ?: return Parsed.Unknown(it) })
    }

    /**
     * @param word One word. Type: String
     * @return The chord it names, or null. Type: ChordSymbol?
     */
    private fun chordOf(word: String): ChordSymbol? = CHORD_SPELLINGS.firstNotNullOfOrNull { spelling -> spelling.matchEntire(word)?.let(::chordOf) }

    /**
     * @param match A word split into root, kind and bass. Type: MatchResult
     * @return The chord it names, or null if there is no such kind. Type: ChordSymbol?
     */
    private fun chordOf(match: MatchResult): ChordSymbol? {
        val (root, sign, suffix, bass, bassSign) = match.destructured
        val kind = KINDS[suffix] ?: KINDS[suffix.lowercase()] ?: return null
        val rootPitchClass = pitchClassOf(root, sign)
        return ChordSymbol(rootPitchClass, kind, if (bass.isEmpty()) rootPitchClass else pitchClassOf(bass, bassSign))
    }

    /**
     * @param letter Note name, English or Spanish. Type: String
     * @param sign Its sharp or flat, or nothing. Type: String
     * @return The note, 0 being C. Type: Int
     */
    private fun pitchClassOf(letter: String, sign: String): Int {
        val semitones = when (sign) {
            "#", "♯" -> 1
            "b", "♭" -> -1
            else -> 0
        }
        return (PITCH_CLASSES.getValue(letter.lowercase()) + semitones).mod(PITCH_CLASS_COUNT)
    }

    private companion object {
        const val PITCH_CLASS_COUNT = 12
        val PITCH_CLASSES = mapOf(
            "do" to 0, "re" to 2, "mi" to 4, "fa" to 5, "sol" to 7, "la" to 9, "si" to 11,
            "c" to 0, "d" to 2, "e" to 4, "f" to 5, "g" to 7, "a" to 9, "b" to 11
        )

        const val SIGN = "([#♯b♭]?)"
        const val REST = "$SIGN([^/]*)(?:/((?i:do|re|mi|fa|sol|la|si|[a-g]))$SIGN)?"

        /** Spanish names first, as "Do" is not a D; then English ones, as "Fadd9" is an F and not a Fa. */
        val CHORD_SPELLINGS = listOf(Regex("((?i:do|re|mi|fa|sol|la|si))$REST"), Regex("([A-Ga-g])$REST"))
        val BRACKETS_AND_BARS = Regex("[\\[\\](){}|:,;]")
        val DASH_BETWEEN_CHORDS = Regex("[-–—](?=(?i:do|re|mi|fa|sol|la|si|[a-g])(?![a-z]*[^\\sa-z0-9#♯♭/\\-–—]))")
        val BLANK = Regex("\\s+")
        val LONE_DASHES = setOf("-", "–", "—", "/")

        /** Larger chords count as the kind whose bass notes they share. "M7" and "m7" differ, so capitals are tried first. */
        val KINDS: Map<String, ChordKind> = mapOf(
            ChordKind.MAJOR to listOf("", "M", "maj", "5", "6", "add9", "2"),
            ChordKind.MINOR to listOf("m", "min", "-", "m6", "madd9"),
            ChordKind.SEVENTH to listOf("7", "9", "11", "13", "7sus4", "7#9", "7b9"),
            ChordKind.MAJOR_SEVENTH to listOf("maj7", "M7", "Δ", "maj9"),
            ChordKind.MINOR_SEVENTH to listOf("m7", "min7", "-7", "m9", "m11"),
            ChordKind.DIMINISHED to listOf("dim", "dim7", "°", "°7", "o", "o7", "m7b5", "ø"),
            ChordKind.AUGMENTED to listOf("aug", "+", "aug7"),
            ChordKind.SUSPENDED to listOf("sus4", "sus", "sus2", "4")
        ).flatMap { (kind, suffixes) -> suffixes.map { it to kind } }.toMap()
    }
}
