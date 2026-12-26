package com.example.wavefret.recording

/**
 * The take that Stop ends. An older one can still be saving when a new one
 * starts, and must not make the app forget the new one when it finishes.
 *
 * Modelled in docs/tla/CameraTakes.tla; change both together.
 */
internal class NewestTake<T : Any> {

    /** The take being recorded or saved, or null. Type: T? */
    var take: T? = null
        private set

    /**
     * @param newTake Take that just started. Type: T
     * @return Unit
     */
    fun begin(newTake: T) {
        take = newTake
    }

    /**
     * @param finishedTake Take that is saved or lost. Type: T
     * @return True if it was the newest take, so nothing is recorded after it. Type: Boolean
     */
    fun end(finishedTake: T): Boolean {
        val wasNewest = take === finishedTake
        if (wasNewest) take = null
        return wasNewest
    }
}
