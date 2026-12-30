package com.example.wavefret.practice.memorize

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.BuiltInExercises
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.TabTextParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cutting a song where its tune breathes. */
class PhrasesTest {

    private val songs = BuiltInExercises(TabTextParser(BassTunings.STANDARD)).all()

    private fun song(title: String): Exercise = songs.first { it.title == title }

    @Test
    fun aSongIsCutWhereItsLinesEnd() =
        assertEquals(listOf(0..5, 6..11, 12..18, 19..24), Phrases.of(song("Happy Birthday")))

    @Test
    fun aRepeatedFigureIsOnePhraseEachTime() =
        assertEquals(listOf(0..3, 4..7, 8..11, 12..15), Phrases.of(song("Habanera")))

    @Test
    fun aShortRiffIsOnePhrase() = assertEquals(listOf(0..6), Phrases.of(song("Habanera").excerpt(0..6)))

    @Test
    fun everyNoteIsInAPhraseShortEnoughToHoldInMind() {
        for (song in songs) {
            val phrases = Phrases.of(song)
            assertEquals(song.title, song.notes.indices.toList(), phrases.flatten())
            assertTrue("${song.title} $phrases", phrases.all { it.count() <= 7 && (it.count() >= 3 || song.noteCount < 3) })
        }
    }
}
