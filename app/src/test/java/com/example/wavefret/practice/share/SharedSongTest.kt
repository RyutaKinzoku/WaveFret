package com.example.wavefret.practice.share

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.Arrival
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.LessonMediaSource
import com.example.wavefret.practice.LessonRhythm
import com.example.wavefret.practice.TabNote
import com.example.wavefret.practice.TabTextParser
import com.example.wavefret.practice.songimport.AsciiTabParser
import com.example.wavefret.practice.songimport.SongImporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** A song sent from one phone is the same song on another, and brings nothing it shouldn't. */
class SharedSongTest {

    private val importer = SongImporter(AsciiTabParser(BassTunings.STANDARD), TabTextParser(BassTunings.STANDARD))
    private val song = Exercise(
        "Blues in F# (mine)", BassTunings.STANDARD, 96,
        listOf(TabNote(1, 5, listOf(TabNote(2, 5), TabNote(3, 4))), TabNote(1, 17, listOf(TabNote(2, 17), TabNote(3, 16)), arrival = Arrival.SLIDE), TabNote(0, 2)),
        rhythm = LessonRhythm.of(listOf(4.0, 3.0, 1.0 / 3), listOf(emptyList(), emptyList(), listOf(0.5, 1.0)), listOf(2.0)).copy(beatsPerBar = 4),
        keyFifths = 1
    )

    private fun receive(text: String) = importer.import(text, title = "", tempoBpm = null)

    @Test
    fun aSharedSongArrivesExactlyAsItWasWritten() {
        assertEquals(song, receive(SharedSong.textOf(song)))
    }

    @Test
    fun aRecordingKeptOnThePhoneIsNotSharedButAVideoIs() {
        val recorded = song.copy(noteOnsetsMillis = listOf(0, 500, 900), mediaSource = LessonMediaSource.StoredAudio("my-take.m4a"))
        assertFalse("my-take" in SharedSong.textOf(recorded))
        assertEquals(recorded.copy(mediaSource = null), receive(SharedSong.textOf(recorded)))

        val fromVideo = recorded.copy(mediaSource = LessonMediaSource.YouTubeVideo("a1B2c3D4e5_"))
        assertEquals(fromVideo, receive(SharedSong.textOf(fromVideo)))
    }

    @Test
    fun aFileFromAnyoneCannotPointAtThisPhonesFilesNorAtAnotherPage() {
        assertEquals(null, receive("title: x\nE0 A0\nsource: audio ../../databases/x").mediaSource)
        assertEquals(null, receive("title: x\nE0 A0\nsource: youtube \"><script>").mediaSource)
        assertEquals(300, receive("title: x\ntempo: 99999\nE0 A0").tempoBpm)
        assertEquals(20, receive("title: x\ntempo: 1\nE0 A0").tempoBpm)
    }

    @Test
    fun theFileIsNamedAfterTheSong() {
        assertEquals("Blues in F# (mine)", SharedSong.fileNameOf(song.title))
        assertEquals("AC DC .. riff", SharedSong.fileNameOf("AC/DC ../ riff\n"))
        assertEquals("WaveFret", SharedSong.fileNameOf(" / "))
        assertEquals(60, SharedSong.fileNameOf("a".repeat(500)).length)
    }
}
