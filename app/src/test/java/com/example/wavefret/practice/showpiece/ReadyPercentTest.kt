package com.example.wavefret.practice.showpiece

import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.memorize.MemorizeDrill
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** How far a song is from being played from memory, for the bar that counts down to a date. */
class ReadyPercentTest {

    private val song: Exercise = com.example.wavefret.practice.BuiltInExercises(com.example.wavefret.practice.TabTextParser(com.example.wavefret.common.music.BassTunings.STANDARD)).all().first { it.title == "Happy Birthday" }

    @Test
    fun itGoesFromNothingToReady() {
        assertEquals(0, Showpiece(song.title).readyPercent(song))
        assertEquals(100, Showpiece(song.title, stepsDone = 4).readyPercent(song))
    }

    @Test
    fun everyGoodRunAndEveryPhraseMovesIt() {
        val runs = generateSequence(Showpiece(song.title)) { it.attempt().finish(100, today = 1).piece }.takeWhile { !it.isReady }.map { it.readyPercent(song) }.toList()
        assertTrue(runs.toString(), runs.zipWithNext().all { (before, after) -> after > before })

        val atLastStep = Showpiece(song.title, stepsDone = 3)
        val phrases = (0..2).map { atLastStep.copy(memorizedPhrases = (0 until it).toSet()).readyPercent(song) }
        assertTrue(phrases.toString(), phrases.zipWithNext().all { (before, after) -> after > before })
    }

    /** Only "ready" is ready, however much is memorized. */
    @Test
    fun itIsNeverFullBeforeTheSongIsReady() {
        val everything = generateSequence(0) { it + 1 }.map { (0..it).toSet() }.first { MemorizeDrill(song, it).knowsEverything }
        assertTrue(Showpiece(song.title, stepsDone = 3, goodRuns = 2, memorizedPhrases = everything).readyPercent(song) < 100)
    }

    /** A bad day must not look like lost work. */
    @Test
    fun aBadRunTakesNothingAway() {
        val piece = Showpiece(song.title, stepsDone = 2, goodRuns = 1)
        assertEquals(piece.readyPercent(song), piece.attempt().finish(4, today = 1).piece.readyPercent(song))
    }

    /** Going through every note in ordinary practice is the first step, wherever it was done. */
    @Test
    fun aSongPlayedBeforeItWasListedStartsWhereThePlayerIs() {
        fun after(title: String, mode: PracticeMode) = Showpiece.startedFrom(song.title, listOf(PracticeResult(title, mode, 90, 9, 1, 0L)))

        assertEquals(1, after(song.title, PracticeMode.WAIT).stepsDone)
        assertEquals("a part is not the song", 0, after(song.title + PracticeResult.PART_SUFFIX, PracticeMode.WAIT).stepsDone)
        assertEquals("half speed is slower than the slow step", 0, after("${song.title} (slow)", PracticeMode.TEMPO).stepsDone)
        assertEquals(0, after("Another song", PracticeMode.WAIT).stepsDone)
    }
}
