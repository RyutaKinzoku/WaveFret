package com.example.wavefret.practice

import com.example.wavefret.practice.chords.ChordTabs

/**
 * The exercises WaveFret ships with, written in the app's own tab format
 * so they double as examples of it.
 *
 * @property tabTextParser Parser that turns each built-in tab into an Exercise. Type: TabTextParser
 */
class BuiltInExercises(private val tabTextParser: TabTextParser) {

    /** @return Every built-in exercise, easiest first, then the grooves, then riffs to play for people. Type: List<Exercise> */
    fun all(): List<Exercise> = (BUILT_IN_TAB_TEXTS + GrooveTabs.all + ChordTabs.all + PARTY_RIFF_TAB_TEXTS).map(tabTextParser::parse)

    private companion object {
        val BUILT_IN_TAB_TEXTS = listOf(
            """
            title: Open strings
            tempo: 60
            # Every open string, low to high and back
            E0 A0 D0 G0
            G0 D0 A0 E0
            """,
            """
            title: E minor pentatonic
            tempo: 70
            E0 E3 A0 A2 D0 D2 G0 G2
            G2 G0 D2 D0 A2 A0 E3 E0
            """,
            """
            title: C major scale
            tempo: 70
            # One octave from the 3rd fret of the A string
            A3 A5 D2 D3 D5 G2 G4 G5
            """,
            """
            title: Root-fifth groove
            tempo: 80
            # Root and fifth over A, D and E
            A0 E0 A0 E0
            D0 A0 D0 A0
            E0 E7 E0 E7
            """,
            """
            title: Counting rests
            tempo: 70
            # Play a beat, then stop the string for a beat: the rest is part of the groove
            E0 E0 A0 A0 D0 D0 A0 A0
            beats: 1 1 1 1 1 1 1 1
            rests: 0 1 1 1 1 1 1 1 1
            bar: 4
            """,
            """
            title: Staccato eighths
            tempo: 80
            # Short notes: play each eighth and mute it at once, so the silence keeps time
            E0 E0 E3 E0 A0 A0 A2 A0
            beats: 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5
            rests: 0 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5
            bar: 4
            """,
            """
            title: Octave jumps
            tempo: 75
            E3 D5 A3 G5 A5 G7 E5 D7
            """
        )

        /** Tunes people recognise, all in the public domain; see [com.example.wavefret.practice.showpiece.PartyRiffs]. */
        val PARTY_RIFF_TAB_TEXTS = listOf(
            """
            title: Shave and a Haircut
            tempo: 100
            # The knock everyone answers: stop before the last two notes and wait
            A3 E3 E3 A0 E3 A2 A3
            beats: 1 0.5 0.5 1 1 1 1
            rests: 0 0 0 0 0 1 0 1
            bar: 4
            """,
            """
            title: Beethoven's Fifth
            tempo: 100
            # Four notes, the most famous opening there is
            D5 D5 D5 D1
            D3 D3 D3 D0
            beats: 0.5 0.5 0.5 2 0.5 0.5 0.5 2
            rests: 0.5 0 0 0 0.5 0 0 0 0
            bar: 2
            """,
            """
            title: Jingle Bells
            tempo: 110
            A2 A2 A2 A2 A2 A2
            A2 D0 E3 A0 A2
            beats: 1 1 2 1 1 2 1 1 1.5 0.5 4
            rests: 0 0 0 0 0 0 0 0 0 0 0 0
            bar: 4
            """,
            """
            title: Happy Birthday
            tempo: 90
            # In three: the two quick notes lead into each line
            E3 E3 A0 E3 A3 A2
            E3 E3 A0 E3 D0 A3
            E3 E3 G0 D2 A3 A2 A0
            D3 D3 D2 A3 D0 A3
            beats: 0.5 0.5 1 1 1 2 0.5 0.5 1 1 1 2 0.5 0.5 1 1 1 1 1 0.5 0.5 1 1 1 2
            rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
            bar: 3 1
            """,
            """
            title: Las Mañanitas
            tempo: 84
            # Traditional, in three: two quick notes lead in
            D0 D0
            G0 G0 D4 G0
            G2 D4 G0 G2
            G4 G0 G2 G4
            G5 G5 G5
            G4 G2 G0 D4
            G2 G0 D4 G0 G2
            G4 G5 G2
            G0
            beats: 0.5 0.5 1.5 0.5 0.5 0.5 1.5 0.5 0.5 0.5 1.5 0.5 0.5 0.5 2 0.5 0.5 1.5 0.5 0.5 0.5 1 0.5 0.5 0.5 0.5 1 1 1 2
            rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
            bar: 3 1
            """,
            """
            title: Las Mañanitas, second half
            tempo: 84
            G4
            G2 D4 D4 G0 G2
            G4 G0 G4
            G2 D4 D4 G0 G2
            G4 G0 G0
            G5 G5 G5 G5
            G4 G0 D4 G0 G2
            G4 G5 G2
            G0
            beats: 1 1 0.5 0.5 0.5 0.5 1 1 1 1 0.5 0.5 0.5 0.5 2 0.5 0.5 1.5 0.5 0.5 0.5 1 0.5 0.5 0.5 0.5 1 1 1 2
            rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
            bar: 3 1
            """,
            """
            title: Happy Birthday (bass part)
            tempo: 90
            # To play under a guitar or the singing: C G G C, C F C-G C. Wait out the first beat
            A3 E3
            E3 D0
            E3 A2
            A3 E3
            A3 E0
            E1 A0
            A3 E3
            A3
            beats: 2 1 2 1 2 1 2 1 2 1 2 1 2 1 2
            rests: 1 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
            bar: 3 1
            """,
            """
            title: Las Mañanitas (bass part)
            tempo: 84
            # Both halves, to play under a guitar or the singing: G D G C, G D G-C-D G, D G D G, C G G-C-D G
            E3 A2
            D0 A0
            E3 A2
            A3 E3
            E3 A2
            D0 A0
            E3 A3 D0
            E3
            D0 A0
            E3 A2
            D0 A0
            E3 A2
            A3 E3
            E3 D0
            E3 A3 D0
            E3
            beats: 2 1 2 1 2 1 2 1 2 1 2 1 1 1 1 3 2 1 2 1 2 1 2 1 2 1 2 1 1 1 1 2
            rests: 1 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
            bar: 3 1
            """,
            """
            title: Ode to Joy
            tempo: 110
            A2 A2 A3 D0 D0 A3 A2 A0 E3 E3 A0 A2 A2 A0 A0
            A2 A2 A3 D0 D0 A3 A2 A0 E3 E3 A0 A2 A0 E3 E3
            beats: 1 1 1 1 1 1 1 1 1 1 1 1 1.5 0.5 2 1 1 1 1 1 1 1 1 1 1 1 1 1.5 0.5 2
            rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
            bar: 4
            """,
            """
            title: Habanera
            tempo: 100
            # The bass line of the aria, exactly as the cellos play it
            D0 G2 D3 G2
            D0 G2 D3 G2
            D0 G2 D3 G2
            D0 G2 D3 G2
            beats: 1.5 0.5 1 1 1.5 0.5 1 1 1.5 0.5 1 1 1.5 0.5 1 1
            rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
            bar: 2
            """,
            """
            title: In the Hall of the Mountain King
            tempo: 100
            E0 E2 E3 A0 A2 E3 A2
            A1 E2 A1 A0 E1 A0
            E0 E2 E3 A0 A2 E3 A2 D2
            D0 A2 E3 A2 D0
            beats: 0.5 0.5 0.5 0.5 0.5 0.5 1 0.5 0.5 1 0.5 0.5 1 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 2
            rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
            bar: 4
            """,
            """
            title: Korobeiniki
            tempo: 110
            # The tune of the falling-blocks game
            D2 A2 A3 D0 A3 A2
            A0 A0 A3 D2 D0 A3
            A2 A3 D0 D2
            A3 A0 A0
            beats: 1 0.5 0.5 1 0.5 0.5 1 0.5 0.5 1 0.5 0.5 1.5 0.5 1 1 1 1 2
            rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
            bar: 4
            """,
            """
            title: Can-can
            tempo: 120
            E3 A0 A3 A2 A0
            D0 D0 D0 D2 A2 A3
            A0 A0 A0 A3 A2 A0
            E3 G0 D4 D2 D0 A3 A2 A0
            E3
            beats: 2 0.5 0.5 0.5 0.5 1 1 0.5 0.5 0.5 0.5 1 1 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 4
            rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
            bar: 4
            """
        )
    }
}
