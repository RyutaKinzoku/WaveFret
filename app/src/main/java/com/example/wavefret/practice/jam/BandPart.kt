package com.example.wavefret.practice.jam

import com.example.wavefret.common.audio.DrumSound
import com.example.wavefret.common.audio.KeysSound

/** One sound the band makes during a riff. */
sealed interface BandPart {

    /** When it starts, in quarter beats from the riff's start. Type: Int */
    val slot: Int

    /**
     * @property sound Which drum. Type: DrumSound
     * @property level Loudness, 0..1. Type: Float
     */
    data class Drum(override val slot: Int, val sound: DrumSound, val level: Float) : BandPart

    /**
     * @property sound Which keyboard. Type: KeysSound
     * @property midiNumber Pitch as a MIDI note number. Type: Int
     * @property lengthSlots How long it is held, in quarter beats. Type: Int
     * @property level Loudness, 0..1. Type: Float
     */
    data class Keys(override val slot: Int, val sound: KeysSound, val midiNumber: Int, val lengthSlots: Int, val level: Float) : BandPart

    /**
     * @property note The riff note the band's bassist plays. Type: RiffNote
     */
    data class Bass(val note: RiffNote) : BandPart {
        override val slot: Int get() = note.step * Pulse.SLOTS_PER_STEP
    }
}

/**
 * What the band is asked to do for one time through a riff.
 *
 * @property layers How many players have joined the rhythm section, 0..[FULL_BAND]. Type: Int
 * @property playsRiff True to have the band's bassist play the riff, false to leave it to the player. Type: Boolean
 * @property opensWithCrash True to start on a cymbal. Type: Boolean
 * @property endsWithFill True to end on a drum fill that leads into something new. Type: Boolean
 */
data class BandCue(val layers: Int, val playsRiff: Boolean = false, val opensWithCrash: Boolean = false, val endsWithFill: Boolean = false) {
    companion object {
        /** Layers when everyone is playing. Type: Int */
        const val FULL_BAND = 4
    }
}
