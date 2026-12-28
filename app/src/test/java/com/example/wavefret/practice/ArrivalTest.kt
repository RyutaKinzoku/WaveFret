package com.example.wavefret.practice

import com.example.wavefret.common.audio.SynthNote
import com.example.wavefret.common.audio.PluckedStringSynthesizer
import com.example.wavefret.common.audio.YinPitchDetector
import com.example.wavefret.common.audio.soundsOf
import com.example.wavefret.common.music.BassTunings
import kotlin.math.abs
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Notes reached without a new pluck: slides, hammer-ons and pull-offs. */
class ArrivalTest {

    private val parser = TabTextParser(BassTunings.STANDARD)

    /** The chord a player copied: A5, D5 and G4 sliding twelve frets up. */
    private val chordSlide = parser.parse("A5+D5+G4 /A17+D17+G16\nbeats: 1 3\nrests: 0 0 0")
    private val start = LessonWriter(LessonWriter.newSong("My song"))

    @Test
    fun aChordSlidesToAnother() {
        assertEquals(Arrival.SLIDE, chordSlide.arrivalAt(1))
        assertNull(chordSlide.arrivalAt(0))
        assertEquals("saved as it was", chordSlide, parser.parse(TabTextWriter().write(chordSlide)))
    }

    @Test
    fun onlyAFrettedStringThatKeepsRingingSlides() {
        fun arrivalOf(tab: String) = parser.parse(tab).arrivalAt(1)
        assertNull("from an open string", arrivalOf("A0 /A5"))
        assertNull("to an open string", arrivalOf("A5 /A0"))
        assertNull("to another string", arrivalOf("A5 /D5"))
        assertNull("to the same fret", arrivalOf("A5 /A5"))
        assertNull("across a rest", arrivalOf("A5 /A7\nbeats: 1 1\nrests: 0 1 0"))
        assertNull("nothing before it", parser.parse("/A5 A7").arrivalAt(0))
        assertEquals("a finger lands beside an open string", Arrival.HAMMER, arrivalOf("A0 ^A2"))
        assertEquals("or leaves one", Arrival.HAMMER, arrivalOf("A2 ^A0"))
        assertNull("a hammer-on is one finger", arrivalOf("A5+D5 ^A7+D7"))
    }

    @Test
    fun aSlideIsWrittenAndTakenBack() {
        val slid = start.chooseFret(3).addNote().chooseFret(5).toggleArrival(Arrival.SLIDE)

        assertEquals(Arrival.SLIDE, slid.lesson.arrivalAt(1))
        assertEquals("moving it keeps the slide", Arrival.SLIDE, slid.chooseFret(7).lesson.arrivalAt(1))
        assertEquals("one or the other", Arrival.HAMMER, slid.toggleArrival(Arrival.HAMMER).lesson.arrivalAt(1))
        assertNull(slid.toggleArrival(Arrival.SLIDE).lesson.arrivalAt(1))
        assertNull("the next note is plucked", slid.addNote().lesson.arrivalAt(2))
        assertNull("what it slid from is gone", slid.addNote().chooseFret(9).toggleArrival(Arrival.SLIDE).select(1).delete().lesson.notes[1].arrival)
    }

    @Test
    fun aNoteThatCannotSlideStaysAsItIs() {
        assertFalse("the first note", start.chooseFret(3).canArrive(Arrival.SLIDE))
        val sameFret = start.chooseFret(3).addNote()
        assertFalse(sameFret.canArrive(Arrival.SLIDE))
        assertEquals(sameFret.lesson, sameFret.toggleArrival(Arrival.SLIDE).lesson)
        assertFalse("a rest", sameFret.addRest().canArrive(Arrival.SLIDE))
    }

    @Test
    fun aPartThatStartsAtTheSlideStartsWithAPluck() {
        assertNull(chordSlide.excerpt(1..1).arrivalAt(0))
        assertNull(LessonPlaybackSchedule().schedule(chordSlide, fromNoteIndex = 1).single().glideMillis)
        assertTrue(LessonPlaybackSchedule().schedule(chordSlide)[1].glideMillis!! > 0)
    }

    @Test
    fun aSlideIsOneSoundThatChangesPitch() = runTest {
        val notes = listOf(SynthNote(73.4, 0, 500), SynthNote(146.8, 500, 500, glideMillis = 120), SynthNote(98.0, 1000, 500))
        val sounds = soundsOf(notes, PluckedStringSynthesizer(), RATE).toList()

        assertEquals(listOf(RATE / 2, RATE / 2, RATE / 2), sounds.map { it.size })
        fun pitchOf(sound: FloatArray, from: Int) = YinPitchDetector().detectPitch(sound.copyOfRange(from, from + 4096), RATE)!!
        assertEquals(73.4, pitchOf(sounds[0], 6_000), 1.0)
        assertEquals("there on its beat", 146.8, pitchOf(sounds[1], 500), 2.0)
        assertTrue("without a click or a gap", abs(sounds[0].last() - sounds[1].first()) < 0.05)
        assertTrue("still ringing", sounds[1].take(4096).maxOf { abs(it) } > 0.1)
        val plain = PluckedStringSynthesizer().pluck(98.0, RATE / 2, RATE, strokeIndex = 2)
        assertTrue("a plucked note sounds as it did", plain.contentEquals(sounds[2]))
    }

    private companion object {
        const val RATE = 44_100
    }
}
