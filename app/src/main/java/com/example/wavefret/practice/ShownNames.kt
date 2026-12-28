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
        "Four-chord circle" to R.string.title_four_chord_circle,
        "One-string climb" to R.string.title_one_string_climb,
        "Short notes and silence" to R.string.title_short_notes_and_silence,
        "Disco octaves" to R.string.title_disco_octaves,
        "Long notes" to R.string.title_long_notes,
        "Steady eighths" to R.string.title_steady_eighths,
        "Twelve-bar blues" to R.string.title_twelve_bar_blues,
        "Slow minor groove" to R.string.title_slow_minor_groove,
        "String skipping" to R.string.title_string_skipping,
        "Short fast notes" to R.string.title_short_fast_notes,
        "Show-tune two-beat" to R.string.title_show_tune_two_beat,
        "Minor swing walk" to R.string.title_minor_swing_walk,
        "Walking through fourths" to R.string.title_walking_through_fourths,
        "Broken chords in three" to R.string.title_broken_chords_in_three,
        "Fast minor waltz" to R.string.title_fast_minor_waltz,
        "Roots with fills" to R.string.title_roots_with_fills,
        "Loud rock roots" to R.string.title_loud_rock_roots,
        "Tight and muted" to R.string.title_tight_and_muted,
        "Latin one-four-five" to R.string.title_latin_one_four_five,
        "Celebration waltz" to R.string.title_celebration_waltz,
        "Minor show waltz" to R.string.title_minor_show_waltz,
        "Theatre swing" to R.string.title_theatre_swing,
        "Bright pop roots" to R.string.title_bright_pop_roots,
        "Bouncy major roots" to R.string.title_bouncy_major_roots,
        "Major turns minor" to R.string.title_major_turns_minor,
        "Spy minor" to R.string.title_spy_minor,
        "Punk roots" to R.string.title_punk_roots,
        "Fast disco in E minor" to R.string.title_fast_disco_in_e_minor,
        "Two-note chords" to R.string.title_two_note_chords,
        "Bass note, then chord" to R.string.title_bass_note_then_chord,
        "Chords in tenths" to R.string.title_chords_in_tenths,
        "Three-note chords" to R.string.title_three_note_chords,
        "Octaves together" to R.string.title_octaves_together,
        "Chords that slide" to R.string.title_chords_that_slide,
        "Seventh chords" to R.string.title_seventh_chords,
        "Beethoven's Fifth" to R.string.title_beethovens_fifth,
        "Jingle Bells" to R.string.title_jingle_bells,
        "Happy Birthday" to R.string.title_happy_birthday,
        "Happy Birthday (bass part)" to R.string.title_happy_birthday_bass,
        "Las Mañanitas (bass part)" to R.string.title_mananitas_bass,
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
