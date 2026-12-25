package com.example.wavefret.practice.showpiece

/** A part of the "Play something" screen. */
enum class SetlistSection { READY, LEARNING, SUGGESTIONS }

/** One row of the "Play something" screen. */
sealed interface SetlistRow {

    /** Starts a section. @property section Which one. Type: SetlistSection */
    data class Heading(val section: SetlistSection) : SetlistRow

    /** A riff the player can play for people. @property piece The riff. Type: Showpiece */
    data class Ready(val piece: Showpiece) : SetlistRow

    /**
     * A riff being learned.
     *
     * @property piece The riff. Type: Showpiece
     * @property hasLesson False while its tab still has to be found. Type: Boolean
     * @property isNext True for the one to practise now. Type: Boolean
     */
    data class Learning(val piece: Showpiece, val hasLesson: Boolean, val isNext: Boolean) : SetlistRow

    /** Invites someone with an empty list to start. @property riff The riff to start with. Type: PartyRiff */
    data class FirstRiff(val riff: PartyRiff) : SetlistRow

    /** Lets the player add one of their own lessons. */
    data object AddLesson : SetlistRow

    /** A riff people recognise that is not on the list yet. @property riff The riff. Type: PartyRiff */
    data class Suggestion(val riff: PartyRiff) : SetlistRow
}

/** Lays out the "Play something" screen: what the player can do first, then what comes next. */
object SetlistRows {

    /**
     * @param setlist The player's riffs. Type: Setlist
     * @param lessonTitles Titles of every lesson in the app. Type: Set<String>
     * @return The rows, top to bottom. Type: List<SetlistRow>
     */
    fun build(setlist: Setlist, lessonTitles: Set<String>): List<SetlistRow> = buildList {
        val ready = setlist.ready.filter { it.title in lessonTitles }
        if (ready.isNotEmpty()) {
            add(SetlistRow.Heading(SetlistSection.READY))
            ready.mapTo(this) { SetlistRow.Ready(it) }
        }
        val firstRiff = PartyRiffs.all.first().takeIf { setlist.pieces.isEmpty() }
        val suggestions = PartyRiffs.all.filter { it != firstRiff && setlist.pieceNamed(it.title) == null }
        add(SetlistRow.Heading(SetlistSection.LEARNING))
        firstRiff?.let { add(SetlistRow.FirstRiff(it)) }
        setlist.learning.mapTo(this) { SetlistRow.Learning(it, hasLesson = it.title in lessonTitles, isNext = it == setlist.next) }
        add(SetlistRow.AddLesson)
        if (suggestions.isNotEmpty()) {
            add(SetlistRow.Heading(SetlistSection.SUGGESTIONS))
            suggestions.mapTo(this) { SetlistRow.Suggestion(it) }
        }
    }
}
