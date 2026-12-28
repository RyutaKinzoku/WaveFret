package com.example.wavefret.practice.share

import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.LessonMediaSource
import com.example.wavefret.practice.TabTextWriter

/** What a song looks like when it travels between phones: WaveFret's own tab text, without anything that belongs to one phone. */
object SharedSong {

    /**
     * @param song Song to send. Type: Exercise
     * @return The text of its file. Type: String
     */
    fun textOf(song: Exercise): String = TabTextWriter().write(withoutThisPhone(song))

    /**
     * Keeps only what is safe to send and to receive: recordings are files of
     * one phone, and a received file can come from anyone.
     *
     * @param song Song sent or received. Type: Exercise
     * @return The song, with its video if it has a real one. Type: Exercise
     */
    fun withoutThisPhone(song: Exercise): Exercise = song.copy(
        mediaSource = (song.mediaSource as? LessonMediaSource.YouTubeVideo)?.takeIf { it.videoId.matches(YOUTUBE_ID) },
        tempoBpm = song.tempoBpm.coerceIn(TEMPO_RANGE_BPM)
    )

    /**
     * @param title Title of a song. Type: String
     * @return A name any phone or computer accepts, without extension. Type: String
     */
    fun fileNameOf(title: String): String =
        title.replace(NOT_IN_FILE_NAMES, " ").trim().take(LONGEST_NAME).ifEmpty { "WaveFret" }

    /** Tempos the lesson editor accepts too. Type: IntRange */
    val TEMPO_RANGE_BPM = 20..300
    private const val LONGEST_NAME = 60
    private val YOUTUBE_ID = Regex("[A-Za-z0-9_-]{11}")
    private val NOT_IN_FILE_NAMES = Regex("[\\\\/:*?\"<>|\\p{Cntrl}\\s]+")
}
