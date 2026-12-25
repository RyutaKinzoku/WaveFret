package com.example.wavefret.practice.jam

/**
 * What the jam remembers about the player and their phone.
 *
 * @property level Their level now, which sets how hard the jam is; its whole part is the newest skill. Type: Double
 * @property bestLevel The highest level they ever reached, which never goes down. Type: Double
 * @property bestRun Most notes in a row, ever. Type: Int
 * @property setsPlayed Sets finished. Type: Int
 * @property delaySeconds The delay learned for each way of listening, such as "speaker". Type: Map<String, Double>
 */
data class JamProfile(
    val level: Double = 1.0,
    val bestRun: Int = 0,
    val setsPlayed: Int = 0,
    val delaySeconds: Map<String, Double> = emptyMap(),
    val bestLevel: Double = level
) {
    /** What they have collected so far. Type: MineralProgress */
    val minerals: MineralProgress get() = MineralProgress(bestLevel, level)
}
