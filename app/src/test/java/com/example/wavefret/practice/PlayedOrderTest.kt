package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.common.time.TempoChange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** A song written with repeat signs, as it is played. Each note's fret is its place in the written song. */
class PlayedOrderTest {

    private fun song(noteCount: Int, vararg signs: Pair<Int, Notation>, rhythm: LessonRhythm = LessonRhythm.oneBeatPerNote(noteCount).copy(beatsPerBar = 4)) = Exercise(
        "Song", BassTunings.STANDARD, 100, List(noteCount) { TabNote(0, it, notation = signs.toMap()[it] ?: Notation()) }, rhythm = rhythm
    )

    private val start = Notation(startsRepeat = true)
    private fun end(times: Int = 2) = Notation(repeatTimes = times)
    private fun frets(song: Exercise) = PlayedOrder(song).lesson.notes.map { it.fret }

    @Test
    fun aSongWithoutRepeatsIsPlayedAsWritten() {
        val written = song(8)
        assertSame(written, PlayedOrder(written).lesson)
        assertEquals((0..7).toList(), PlayedOrder(written).writtenIndices)
    }

    @Test
    fun theBarsBetweenTheSignsArePlayedAgain() {
        // Signs may sit on any note of their bar
        val written = song(16, 6 to start, 9 to end(3))
        val once = (4..11).toList()
        assertEquals((0..11) + once + once + (12..15), frets(written))
        assertEquals(frets(written), PlayedOrder(written).writtenIndices)
        assertEquals(12, PlayedOrder(written).firstPlayed(12) - once.size * 2)
    }

    @Test
    fun withoutAStartItRepeatsFromTheBeginningOrTheLastRepeat() {
        assertEquals((0..7) + (0..7), frets(song(8, 7 to end())))
        assertEquals((0..3) + (0..3) + (4..7) + (4..7), frets(song(8, 3 to end(), 7 to end())))
    }

    @Test
    fun aStartWithoutAnEndDoesNothing() = assertEquals((0..7).toList(), frets(song(8, 4 to start)))

    @Test
    fun aPickupIsPlayedOnce() {
        val rhythm = LessonRhythm.oneBeatPerNote(9).copy(beatsPerBar = 4, pickupBeats = 1.0)
        val played = PlayedOrder(song(9, 8 to end(), rhythm = rhythm)).lesson
        assertEquals((0..8) + (1..8), played.notes.map { it.fret })
        assertEquals(1.0, played.rhythm!!.pickupBeats, 0.0)
    }

    @Test
    fun anUnfinishedLastBarIsFilledBeforeGoingBack() {
        val played = PlayedOrder(song(6, 5 to end())).lesson
        assertEquals(8.0, LessonTimeline(played).noteStartBeat(6), 1e-6)
        assertEquals(16.0, LessonTimeline(played).totalBeats, 1e-6)
    }

    @Test
    fun aNoteHeldOverTheSignIsCutThereAndPluckedAgainAfterGoingBack() {
        // The second note lasts from beat 3 to 5, across the bar line where the repeat starts
        val rhythm = LessonRhythm(listOf(3.0, 2.0, 3.0), listOf(0.0, 0.0, 0.0), beatsPerBar = 4)
        val played = PlayedOrder(song(3, 2 to Notation(startsRepeat = true, repeatTimes = 2), rhythm = rhythm)).lesson
        assertEquals(listOf(0, 1, 2, 1, 2), played.notes.map { it.fret })
        assertEquals(listOf(3.0, 2.0, 3.0, 1.0, 3.0), played.rhythm!!.noteBeats)
    }

    @Test
    fun writingItOutTwiceChangesNothing() {
        val played = PlayedOrder(song(16, 4 to start, 11 to end(2), 13 to Notation(tempoBpm = 60))).lesson
        assertSame(played, PlayedOrder(played).lesson)
    }

    @Test
    fun goingBackAlsoGoesBackToTheTempoThere() {
        val written = song(8, 4 to Notation(tempoBpm = 60, repeatTimes = 2))
        assertEquals(listOf(TempoChange(4.0, 60)), written.tempoMap.changes)
        assertEquals(listOf(TempoChange(4.0, 60), TempoChange(8.0, 100), TempoChange(12.0, 60)), PlayedOrder(written).lesson.tempoMap.changes)
    }

    @Test
    fun signsNeedWrittenBars() {
        val rhythm = LessonRhythm.oneBeatPerNote(8)
        val withoutBars = song(8, 4 to Notation(tempoBpm = 60, repeatTimes = 2), rhythm = rhythm)
        assertSame(withoutBars, PlayedOrder(withoutBars).lesson)
        assertTrue(withoutBars.tempoMap.changes.isEmpty())
    }

    @Test
    fun aSlowerRunSlowsEveryTempo() {
        val written = song(8, 0 to Notation(tempoBpm = 120), 4 to Notation(tempoBpm = 60))
        assertEquals(120, written.tempoMap.startBpm)
        val slow = PracticeSpeed.SLOW.applyTo(written)
        assertEquals(60, slow.tempoMap.startBpm)
        assertEquals(listOf(TempoChange(4.0, 30)), slow.tempoMap.changes)
    }

    @Test
    fun aPartStartsAtTheTempoInForceThere() {
        val written = song(12, 4 to Notation(tempoBpm = 60))
        assertEquals(60, written.excerpt(8..11).tempoMap.startBpm)
        assertEquals(60, written.excerpt(6..11).tempoBpm)
        assertEquals(100, written.excerpt(0..3).tempoBpm)
    }
}
