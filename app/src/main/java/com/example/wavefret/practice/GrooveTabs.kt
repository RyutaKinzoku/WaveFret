package com.example.wavefret.practice

/**
 * Lessons on the chords and rhythms that well-known songs are built on, for
 * songs whose own notes can't be included. Chord progressions and common
 * patterns belong to everyone; melodies and signature riffs don't, so these
 * contain neither, and don't name any song.
 */
internal object GrooveTabs {

    /** Every groove, in the app's own tab format. Type: List<String> */
    val all: List<String> = listOf(
        """
        title: Four-chord circle
        tempo: 80
        # I, vi, IV and V in A: the chords of countless slow songs. Root, root, fifth, root
        A0 A0 D2 A0
        E2 E2 A4 E2
        D0 D0 A0 D0
        E0 E0 A2 E0
        A0
        beats: 1.5 0.5 1 1 1.5 0.5 1 1 1.5 0.5 1 1 1.5 0.5 1 1 4
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        """,
        """
        title: One-string climb
        tempo: 80
        # E minor on the lowest string alone, to get the hand moving along the neck
        E0 E2 E3 E5
        E7 E5 E3 E2
        E0 E3 E5 E7
        E5 E3 E2 E3
        E0
        beats: 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 4
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        """,
        """
        title: Short notes and silence
        tempo: 100
        # i, iv and v in A minor. Stop each note at once: the gaps make the groove
        A0 A0 A3
        A0 A0 A3
        D0 D0 D3
        E0 E0 E3
        A0
        beats: 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 4
        rests: 0 0.5 0.5 1.5 0.5 0.5 1.5 0.5 0.5 1.5 0.5 0.5 1.5 0
        """,
        """
        title: Disco octaves
        tempo: 90
        # i, VII and VI in A minor, each root answered by its octave two strings up. Lift the finger to stop each note
        A0 G2 A0 G2 A0 G2 A0 G2
        E3 D5 E3 D5 E3 D5 E3 D5
        E1 D3 E1 D3 E1 D3 E1 D3
        E3 D5 E3 D5 E3 D5 E3 D5
        A0
        beats: 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 4
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        """,
        """
        title: Long notes
        tempo: 70
        # i, VI, III and VII in A minor. Let each note sing for its whole length, then stop it
        A0 D2
        E1 A3
        A3 E3
        E3 D0
        A0
        beats: 2 2 2 2 2 2 2 2 4
        rests: 0 0 0 0 0 0 0 0 0 0
        """,
        """
        title: Steady eighths
        tempo: 95
        # i, VII and VI in A minor. Only roots: the work is keeping every note even
        A0 A0 A0 A0 A0 A0 A0 A0
        E3 E3 E3 E3 E3 E3 E3 E3
        E1 E1 E1 E1 E1 E1 E1 E1
        E3 E3 E3 E3 E3 E3 E3 E3
        A0
        beats: 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 4
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        """,
        """
        title: Twelve-bar blues
        tempo: 90
        # I, IV and V in A, root, third, fifth and sixth: the form behind most blues and rock and roll
        A0 A4 D2 D4
        A0 A4 D2 D4
        A0 A4 D2 D4
        A0 A4 D2 D4
        D0 D4 G2 G4
        D0 D4 G2 G4
        A0 A4 D2 D4
        A0 A4 D2 D4
        E0 E4 A2 A4
        D0 D4 G2 G4
        A0 A4 D2 D4
        A0
        beats: 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 4
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        """,
        """
        title: Slow minor groove
        tempo: 75
        # i, v and iv in D minor, with the last beat left empty
        D0 D0 D3
        D0 D0 D3
        A0 A0 A3
        E3 E3 A1
        D0
        beats: 1.5 0.5 1 1.5 0.5 1 1.5 0.5 1 1.5 0.5 1 4
        rests: 0 0 0 1 0 0 1 0 0 1 0 0 1 0
        """,
        """
        title: String skipping
        tempo: 85
        # i, iv and III in E minor: root, octave, fifth, octave
        E0 D2 A2 D2
        A0 G2 D2 G2
        E3 D5 A5 D5
        E0 D2 A2 D2
        E0
        beats: 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 4
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        """,
        """
        title: Short fast notes
        tempo: 120
        # i, VII, VI and V in D minor. Every note is half a beat of sound and half of silence
        D0 D3 A0 D0
        A3 D2 E3 A3
        A1 D0 E1 A1
        A0 A4 D2 A0
        D0
        beats: 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 4
        rests: 0 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0
        """,
        """
        title: Show-tune two-beat
        tempo: 110
        # I, VI, II and V in C. Two notes a bar, root and fifth, like a small theatre band
        A3 E3
        A0 D2
        D0 A0
        E3 D0
        A3
        beats: 1 1 1 1 1 1 1 1 4
        rests: 0 1 1 1 1 1 1 1 1 0
        """,
        """
        title: Minor swing walk
        tempo: 90
        # i, iv and V in D minor, four notes a bar
        D0 D3 G2 D3
        E3 A1 A5 A1
        A0 A4 D2 G0
        D0 D3 G2 D3
        E3 A1 A0 A4
        D0
        beats: 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 4
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        """,
        """
        title: Walking through fourths
        tempo: 85
        # Around the circle in A minor. The last note of each bar leads into the next root
        A0 A3 D2 D1
        D0 D3 A0 E2
        E3 A2 D0 A4
        A3 D2 E3 E2
        E1 A0 A3 A1
        A2 D0 D3 E1
        E0 E4 A2 A1
        A0
        beats: 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 4
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        """,
        """
        title: Broken chords in three
        tempo: 80
        # i, VI, III and VII in A minor, one chord note at a time. Let them ring together
        A0 D2 G2
        E1 A3 D3
        A3 E3 D2
        E3 D0 G0
        A0
        beats: 1 1 1 1 1 1 1 1 1 1 1 1 3
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        """,
        """
        title: Fast minor waltz
        tempo: 140
        # i, VI, VII and V in E minor: a strong first beat and two light ones
        E0 A2 A2
        A3 E3 E3
        D0 A0 A0
        A2 E2 E2
        E0
        beats: 1 1 1 1 1 1 1 1 1 1 1 1 3
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        """,
        """
        title: Roots with fills
        tempo: 75
        # I, V, vi and IV in D. Hold the root, then two notes that lead to the next one
        D0 D4 D2
        A0 A4 A0
        A2 D0 A4
        E3 A0 A4
        D0
        beats: 2 1 1 2 1 1 2 1 1 2 1 1 4
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        """,
        """
        title: Loud rock roots
        tempo: 100
        # I, IV, bIII and bVI in E, all eighths: dig in, and mute the strings you don't play
        E0 E0 E0 E0 E0 E0 E0 E0
        A0 A0 A0 A0 A0 A0 A0 A0
        E3 E3 E3 E3 E3 E3 E3 E3
        A3 A3 A3 A3 A3 A3 A3 A3
        E0
        beats: 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 4
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        """,
        """
        title: Tight and muted
        tempo: 110
        # i, VII and VI in E minor. The rests fall on and off the beat: stop the string for each
        E0 E0 E0 E0 E0
        D0 D0 D0 D0 D0
        A3 A3 A3 A3 A3
        D0 D0 D0 D0 D0
        E0
        beats: 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 4
        rests: 0 0 0.5 0.5 0 0.5 0 0.5 0.5 0 0.5 0 0.5 0.5 0 0.5 0 0.5 0.5 0 0.5 0
        """,
        """
        title: Latin one-four-five
        tempo: 95
        # I, IV and V in C. The middle note comes between the beats
        A3 E3 A3
        E1 A3 E1
        E3 D0 E3
        E1 A3 E1
        A3
        beats: 1.5 1.5 1 1.5 1.5 1 1.5 1.5 1 1.5 1.5 1 4
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        """,
        """
        title: Celebration waltz
        tempo: 90
        # i, iv and V in A minor, then the same in A major, in the rhythm of a pasillo
        A0 D2 D2
        D0 A0 A0
        E0 A2 A2
        A0 D2 D2
        A0 A4 D2
        D0 D4 A0
        E0 E4 A2
        A0
        beats: 1 0.5 1 1 0.5 1 1 0.5 1 1 0.5 1 1 0.5 1 1 0.5 1 1 0.5 1 3
        rests: 0 0.5 0 0 0.5 0 0 0.5 0 0 0.5 0 0 0.5 0 0 0.5 0 0 0.5 0 0 0
        """
    )
}
