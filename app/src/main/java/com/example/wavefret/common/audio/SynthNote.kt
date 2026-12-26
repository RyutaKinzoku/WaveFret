package com.example.wavefret.common.audio

/**
 * One note for the synthesized bass to play.
 *
 * @property frequencyHz Pitch, in Hz. Type: Double
 * @property startMillis When it starts, from the start of playback. Type: Long
 * @property durationMillis How long it sounds. Type: Long
 * @property chordHz Pitches plucked together with it, in Hz. Type: List<Double>
 */
data class SynthNote(
    val frequencyHz: Double,
    val startMillis: Long,
    val durationMillis: Long,
    val chordHz: List<Double> = emptyList()
)
