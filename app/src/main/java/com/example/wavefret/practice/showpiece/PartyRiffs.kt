package com.example.wavefret.practice.showpiece

/** How much work a riff is for someone in their first months. */
enum class RiffEffort { EASY, MEDIUM, HARD }

/**
 * A riff people recognise even when only a bass plays it.
 *
 * @property title Title, also of its lesson. Type: String
 * @property artist Who it is by. Type: String
 * @property effort How much work it is. Type: RiffEffort
 * @property isBuiltIn Whether its notes come with the app (old enough to be in the public domain);
 *   others are looked up with the song finder. Type: Boolean
 * @property impressedListeners Whether it impressed non-musicians in BassBuzz's informal test. Type: Boolean
 */
data class PartyRiff(
    val title: String,
    val artist: String,
    val effort: RiffEffort,
    val isBuiltIn: Boolean = false,
    val impressedListeners: Boolean = false
) {
    /** Words the song finder searches for. Type: String */
    val searchTitle: String get() = "$title $artist"
}

/**
 * Riffs worth learning first for the day someone says "play something".
 * Most bass lines go unnoticed on their own; these carry the tune. The
 * famous songs are those that lists of recognisable bass lines agree on,
 * those that impressed listeners in a test before the others.
 */
object PartyRiffs {

    /** Every riff, in the order suggested. Type: List<PartyRiff> */
    val all: List<PartyRiff> = listOf(
        PartyRiff("Shave and a Haircut", "Traditional", RiffEffort.EASY, isBuiltIn = true),
        PartyRiff("Beethoven's Fifth", "Ludwig van Beethoven", RiffEffort.EASY, isBuiltIn = true),
        PartyRiff("Jingle Bells", "James Lord Pierpont", RiffEffort.EASY, isBuiltIn = true),
        PartyRiff("Happy Birthday", "Patty and Mildred Hill", RiffEffort.EASY, isBuiltIn = true),
        PartyRiff("Las Mañanitas", "Traditional", RiffEffort.EASY, isBuiltIn = true),
        PartyRiff("Las Mañanitas, second half", "Traditional", RiffEffort.EASY, isBuiltIn = true),
        PartyRiff("Habanera", "Georges Bizet", RiffEffort.EASY, isBuiltIn = true),
        PartyRiff("Ode to Joy", "Ludwig van Beethoven", RiffEffort.EASY, isBuiltIn = true),
        PartyRiff("In the Hall of the Mountain King", "Edvard Grieg", RiffEffort.MEDIUM, isBuiltIn = true),
        PartyRiff("Korobeiniki", "Russian folk song", RiffEffort.MEDIUM, isBuiltIn = true),
        PartyRiff("Can-can", "Jacques Offenbach", RiffEffort.HARD, isBuiltIn = true),

        PartyRiff("Seven Nation Army", "The White Stripes", RiffEffort.EASY),
        PartyRiff("Another One Bites the Dust", "Queen", RiffEffort.EASY),
        PartyRiff("Come As You Are", "Nirvana", RiffEffort.EASY),
        PartyRiff("Psycho Killer", "Talking Heads", RiffEffort.EASY),
        PartyRiff("Under Pressure", "Queen and David Bowie", RiffEffort.EASY),
        // Sung as traditional, but it may be by Claudio Ferrer (died 1979), so its notes are not included
        PartyRiff("Qué lindo es el firmamento", "Cumpleaños boricua", RiffEffort.EASY),
        PartyRiff("Beat It", "Michael Jackson", RiffEffort.MEDIUM, impressedListeners = true),
        PartyRiff("La Bamba", "Ritchie Valens", RiffEffort.MEDIUM, impressedListeners = true),
        PartyRiff("Peace Sells", "Megadeth", RiffEffort.MEDIUM, impressedListeners = true),
        PartyRiff("Billie Jean", "Michael Jackson", RiffEffort.MEDIUM),
        PartyRiff("Good Times", "Chic", RiffEffort.MEDIUM),
        PartyRiff("Money", "Pink Floyd", RiffEffort.MEDIUM),
        PartyRiff("Can't Stop", "Red Hot Chili Peppers", RiffEffort.HARD, impressedListeners = true),
        PartyRiff("Hysteria", "Muse", RiffEffort.HARD, impressedListeners = true),
        PartyRiff("Roundabout", "Yes", RiffEffort.HARD, impressedListeners = true)
    )

    /**
     * @param title Title of a riff. Type: String
     * @return The riff, or null if it is not one of these. Type: PartyRiff?
     */
    fun named(title: String): PartyRiff? = all.firstOrNull { it.title == title }
}
