package com.example.wavefret.common.audio

/**
 * One note for the synthesized bass to play.
 *
 * @property frequencyHz Pitch, in Hz. Type: Double
 * @property startMillis When it starts, from the start of playback. Type: Long
 * @property durationMillis How long it sounds. Type: Long
 */
data class SynthNote(
    val frequencyHz: Double,
    val startMillis: Long,
    val durationMillis: Long
)
