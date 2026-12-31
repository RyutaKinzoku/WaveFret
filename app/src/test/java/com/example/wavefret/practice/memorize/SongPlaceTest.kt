package com.example.wavefret.practice.memorize

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.BuiltInExercises
import com.example.wavefret.practice.TabTextParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Where the song is, for a player without the tab who got lost. */
class SongPlaceTest {

    private val songs = BuiltInExercises(TabTextParser(BassTunings.STANDARD)).all().associateBy { it.title }
    private val happyBirthday = SongPlace(songs.getValue("Happy Birthday"))

    @Test
    fun thePlaceMovesWithTheClick() {
        assertEquals(SongPlace.Place(phrase = 1, phraseCount = 4, nextStart = 6), happyBirthday.at(0.0))
        assertEquals("until its very beat", SongPlace.Place(1, 4, nextStart = 6), happyBirthday.at(5.9))
        assertEquals(SongPlace.Place(2, 4, nextStart = 12), happyBirthday.at(6.0))
    }

    @Test
    fun theLastPhraseHasNoNextOne() {
        assertEquals(SongPlace.Place(4, 4, nextStart = null), happyBirthday.at(24.5))
        assertEquals("ringing out", SongPlace.Place(4, 4, nextStart = null), happyBirthday.at(26.0))
    }

    @Test
    fun beforeTheFirstNoteThereIsNoPlace() = assertNull(happyBirthday.at(-0.5))

    @Test
    fun aRepeatedPhraseCountsEachTimeItIsPlayed() = assertEquals(3, SongPlace(songs.getValue("Habanera")).at(8.0)?.phrase)

    @Test
    fun aRiffOfOnePhraseNeedsNoPlace() = assertNull(SongPlace(songs.getValue("Shave and a Haircut")).at(1.0))
}
