package com.example.wavefret.practice.songsearch

import androidx.annotation.StringRes

/**
 * A song recommended for learning bass, with the skill it teaches. Its
 * bass line isn't part of WaveFret: the song finder looks up a tab or a
 * bass cover for it.
 *
 * @property title Song title. Type: String
 * @property artist Artist, show or genre it comes from. Type: String
 * @property focus What playing it teaches. Type: Int
 * @property stage Stage of the song path it belongs to. Type: LearningStage
 */
data class SongToLearn(
    val title: String,
    val artist: String,
    @param:StringRes val focus: Int,
    val stage: LearningStage
) {
    /** Words the song finder searches for. Type: String */
    val searchTitle: String get() = "$title $artist"
}
