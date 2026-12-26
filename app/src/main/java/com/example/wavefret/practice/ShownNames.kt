package com.example.wavefret.practice

import android.content.res.Resources
import com.example.wavefret.R

/**
 * Translates the names WaveFret gave to its own lessons. A lesson's title is
 * also how progress is stored, so it stays the same in every language and is
 * only translated when shown. Songs and the player's own titles are names
 * and stay as they are.
 */
object ShownNames {

    private val translated = mapOf(
        "Open strings" to R.string.title_open_strings,
        "E minor pentatonic" to R.string.title_e_minor_pentatonic,
        "C major scale" to R.string.title_c_major_scale,
        "Root-fifth groove" to R.string.title_root_fifth_groove,
        "Counting rests" to R.string.title_counting_rests,
        "Staccato eighths" to R.string.title_staccato_eighths,
        "Octave jumps" to R.string.title_octave_jumps,
        "Beethoven's Fifth" to R.string.title_beethovens_fifth,
        "Jingle Bells" to R.string.title_jingle_bells,
        "Happy Birthday" to R.string.title_happy_birthday,
        "Ode to Joy" to R.string.title_ode_to_joy,
        "Habanera" to R.string.title_habanera,
        "In the Hall of the Mountain King" to R.string.title_mountain_king,
        "Korobeiniki" to R.string.title_korobeiniki,
        "Can-can" to R.string.title_can_can,
        "Imported song" to R.string.title_imported_song,
        "Untitled" to R.string.title_untitled,
        "Traditional" to R.string.artist_traditional,
        "Russian folk song" to R.string.artist_russian_folk_song,
        "Jazz standard" to R.string.artist_jazz_standard
    )

    /**
     * @param resources The app's resources. Type: Resources
     * @param storedName A lesson's title or a song's artist as stored. Type: String
     * @return The name in the player's language. Type: String
     */
    fun of(resources: Resources, storedName: String): String = translated[storedName]?.let(resources::getString) ?: storedName
}
