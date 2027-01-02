package com.example.wavefret.practice.songsearch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SongSearchTest {

    private val songSearchLinks = SongSearchLinks()

    @Test
    fun youTubeSearchLooksForBassCovers() {
        assertEquals(
            "https://www.youtube.com/results?search_query=Blue+Lantern+bass+cover",
            songSearchLinks.youTubeBassCoverSearch("Blue Lantern")
        )
    }

    @Test
    fun webSearchLooksForBassTabs() {
        assertEquals(
            "https://www.google.com/search?q=Blue+Lantern+bass+tab",
            songSearchLinks.webBassTabSearch("  Blue Lantern ")
        )
    }

    @Test
    fun specialCharactersAreEncoded() {
        assertEquals(
            "https://www.google.com/search?q=Salt%2FPepper+%26+Friends+bass+tab",
            songSearchLinks.webBassTabSearch("Salt/Pepper & Friends")
        )
    }

    @Test
    fun aBlankSongNameIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { songSearchLinks.youTubeBassCoverSearch("  ") }
    }
}
