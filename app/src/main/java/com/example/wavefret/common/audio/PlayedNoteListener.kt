package com.example.wavefret.common.audio

import com.example.wavefret.common.music.NoteMapper

/**
 * Turns the microphone's pitch readings into the notes the player plays:
 * a note is heard once the same note is read several times in a row, so
 * a passing wrong reading doesn't count, and a note held on is heard only
 * once; after a silence or a different note it can be heard again.
 * Anything above the bass's last fret is some other sound, such as the
 * app's own chime, and is left out.
 *
 * @property steadyReadings Readings in a row that make a note count. Type: Int
 */
class PlayedNoteListener(private val steadyReadings: Int = DEFAULT_STEADY_READINGS) {

    private var candidateMidi: Int? = null
    private var candidateReadings = 0
    private var lastHeardMidi: Int? = null

    /**
     * @param frequencyHz Pitch read in the latest window, or null for silence. Type: Double?
     * @return The note just heard, as a MIDI number, or null if none is new. Type: Int?
     */
    fun onPitch(frequencyHz: Double?): Int? {
        val midi = frequencyHz?.let(NoteMapper::midiNumberOf)
        if (midi == null) {
            candidateMidi = null
            candidateReadings = 0
            lastHeardMidi = null
            return null
        }
        if (midi > HIGHEST_BASS_MIDI) return null
        if (midi == candidateMidi) candidateReadings++ else {
            candidateMidi = midi
            candidateReadings = 1
        }
        if (candidateReadings < steadyReadings || midi == lastHeardMidi) return null
        lastHeardMidi = midi
        return midi
    }

    private companion object {
        const val DEFAULT_STEADY_READINGS = 4

        /** Fret 24 of the G string. */
        const val HIGHEST_BASS_MIDI = 67
    }
}
