package com.example.wavefret.practice.daily

import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.showpiece.Showpiece

/**
 * How far the songs for a date are from being played from memory.
 *
 * @param titles Titles of the songs. Type: List<String>
 * @param lessons Every lesson. Type: List<Exercise>
 * @param pieceNamed Finds how far the player has come with a song. Type: (String) -> Showpiece
 */
class GigProgress(titles: List<String>, lessons: List<Exercise>, pieceNamed: (String) -> Showpiece) {

    /**
     * @property title Title of the song. Type: String
     * @property piece How far the player has come with it. Type: Showpiece
     * @property percent The same as a share, 100 once it is ready. Type: Int
     */
    data class Song(val title: String, val piece: Showpiece, val percent: Int)

    /** The songs, in order; one deleted from the library is left out. Type: List<Song> */
    val songs: List<Song> = titles.mapNotNull { title ->
        val lesson = lessons.lastOrNull { it.title == title } ?: return@mapNotNull null
        val piece = pieceNamed(title)
        Song(title, piece, piece.readyPercent(lesson))
    }

    /** All of them together, 100 only once every one is ready; null without songs. Type: Int? */
    val percent: Int? get() = if (songs.isEmpty()) null else songs.sumOf { it.percent } / songs.size
}
