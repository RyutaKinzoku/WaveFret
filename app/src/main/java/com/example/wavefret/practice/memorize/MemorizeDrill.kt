package com.example.wavefret.practice.memorize

import com.example.wavefret.practice.Exercise

/**
 * Memorizes a song: each phrase is heard, then played without the
 * tab; one that needed help is seen once and tried again. Neighbouring
 * phrases are then joined. Nobody is held at a hard phrase, and what is
 * known stays known.
 *
 * @param song The song, or the part of it being learned. Type: Exercise
 * @param known Passages known from earlier days, as in [known]. Type: Set<Int>
 */
class MemorizeDrill(song: Exercise, known: Set<Int> = emptySet()) {

    /**
     * @property notes First and last note. Type: IntRange
     * @property isPair Whether it is two phrases played as one. Type: Boolean
     */
    data class Passage(val notes: IntRange, val isPair: Boolean)

    /** What the player does now. */
    enum class Round { HEAR, WITHOUT_TAB, WITH_TAB }

    /** What a passage just played led to. */
    enum class Outcome {
        /** Played from memory. */
        KNOWN,

        /** It needed help, so it is played with the tab next. */
        LOOK_ONCE,

        /** Played with the tab; now without it. */
        TRY_AGAIN,

        /** Not yet; it comes back another time. */
        LATER
    }

    private val phrases: List<Passage>
    private val passages: List<Passage>

    init {
        val all = Phrases.of(song)
        // A figure that comes back is learned once
        fun List<IntRange>.different() = distinctBy { song.notes.slice(it) }.filter { range -> song.notes.slice(range).any { !it.isDead } }
        phrases = all.different().map { Passage(it, isPair = false) }
        val pairs = all.chunked(2).filter { it.size == 2 }.map { (first, second) -> first.first..second.last }.different()
        passages = phrases + pairs.map { Passage(it, isPair = true) }
    }

    /** Which passages were played from memory, phrases first, by their place in the drill. Type: Set<Int> */
    var known: Set<Int> = known.filter(passages.indices::contains).toSet()
        private set

    /** How many different phrases the song has. Type: Int */
    val phraseCount: Int get() = phrases.size

    /** How many of them the player knows from memory. Type: Int */
    val knownPhraseCount: Int get() = known.count(phrases.indices::contains)

    /** Whether the player knows them all. Type: Boolean */
    val knowsEveryPhrase: Boolean get() = knownPhraseCount == phraseCount

    /** Share of the phrases and pairs known, from 0 to 1. Type: Double */
    val knownShare: Double get() = if (passages.isEmpty()) 1.0 else known.size.toDouble() / passages.size

    /** Whether every phrase and every pair is known, so the whole song comes next. Type: Boolean */
    val knowsEverything: Boolean get() = known.size == passages.size

    /** Passages left, the first being the one to play; everything again for a song already memorized. */
    private val left = ArrayDeque(passages.indices.filter { it !in this.known }.ifEmpty { passages.indices.toList() })
    private var hasLooked = false

    /** What to play now, or null when the drill is over. Type: Passage? */
    val passage: Passage? get() = left.firstOrNull()?.let(passages::get)

    /** Which phrase it is, counting from 1; null for a pair. Type: Int? */
    val phraseNumber: Int? get() = phrases.indexOf(passage).takeIf { it >= 0 }?.plus(1)

    /** Whether there is nothing left to play today. Type: Boolean */
    val isDone: Boolean get() = left.isEmpty()

    /** What the player does now. Type: Round */
    var round: Round = firstRound()
        private set

    /** Starts the passage over by hearing it. */
    fun hearAgain() {
        round = Round.HEAR
    }

    /** The phrase has been heard; now it is the player's turn. */
    fun onHeard() {
        round = Round.WITHOUT_TAB
    }

    /**
     * @param wasHelped Whether a note had to be shown. Type: Boolean
     * @return What the run led to. Type: Outcome
     */
    fun onPlayed(wasHelped: Boolean): Outcome = when {
        round == Round.WITH_TAB -> {
            round = Round.WITHOUT_TAB
            Outcome.TRY_AGAIN
        }
        !wasHelped -> {
            known = known + left.first()
            goOn()
            Outcome.KNOWN
        }
        hasLooked || passage?.isPair == true -> {
            goOn()
            Outcome.LATER
        }
        else -> {
            hasLooked = true
            round = Round.WITH_TAB
            Outcome.LOOK_ONCE
        }
    }

    /** Moves on to the next passage. */
    private fun goOn() {
        left.removeFirst()
        hasLooked = false
        round = firstRound()
    }

    /** @return How the next passage begins; a pair was heard phrase by phrase already. Type: Round */
    private fun firstRound(): Round = if (passage?.isPair == true) Round.WITHOUT_TAB else Round.HEAR
}
