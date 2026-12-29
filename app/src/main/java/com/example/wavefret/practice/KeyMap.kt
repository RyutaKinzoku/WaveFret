package com.example.wavefret.practice

/**
 * The key signature at the start of a song and wherever a bar has another one.
 *
 * @property start Signs beside the first clef. Type: KeySignature
 * @property changes New signatures and the beat each begins at, in order. Type: List<Change>
 */
data class KeyMap(val start: KeySignature, val changes: List<Change> = emptyList()) {

    /**
     * @property beat Where its bar begins. Type: Double
     * @property key Signs from there on. Type: KeySignature
     */
    data class Change(val beat: Double, val key: KeySignature)

    /**
     * @param beat A beat. Type: Double
     * @return The signs that hold there. Type: KeySignature
     */
    fun keyAt(beat: Double): KeySignature = changes.lastOrNull { it.beat <= beat }?.key ?: start
}
