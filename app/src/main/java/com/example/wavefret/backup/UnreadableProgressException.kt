package com.example.wavefret.backup

import java.io.IOException

/**
 * The chosen file can't be restored; nothing was changed.
 *
 * @property reason What is wrong with it. Type: Reason
 * @param cause What reading it threw, if anything. Type: Throwable?
 */
class UnreadableProgressException(val reason: Reason, cause: Throwable? = null) : IOException("Progress file refused: $reason", cause) {

    /** What is wrong with a file. */
    enum class Reason {
        /** WaveFret didn't write it. */
        NOT_PROGRESS,

        /** Part of it is missing or changed. */
        DAMAGED,

        /** A later WaveFret wrote it, with things this one doesn't know. */
        NEWER
    }
}
