package com.example.wavefret.tuner

import com.example.wavefret.common.audio.DecimatingPitchDetector
import com.example.wavefret.common.audio.LowPassFilter
import com.example.wavefret.common.audio.LowPassFilteredPitchDetector
import com.example.wavefret.common.audio.PluckGate
import com.example.wavefret.common.audio.PluckedStringSynthesizer
import com.example.wavefret.common.audio.YinPitchDetector
import com.example.wavefret.common.music.BassTunings
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The tuner says "in tune" only for a string that is, whatever else sounds in the room. */
class TunerHonestyTest {

    private val strings = BassTunings.STANDARD.strings

    /**
     * @param sound What the microphone hears. Type: FloatArray
     * @param stringIndex String being tuned. Type: Int
     * @return Whether the tuner says it is in tune at any time. Type: Boolean
     */
    private fun saysInTune(sound: FloatArray, stringIndex: Int): Boolean {
        val gate = PluckGate()
        val detector = LowPassFilteredPitchDetector(LowPassFilter(1000.0), DecimatingPitchDetector(YinPitchDetector()))
        val tuner = GuidedTuner(BassTunings.STANDARD, passCents = 12.0).apply { select(stringIndex) }
        return (0..sound.size - WINDOW step HOP).any { from ->
            val window = sound.copyOfRange(from, from + WINDOW)
            val pitch = if (gate.hasSignal(window)) detector.detectPitch(window, RATE) else null
            tuner.onReading(pitch, (from + WINDOW) * 1000L / RATE).justTunedStringIndex != null
        }
    }

    /**
     * Someone talking: short syllables whose pitch glides, with pauses.
     *
     * @param seed Which sentence. Type: Int
     * @param level How loud. Type: Float
     * @return The sound. Type: FloatArray
     */
    private fun voice(seed: Int, level: Float): FloatArray {
        val random = Random(seed)
        val sound = FloatArray(SECONDS * RATE)
        var at = random.nextInt(RATE / 4)
        var phase = 0.0
        while (at < sound.size) {
            val length = (random.nextDouble(0.12, 0.45) * RATE).toInt()
            val from = random.nextDouble(85.0, 170.0)
            val to = from * 2.0.pow(random.nextDouble(-0.25, 0.25))
            for (index in 0 until length) {
                if (at + index >= sound.size) break
                val share = index / length.toDouble()
                phase += 2 * PI * (from + (to - from) * share) / RATE
                val tone = (1..8).sumOf { sin(phase * it) / it }
                sound[at + index] = (tone * sin(PI * share)).toFloat() * level
            }
            at += length + (random.nextDouble(0.03, 0.3) * RATE).toInt()
        }
        return sound
    }

    private fun pluck(hz: Double, level: Float): FloatArray =
        FloatArray(RATE / 2) + PluckedStringSynthesizer().pluckTogether(listOf(hz), SECONDS * RATE - RATE / 2, RATE).map { it * level }

    private fun together(first: FloatArray, second: FloatArray) = FloatArray(first.size) { first[it] + second[it] }

    private fun cents(stringIndex: Int, cents: Int) = strings[stringIndex].frequencyHz * 2.0.pow(cents / 1200.0)

    @Test
    fun aStringFarOffIsNeverInTuneWhilePeopleTalk() {
        val wrong = (0..3).flatMap { string ->
            listOf(-300, -200, 200, 300).flatMap { off ->
                (1..3).filter { seed -> saysInTune(together(pluck(cents(string, off), 0.15f), voice(seed + 10 * string, 0.15f)), string) }
                    .map { "${strings[string].name} $off" }
            }
        }
        assertEquals("48 tries", emptyList<String>(), wrong)
    }

    @Test
    fun talkingAloneIsNoString() {
        val wrong = (0..3).flatMap { string -> (1..8).filter { saysInTune(voice(it, 0.3f), string) }.map { strings[string].name } }
        assertEquals("32 tries", emptyList<String>(), wrong)
    }

    @Test
    fun aStringInTuneStillPassesAndSoDoesItOverQuietTalk() {
        for (string in 0..3) {
            assertTrue(strings[string].name, saysInTune(pluck(cents(string, 3), 0.2f), string))
            assertTrue("${strings[string].name} over talk", (1..3).any { saysInTune(together(pluck(cents(string, 0), 0.3f), voice(it, 0.01f)), string) })
        }
    }

    /** One moment near the note, then nothing clear. */
    @Test
    fun aGlimpseOfTheNoteIsNotInTune() {
        val tuner = GuidedTuner(BassTunings.STANDARD)
        for (millis in 0L..3000L step 23) {
            val heard = if (millis in 100L..180L) 41.2 else null
            assertEquals(null, tuner.onReading(heard, millis).justTunedStringIndex)
        }
    }

    /** The thick string tuned down to D is not the D string, and a B is not an E. */
    @Test
    fun anotherNoteThatSharesAnOvertoneIsNotInTune() {
        for ((string, hz) in listOf(2 to 36.7, 0 to 123.6, 1 to 165.0, 3 to 49.0)) {
            val tuner = GuidedTuner(BassTunings.STANDARD).apply { select(string) }
            for (millis in 0L..3000L step 23) assertEquals("$hz on ${strings[string].name}", null, tuner.onReading(hz, millis).justTunedStringIndex)
        }
    }

    /** Turning a peg because of another string is how a bass ends up out of tune. */
    @Test
    fun anotherStringIsRecognizedByItsPitchOrItsOvertones() {
        for (target in 0..3) for (other in 0..3) if (other != target) for (overtone in 1..3) {
            val tuner = GuidedTuner(BassTunings.STANDARD).apply { select(target) }
            val state = (0L..500L step 23).map { tuner.onReading(strings[other].frequencyHz * overtone, it) }.last()
            val isGivenADirection = state.needleCents != null && state.soundsLikeStringIndex == null
            assertTrue("${strings[other].name} x$overtone while tuning ${strings[target].name}", !isGivenADirection)
        }
    }

    @Test
    fun aStringAtAnotherNoteIsNotTakenForAnotherString() {
        for ((string, hz) in listOf(0 to 36.7, 1 to 46.25, 2 to 87.3, 3 to 87.3, 0 to 41.5)) {
            val tuner = GuidedTuner(BassTunings.STANDARD).apply { select(string) }
            val state = tuner.onReading(hz, 0)
            assertTrue("$hz", state.needleCents != null && state.soundsLikeStringIndex == null)
        }
    }

    private companion object {
        const val RATE = 44_100
        const val WINDOW = 4096
        const val HOP = 1024
        const val SECONDS = 5
    }
}
