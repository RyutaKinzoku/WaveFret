package com.example.wavefret.practice

/** The recording a timed lesson was made from, used for play-along. */
sealed class LessonMediaSource {

    /**
     * An audio file kept in the app's lesson-audio folder.
     *
     * @property fileName Name of the stored file. Type: String
     */
    data class StoredAudio(val fileName: String) : LessonMediaSource()
}
