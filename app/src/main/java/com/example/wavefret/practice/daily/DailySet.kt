package com.example.wavefret.practice.daily

/** The parts of a day's practice, in the order suggested. */
enum class DailyPart { WARM_UP, NEW, JAM }

/**
 * Something to open in the practice screen.
 *
 * @property title Title of its lesson. Type: String
 * @property isRiff True to learn it step by step as a riff to play for people, false as a lesson. Type: Boolean
 * @property isMemorized True to go on memorizing its phrases instead of playing it whole. Type: Boolean
 */
data class DailyPiece(val title: String, val isRiff: Boolean, val isMemorized: Boolean = false)

/**
 * Where the player is in today's practice.
 *
 * @property done Parts finished today. Type: Set<DailyPart>
 * @property isRehearsal True if the new part is every song of the coming date instead of one new thing. Type: Boolean
 */
data class DailySet(val done: Set<DailyPart>, private val pieces: Map<DailyPart, DailyPiece>, val isRehearsal: Boolean = false) {

    /** The first unfinished part that has something to play, or null when the day is done. Type: DailyPart? */
    val next: DailyPart? get() = DailyPart.entries.firstOrNull { it !in done && (it == DailyPart.JAM || it in pieces) }

    /** Type: Boolean */
    val isDone: Boolean get() = next == null

    /**
     * @param part A part. Type: DailyPart
     * @return What to play in it, or null for the jam and when there is nothing. Type: DailyPiece?
     */
    fun pieceFor(part: DailyPart): DailyPiece? = pieces[part]

    companion object {

        /** Title a finished jam is recorded under, whatever the app's language. Type: String */
        const val JAM_TITLE = "Jam"
    }
}
