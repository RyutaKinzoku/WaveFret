package com.example.wavefret.practice.songsearch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SongsToLearnTest {

    @Test
    fun theSongsAreGroupedIntoFourStagesFromFoundationsToSpeed() {
        assertEquals(
            listOf(5, 10, 8, 4),
            LearningStage.entries.map { stage -> SongsToLearn.inStage(stage).size }
        )
    }

    @Test
    fun eachStageKeepsItsTeachingOrder() {
        assertEquals("Stand By Me", SongsToLearn.inStage(LearningStage.FOUNDATIONS).first().title)
        assertEquals("Fry Song (Daddy, Why Did You Eat My Fries?)", SongsToLearn.inStage(LearningStage.GROOVE_AND_FEEL).last().title)
        assertEquals("Why Don't You Do Right?", SongsToLearn.inStage(LearningStage.SWING_AND_WALKING_BASS).first().title)
        assertEquals("Death by Glamour", SongsToLearn.inStage(LearningStage.DYNAMICS_AND_SPEED).last().title)
    }

    @Test
    fun everySongSaysWhatItTeaches() {
        assertTrue(SongsToLearn.all.all { song -> song.title.isNotBlank() && song.artist.isNotBlank() && song.focus.isNotBlank() })
    }

    @Test
    fun aSongIsSearchedForByTitleAndArtist() {
        val song = SongsToLearn.all.first { it.title == "Seven Nation Army" }

        assertEquals("Seven Nation Army The White Stripes", song.searchTitle)
    }
}
