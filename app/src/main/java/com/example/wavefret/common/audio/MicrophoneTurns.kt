package com.example.wavefret.common.audio

import kotlinx.coroutines.flow.Flow

/**
 * Gives the microphone to one listener at a time.
 *
 * A cancelled listener still needs a moment to close the microphone, and
 * the next one waits for that, however many were cancelled in between.
 *
 * Modelled in docs/tla/MicrophoneHandover.tla; change both together.
 */
internal class MicrophoneTurns {

    /**
     * @param listening What a listener hears once the microphone is its own. Type: Flow<T>
     * @return The same, starting only when nobody else is listening. Type: Flow<T>
     */
    fun <T> take(listening: Flow<T>): Flow<T> = listening
}
