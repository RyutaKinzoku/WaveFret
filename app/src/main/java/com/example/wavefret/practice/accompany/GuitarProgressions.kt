package com.example.wavefret.practice.accompany

import kotlin.random.Random

/** Chord progressions behind a great many songs, in the keys guitarists like best. */
object GuitarProgressions {

    /**
     * @property pitchClass Its home note, 0 being C. Type: Int
     * @property isMinor Whether it is a minor key. Type: Boolean
     */
    data class Key(val pitchClass: Int, val isMinor: Boolean = false) {
        /** Its home chord. Type: ChordSymbol */
        val chord: ChordSymbol get() = ChordSymbol(pitchClass, if (isMinor) ChordKind.MINOR else ChordKind.MAJOR)
    }

    /**
     * @property name The degrees as musicians write them. Type: String
     * @property isMinor Whether it belongs in a minor key. Type: Boolean
     * @property degrees Distance of each chord from the key's home note, and its kind. Type: List<Pair<Int, ChordKind>>
     */
    data class Progression(val name: String, val isMinor: Boolean, val degrees: List<Pair<Int, ChordKind>>) {
        /**
         * @param key Key to play it in. Type: Key
         * @return Its chords. Type: List<ChordSymbol>
         */
        fun inKey(key: Key): List<ChordSymbol> = degrees.map { (semitones, kind) -> ChordSymbol((key.pitchClass + semitones).mod(12), kind) }
    }

    private val I = 0 to ChordKind.MAJOR
    private val II_MINOR = 2 to ChordKind.MINOR
    private val IV = 5 to ChordKind.MAJOR
    private val V = 7 to ChordKind.MAJOR
    private val VI_MINOR = 9 to ChordKind.MINOR
    private val I_MINOR = 0 to ChordKind.MINOR
    private val III = 3 to ChordKind.MAJOR
    private val IV_MINOR = 5 to ChordKind.MINOR
    private val VI = 8 to ChordKind.MAJOR
    private val VII = 10 to ChordKind.MAJOR

    /** Keys with easy open chords on a guitar. Type: List<Key> */
    val KEYS: List<Key> = listOf(Key(7), Key(0), Key(2), Key(9), Key(4), Key(9, isMinor = true), Key(4, isMinor = true), Key(2, isMinor = true))

    /** Most common first. Type: List<Progression> */
    val ALL: List<Progression> = listOf(
        Progression("I – V – vi – IV", false, listOf(I, V, VI_MINOR, IV)),
        Progression("I – IV – V – I", false, listOf(I, IV, V, I)),
        Progression("I – vi – IV – V", false, listOf(I, VI_MINOR, IV, V)),
        Progression("I – vi – ii – V", false, listOf(I, VI_MINOR, II_MINOR, V)),
        Progression("i – iv – V – i", true, listOf(I_MINOR, IV_MINOR, V, I_MINOR)),
        Progression("i – VII – VI – V", true, listOf(I_MINOR, VII, VI, V)),
        Progression("i – VI – III – VII", true, listOf(I_MINOR, VI, III, VII)),
        Progression("12-bar blues", false, listOf(I, I, I, I, IV, IV, I, I, V, IV, I, V).map { (degree, _) -> degree to ChordKind.SEVENTH })
    )

    /**
     * @param progression A progression. Type: Progression
     * @return Keys it goes in. Type: List<Key>
     */
    fun keysFor(progression: Progression): List<Key> = KEYS.filter { it.isMinor == progression.isMinor }

    /**
     * @param random Picks it; seeded in tests. Type: Random
     * @return Chords the player hasn't seen coming. Type: List<ChordSymbol>
     */
    fun surprise(random: Random = Random.Default): List<ChordSymbol> {
        val first = ALL.random(random)
        val key = keysFor(first).random(random)
        // A second part, as most songs have
        val second = ALL.filter { it.isMinor == first.isMinor && it != first && it.degrees.size == PART_BARS }.random(random)
        return if (first.degrees.size == PART_BARS) first.inKey(key) + first.inKey(key) + second.inKey(key) + second.inKey(key) else first.inKey(key)
    }

    private const val PART_BARS = 4
}
