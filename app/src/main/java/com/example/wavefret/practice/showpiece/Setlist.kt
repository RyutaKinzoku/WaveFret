package com.example.wavefret.practice.showpiece

/**
 * The riffs the player wants to be able to play for people, most wanted
 * first. Each change gives a new list.
 *
 * @property pieces Every riff, in the player's order. Type: List<Showpiece>
 */
data class Setlist(val pieces: List<Showpiece> = emptyList()) {

    /** Riffs the player can play from memory. Type: List<Showpiece> */
    val ready: List<Showpiece> get() = pieces.filter { it.isReady }

    /** Riffs still being learned, most wanted first. Type: List<Showpiece> */
    val learning: List<Showpiece> get() = pieces.filterNot { it.isReady }

    /** The riff to practise now, or null if there is none. Type: Showpiece? */
    val next: Showpiece? get() = learning.firstOrNull()

    /**
     * @param title Lesson title. Type: String
     * @return Its place in the list, or null if it is not listed. Type: Showpiece?
     */
    fun pieceNamed(title: String): Showpiece? = pieces.firstOrNull { it.title == title }

    /**
     * @param title Lesson to learn. Type: String
     * @return The list with it at the end; the same list if it is already there. Type: Setlist
     */
    fun add(title: String): Setlist = if (pieceNamed(title) != null) this else Setlist(pieces + Showpiece(title))

    /**
     * @param title Lesson to take off the list. Type: String
     * @return The list without it. Type: Setlist
     */
    fun remove(title: String): Setlist = Setlist(pieces.filterNot { it.title == title })

    /**
     * @param title Lesson to learn before all others. Type: String
     * @return The list with it first. Type: Setlist
     */
    fun moveToTop(title: String): Setlist = Setlist(pieces.sortedBy { it.title != title })

    /**
     * @param piece A riff after a run. Type: Showpiece
     * @return The list with its progress; added if it was not listed. Type: Setlist
     */
    fun update(piece: Showpiece): Setlist = Setlist(add(piece.title).pieces.map { if (it.title == piece.title) piece else it })
}
