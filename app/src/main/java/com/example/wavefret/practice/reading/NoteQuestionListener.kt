package com.example.wavefret.practice.reading

import com.example.wavefret.common.audio.BassPitchReadings
import com.example.wavefret.common.audio.PlayedNoteListener
import com.example.wavefret.practice.TabNote
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/**
 * Hears the answers of a screen that asks for one note at a time. A string
 * out of tune is told apart from a wrong note, and the note before, still
 * ringing, is no answer to the new question until the strings were quiet.
 *
 * @param scope Where it listens, on the main thread. Type: CoroutineScope
 * @param onPlayed Gets each note played, as a MIDI note number. Type: (Int) -> Unit
 * @param onStringTuning Gets what is wrong with the string instead. Type: (StringTuning) -> Unit
 */
class NoteQuestionListener(
    private val scope: CoroutineScope, private val onPlayed: (Int) -> Unit, private val onStringTuning: (StringTuning) -> Unit
) {

    private val bassPitchReadings by lazy { BassPitchReadings() }
    private var playedNoteListener = PlayedNoteListener()
    private var stringTuningWatch = StringTuningWatch()
    private var listeningJob: Job? = null
    private var asked: TabNote? = null
    private var ringingMidi: Int? = null
    private var quietReadings = 0

    /** Whether the microphone is on. Type: Boolean */
    val isOn: Boolean get() = listeningJob != null

    /**
     * @param note The note asked for now, or null while nothing is. Type: TabNote?
     * @param ringingMidi Pitch of the note before, which must not be the new one. Type: Int?
     * @return Unit
     */
    fun ask(note: TabNote?, ringingMidi: Int? = null) {
        asked = note
        this.ringingMidi = ringingMidi
        quietReadings = 0
        stringTuningWatch = StringTuningWatch()
    }

    /** Listens until told to stop; does nothing if it listens already. */
    fun start() {
        if (isOn) return
        playedNoteListener = PlayedNoteListener()
        listeningJob = bassPitchReadings.pitches().onEach(::onPitch).launchIn(scope)
    }

    /** Lets go of the microphone. */
    fun stop() {
        listeningJob?.cancel()
        listeningJob = null
    }

    /**
     * @param frequencyHz Pitch heard, or null for silence. Type: Double?
     * @return Unit
     */
    fun onPitch(frequencyHz: Double?) {
        quietReadings = if (frequencyHz == null) quietReadings + 1 else 0
        if (quietReadings >= QUIET_READINGS) ringingMidi = null
        val stringTuning = asked?.let { stringTuningWatch.onPitch(it, frequencyHz) } ?: StringTuning.FINE
        if (stringTuning != StringTuning.FINE) return onStringTuning(stringTuning)
        val playedMidi = playedNoteListener.onPitch(frequencyHz) ?: return
        if (asked != null && playedMidi != ringingMidi) onPlayed(playedMidi)
    }

    private companion object {
        /** About half a second: a ringing string drops out of the readings for less. */
        const val QUIET_READINGS = 11
    }
}
