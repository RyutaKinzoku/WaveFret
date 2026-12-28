package com.example.wavefret.common.audio

/**
 * How the synthesized bass plays one note, when not simply plucked.
 *
 * @property brightness How bright it is, 1 being a usual pluck. Type: Double
 * @property extraFade How much faster it fades, per second; a muted string is gone at once. Type: Double
 * @property loudness How loud, 1 being a usual pluck. Type: Double
 * @property soundingShare Share of its length it sounds for. Type: Double
 * @property bendSemitones Frets it is pushed up by after the pluck. Type: Int
 * @property hasVibrato Whether its pitch wavers. Type: Boolean
 */
data class NoteTouch(
    val brightness: Double = 1.0,
    val extraFade: Double = 0.0,
    val loudness: Double = 1.0,
    val soundingShare: Double = 1.0,
    val bendSemitones: Int = 0,
    val hasVibrato: Boolean = false
)
