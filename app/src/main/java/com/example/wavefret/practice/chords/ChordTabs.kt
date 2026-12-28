package com.example.wavefret.practice.chords

/**
 * Lessons for playing chords on the bass, from two notes at once to a bass
 * note answered by a chord. The progressions are the everyday ones of
 * countless songs, not those of any one song.
 */
object ChordTabs {

    /** Names of the lessons, easiest first. Type: List<String> */
    val titles = listOf(
        "Two-note chords", "Bass note, then chord", "Octaves together", "Chords that slide", "Chords in tenths", "Three-note chords", "Seventh chords"
    )

    /** The lessons in WaveFret's tab text. Type: List<String> */
    val all: List<String> = listOf(
        """
        title: Two-note chords
        tempo: 60
        # Root and fifth in G, C and D. Pluck both strings at once, thumb and finger
        E3+A5 E3+A5
        A3+D5 A3+D5
        A5+D7 A5+D7
        E3+A5
        beats: 2 2 2 2 2 2 4
        rests: 0 0 0 0 0 0 0 0
        bar: 4
        """,
        """
        title: Bass note, then chord
        tempo: 70
        # I, vi, IV and V in G, as a waltz: the thumb plays the bass, two fingers answer
        E3 D5+G4 D5+G4
        E0 D2+G0 D2+G0
        A3 D2+G0 D2+G0
        A5 D4+G2 D4+G2
        E3+G4
        beats: 1 1 1 1 1 1 1 1 1 1 1 1 3
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        bar: 3
        """,
        """
        title: Octaves together
        tempo: 70
        # The same note twice, an octave apart, in G, C and D: one shape, moved along the neck
        E3+D5 E3+D5
        A3+G5 A3+G5
        A5+G7 A5+G7
        E3+D5
        beats: 2 2 2 2 2 2 4
        rests: 0 0 0 0 0 0 0 0
        bar: 4
        """,
        """
        title: Chords that slide
        tempo: 60
        # Pluck once, then keep pressing and slide the same shape two frets up or down
        E3+A5 /E5+A7
        A3+D5 /A5+D7
        E8+A10 /E10+A12
        /E8+A10 E3+A5
        beats: 2 2 2 2 2 2 2 2
        rests: 0 0 0 0 0 0 0 0 0
        bar: 4
        """,
        """
        title: Chords in tenths
        tempo: 60
        # G major climbing by step: root and third, an octave apart so they stay clear
        E3+G4 E5+G5
        E7+G7 E8+G9
        E10+G11 E8+G9
        E5+G5 E3+G4
        beats: 2 2 2 2 2 2 2 2
        rests: 0 0 0 0 0 0 0 0 0
        bar: 4
        """,
        """
        title: Three-note chords
        tempo: 60
        # Root, fifth and tenth: I, IV, V and vi in G, a whole chord on your own
        E3+A5+G4 E3+A5+G4
        E8+A10+G9 E8+A10+G9
        E10+A12+G11 E10+A12+G11
        E0+A2+G0 E0+A2+G0
        E3+A5+G4
        beats: 2 2 2 2 2 2 2 2 4
        rests: 0 0 0 0 0 0 0 0 0 0
        bar: 4
        """,
        """
        title: Seventh chords
        tempo: 60
        # Root, seventh and tenth, the sound of blues and jazz: G7, C7, Am7 and D7, all in one place on the hand
        E3+D3+G4 E3+D3+G4
        E8+D8+G9 E8+D8+G9
        E5+D5+G5 E5+D5+G5
        E10+D10+G11 E10+D10+G11
        E3+D3+G4
        beats: 2 2 2 2 2 2 2 2 4
        rests: 0 0 0 0 0 0 0 0 0 0
        bar: 4
        """
    )
}
