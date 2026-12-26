package com.example.wavefret.practice.accompany

import org.junit.Assert.assertEquals
import org.junit.Test

/** Chords the way guitarists write them, in English or in Spanish. */
class ChordSymbolParserTest {

    private val parser = ChordSymbolParser()

    private fun chords(text: String) = (parser.parse(text) as ChordSymbolParser.Parsed.Chords).chords

    private fun named(text: String, latin: Boolean = false) = chords(text).joinToString(" ") { it.name(latin) }

    @Test
    fun englishNames() = assertEquals("C G Am F7", named("C G Am F7"))

    @Test
    fun spanishNamesAreTheSameChords() {
        assertEquals(chords("C G Am F7 Dm B"), chords("Do Sol Lam Fa7 Rem Si"))
        assertEquals("Do Sol Lam Fa♯m", named("C G Am F#m", latin = true))
        assertEquals(chords("Em D"), chords("mim re"))
    }

    @Test
    fun barsCommasAndDashesOnlySeparate() = assertEquals("C G Am Dm7", named("| C - G | Am, [Dm7] |"))

    @Test
    fun dashesBetweenChordsAreNotMinor() {
        assertEquals("C G Am", named("C-G-Am"))
        assertEquals("Am Dm7", named("A- D-7"))
    }

    @Test
    fun signsAndKinds() = assertEquals("F♯m B♭maj7 Esus4 Bdim G7", named("F#m Bbmaj7 Esus4 Bdim G9"))

    @Test
    fun theBassPlaysTheNoteAfterTheSlash() {
        val chord = chords("C/E").single()

        assertEquals("C/E", chord.name(latin = false))
        assertEquals(4, chord.bassPitchClass)
    }

    @Test
    fun aCapoRaisesEveryChord() {
        assertEquals("D A Bm F♯m/A", chords("C G Am Em/G").joinToString(" ") { it.raisedBy(2).name(false) })
    }

    @Test
    fun whatIsNotAChordIsNamed() {
        assertEquals(ChordSymbolParser.Parsed.Unknown("hello"), parser.parse("C hello G"))
        assertEquals(ChordSymbolParser.Parsed.Empty, parser.parse("  | "))
    }

    /** "Fa" is also the start of "Fadd9" and "Faug". */
    @Test
    fun englishFIsNotAlwaysFa() {
        assertEquals("F Faug F♯m", named("Fadd9 F+ Fa#m"))
    }

    @Test
    fun everyChordIsReadBackFromItsName() {
        for (kind in ChordKind.entries) for (root in 0..11) for (bass in listOf(root, (root + 5) % 12)) for (latin in listOf(false, true)) {
            val chord = ChordSymbol(root, kind, bass)
            assertEquals(listOf(chord), chords(chord.name(latin)))
        }
    }
}
