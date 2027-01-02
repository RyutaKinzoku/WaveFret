package com.example.wavefret.practice.showpiece

/** How much work a riff is for someone in their first months. */
enum class RiffEffort { EASY, MEDIUM, HARD }

/**
 * A riff people recognise even when only a bass plays it.
 *
 * @property title Title, also of its lesson. Type: String
 * @property artist Who it is by. Type: String
 * @property effort How much work it is. Type: RiffEffort
 */
data class PartyRiff(
    val title: String,
    val artist: String,
    val effort: RiffEffort
)

/**
 * Riffs worth learning first for the day someone says "play something".
 * Most bass lines go unnoticed on their own; these carry the tune. All are in
 * the public domain and come with their notes. The player looks up any other
 * song by its name, so the app names none that belongs to someone.
 */
object PartyRiffs {

    /** Every riff, in the order suggested. Type: List<PartyRiff> */
    val all: List<PartyRiff> = listOf(
        PartyRiff("Shave and a Haircut", "Traditional", RiffEffort.EASY),
        PartyRiff("Beethoven's Fifth", "Ludwig van Beethoven", RiffEffort.EASY),
        PartyRiff("Jingle Bells", "James Lord Pierpont", RiffEffort.EASY),
        PartyRiff("Happy Birthday", "Patty and Mildred Hill", RiffEffort.EASY),
        PartyRiff("Las Mañanitas", "Traditional", RiffEffort.EASY),
        PartyRiff("Habanera", "Georges Bizet", RiffEffort.EASY),
        PartyRiff("Ode to Joy", "Ludwig van Beethoven", RiffEffort.EASY),
        PartyRiff("In the Hall of the Mountain King", "Edvard Grieg", RiffEffort.MEDIUM),
        PartyRiff("Korobeiniki", "Russian folk song", RiffEffort.MEDIUM),
        PartyRiff("Can-can", "Jacques Offenbach", RiffEffort.HARD)
    )
}
