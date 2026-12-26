package com.example.wavefret.practice

import com.example.wavefret.common.audio.BassPitchReadings
import com.example.wavefret.common.audio.FakePcmAudioSource
import com.example.wavefret.common.audio.PlayedNoteListener
import com.example.wavefret.common.audio.PluckedStringSynthesizer
import com.example.wavefret.common.audio.StreetSounds
import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.common.music.NoteMapper
import com.example.wavefret.practice.accompany.FollowHearing
import com.example.wavefret.practice.chords.ChordCheck
import com.example.wavefret.practice.chords.ChordShape
import com.example.wavefret.practice.jam.BassListener
import com.example.wavefret.practice.jam.TuneUp
import com.example.wavefret.practice.jam.TuneUpCheck
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Playing beside a street: vehicles are not notes, and notes are still heard. */
class StreetNoiseTest : PluckedLessons() {

    private fun readingsOf(sound: FloatArray) =
        BassPitchReadings(FakePcmAudioSource(sound.toList().chunked(1024).filter { it.size == 1024 }.map { it.toFloatArray() }, SAMPLE_RATE))

    private fun streets(loudness: Double) = (1..3).map { StreetSounds.traffic(STREET_SECONDS, loudness, seed = it) }

    @Test
    fun aStreetAloneIsNoNote() = runTest {
        for (street in streets(QUIET_STREET)) assertEquals(emptyList<Int>(), readingsOf(street).pitches().mapNotNull(PlayedNoteListener()::onPitch).toList())
    }

    @Test
    fun aStreetAloneSaysNothingAboutAChord() = runTest {
        val chord = ChordShape.MAJOR.on(7)
        val chordHz = listOf(chord.expectedFrequencyHz(BassTunings.STANDARD)) + chord.chordHz(BassTunings.STANDARD)
        for (street in streets(LOUD_STREET)) {
            val check = ChordCheck(chordHz)
            assertEquals(emptyList<Any>(), readingsOf(street).sound().mapNotNull { window -> window?.let { check.onSound(it, SAMPLE_RATE) } }.toList())
        }
    }

    /** Before, a street answered "pluck your open E" about three times a second. */
    @Test
    fun aStreetAloneNeitherStartsAScreenNorFollowsAGuitar() {
        var starts = 0
        var followed = 0
        for (street in streets(QUIET_STREET)) {
            val listener = BassListener(SAMPLE_RATE)
            val check = TuneUpCheck(needsQuietFirst = true)
            val followHearing = FollowHearing(SAMPLE_RATE)
            for (at in 0..street.size - 1024 step 1024) {
                val samples = street.copyOfRange(at, at + 1024)
                listener.hear(samples, at / SAMPLE_RATE.toDouble())
                if (check.onPitch(listener.pitchHz()) != TuneUp.Waiting) starts++
                if (followHearing.hear(samples, at / SAMPLE_RATE.toDouble()) != null) followed++
            }
        }
        assertTrue("$starts readings of an open E, $followed notes followed in a minute", starts <= 8 && followed <= 1)
    }

    @Test
    fun notesBesideAStreetAreHeard() = runTest {
        val melody = listOf(28, 33, 31, 38, 40, 43, 36, 45, 29, 41)
        for (street in streets(QUIET_STREET)) {
            melody.forEachIndexed { index, midi ->
                val note = PluckedStringSynthesizer().pluck(NoteMapper.frequencyOf(midi), SAMPLE_RATE * 3 / 2, SAMPLE_RATE, index)
                for (at in note.indices) street[(1 + 1.5 * index).times(SAMPLE_RATE).toInt() + at] += note[at] * 0.1f
            }
            val heard = readingsOf(street).pitches().mapNotNull(PlayedNoteListener()::onPitch).toList()
            assertTrue("$heard", heard.filter { it in melody }.distinct().size == melody.size && heard.size <= melody.size + 2)
        }
    }

    @Test
    fun aLessonBesideAStreetCountsEveryPluckAndNothingElse() = runTest {
        trafficLoudness = QUIET_STREET
        for (title in listOf("Habanera", "Three-note chords")) {
            lesson = lessons.first { it.title == title }
            assertEachPluckCountsOnce(List(5) { Pluck(1.0 + 1.5 * it, it, 9.0) }, isTempo = false, title)
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    private companion object {
        const val STREET_SECONDS = 20
        const val QUIET_STREET = 0.01
        const val LOUD_STREET = 0.03
    }
}
