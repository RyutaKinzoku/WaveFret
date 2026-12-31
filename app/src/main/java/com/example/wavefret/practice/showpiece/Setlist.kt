package com.example.wavefret.practice.showpiece

import com.example.wavefret.practice.Exercise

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
     * Asks for one riff a day, however it goes, so that old riffs never stand in the way of new ones.
     * Those just learned go first, then the one waiting longest.
     *
     * @param today Local day number. Type: Long
     * @return A riff the player knows but should play again today, so that it stays; null if none. Type: Showpiece?
     */
    fun dueOn(today: Long): Showpiece? =
        if (ready.any { it.lastDayPlayedAgain == today }) null else ready.filter { it.isDue(today) }
            .minWithOrNull(compareBy({ it.daysFromMemory == Showpiece.DAYS_TO_STICK }, { it.dueDay }))

    /**
     * @param lessons Every lesson, by title. Type: Map<String, Exercise>
     * @param today Local day number. Type: Long
     * @param warmUp What today warms up on; a known riff waits for the day it is that. Type: String?
     * @return The riff that can be practised right now: one to play again today, or the next to learn, or the
     *   first one for someone new; null if the player has to choose, find a tab or pick a part first. Type: String?
     */
    fun riffToOpen(lessons: Map<String, Exercise>, today: Long, warmUp: String?): String? {
        dueOn(today)?.let { if (it.title == warmUp && it.title in lessons) return it.title }
        val piece = if (pieces.isEmpty()) Showpiece(PartyRiffs.all.first().title) else next ?: return null
        val lesson = lessons[piece.title] ?: return null
        return piece.title.takeUnless { piece.needsPart(lesson) }
    }

    /**
     * @param title Lesson title. Type: String
     * @return Its place in the list, or null if it is not listed. Type: Showpiece?
     */
    fun pieceNamed(title: String): Showpiece? = pieces.firstOrNull { it.title == title }

    /**
     * @param title Lesson to learn. Type: String
     * @return The list with it at the end; the same list if it is already there. Type: Setlist
     */
    fun add(title: String): Setlist = add(Showpiece(title))

    /**
     * @param piece Riff to learn. Type: Showpiece
     * @return The list with it at the end; the same list if its lesson is already there. Type: Setlist
     */
    fun add(piece: Showpiece): Setlist = if (pieceNamed(piece.title) != null) this else Setlist(pieces + piece)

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
