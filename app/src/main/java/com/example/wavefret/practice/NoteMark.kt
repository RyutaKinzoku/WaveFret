package com.example.wavefret.practice

import com.example.wavefret.common.audio.NoteTouch

/**
 * A sign on a note that says how to play it, as tabs print them.
 *
 * @property symbol What a tab prints for it. Type: String
 */
enum class NoteMark(val symbol: String) {

    /** Touched but not pressed: a click without a pitch. */
    DEAD("x"),

    /** Struck with the thumb. */
    SLAP("S"),

    /** Pulled away from the neck so that it snaps back. */
    POP("P"),

    /** Cut short. */
    STACCATO("."),

    /** Louder than the others. */
    ACCENT(">"),

    /** Damped with the side of the hand. */
    PALM_MUTE("P.M."),

    /** Left sounding until the next note. */
    LET_RING("let ring"),

    /** The pitch wavers. */
    VIBRATO("~~~"),

    /** Only touched over the fret, which rings much higher. */
    HARMONIC("Harm."),

    /** Pushed up by one fret after the pluck. */
    HALF_BEND("½"),

    /** Pushed up by two frets after the pluck. */
    FULL_BEND("full");

    /** Marks that cannot be on the same note. Type: Set<NoteMark> */
    val excluded: Set<NoteMark> get() = EXCLUSIVE.filter { this in it }.flatten().toSet() - this

    /**
     * @param note A note. Type: TabNote
     * @return Whether that note can be played this way. Type: Boolean
     */
    fun canBeOn(note: TabNote): Boolean = when (this) {
        HARMONIC -> !note.isChord && note.fret in HARMONIC_MULTIPLES
        HALF_BEND, FULL_BEND -> !note.isChord && note.fret > 0
        VIBRATO -> note.fret > 0
        else -> true
    }

    /**
     * @param touch How the note is played so far. Type: NoteTouch
     * @return How it is played with this mark as well. Type: NoteTouch
     */
    fun changed(touch: NoteTouch): NoteTouch = when (this) {
        DEAD -> touch.copy(extraFade = 45.0, brightness = touch.brightness * 1.4)
        SLAP -> touch.copy(brightness = touch.brightness * 2.2, extraFade = touch.extraFade + 1.5)
        POP -> touch.copy(brightness = touch.brightness * 3.2, extraFade = touch.extraFade + 3.0)
        STACCATO -> touch.copy(soundingShare = 0.5)
        ACCENT -> touch.copy(loudness = 1.25)
        PALM_MUTE -> touch.copy(brightness = touch.brightness * 0.5, extraFade = touch.extraFade + 7.0)
        VIBRATO -> touch.copy(hasVibrato = true)
        HALF_BEND -> touch.copy(bendSemitones = 1)
        FULL_BEND -> touch.copy(bendSemitones = 2)
        LET_RING, HARMONIC -> touch
    }

    companion object {
        private val EXCLUSIVE = listOf(
            setOf(SLAP, POP), setOf(STACCATO, LET_RING), setOf(PALM_MUTE, LET_RING), setOf(HARMONIC, HALF_BEND), setOf(HARMONIC, FULL_BEND),
            setOf(HALF_BEND, FULL_BEND), setOf(DEAD, HALF_BEND), setOf(DEAD, FULL_BEND), setOf(DEAD, VIBRATO), setOf(DEAD, HARMONIC), setOf(DEAD, LET_RING)
        )

        /** Frets that hide a natural harmonic, with how many times the open string's pitch it has. Type: Map<Int, Int> */
        val HARMONIC_MULTIPLES = mapOf(12 to 2, 7 to 3, 19 to 3, 5 to 4, 24 to 4, 4 to 5, 9 to 5, 16 to 5)
    }
}
