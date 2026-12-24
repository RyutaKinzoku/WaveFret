package com.example.wavefret.practice.jam

/**
 * What the jam remembers about the player and their phone.
 *
 * @property level Their level; its whole part is the newest skill. Type: Double
 * @property bestRun Most notes in a row, ever. Type: Int
 * @property setsPlayed Sets finished. Type: Int
 * @property delaySeconds The delay learned for each way of listening, such as "speaker". Type: Map<String, Double>
 */
data class JamProfile(
    val level: Double = 1.0,
    val bestRun: Int = 0,
    val setsPlayed: Int = 0,
    val delaySeconds: Map<String, Double> = emptyMap()
)
