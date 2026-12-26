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
        bar: 4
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
        bar: 4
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
        bar: 4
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
        bar: 4
        """,
        """
        title: Long notes
        tempo: 77
        # i, VI and iv in D minor. Let each note sing for its whole length, then stop it
        D0 A0
        A1 D3
        E3 D0
        A1 A0
        D0
        beats: 2 2 2 2 2 2 2 2 4
        rests: 0 0 0 0 0 0 0 0 0 0
        bar: 4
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
        bar: 4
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
        bar: 4
        """,
        """
        title: Slow minor groove
        tempo: 75
        # i, VI, iv and V in A minor, with the last beat left empty
        A0 A0 A3
        E1 E1 A0
        D0 D0 D3
        E0 E0 E4
        A0
        beats: 1.5 0.5 1 1.5 0.5 1 1.5 0.5 1 1.5 0.5 1 4
        rests: 0 0 0 1 0 0 1 0 0 1 0 0 1 0
        bar: 4
        """,
        """
        title: String skipping
        tempo: 85
        # i, v, VI and III in E minor: root, octave, fifth, octave
        E0 D2 A2 D2
        A2 G4 D4 G4
        A3 G5 D5 G5
        E3 D5 A5 D5
        E0
        beats: 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 4
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        bar: 4
        """,
        """
        title: Short fast notes
        tempo: 120
        # i, VI, iv and V in C minor. Every note is half a beat of sound and half of silence
        A3 D5 E3 A3
        E4 A3 A6 E4
        E1 A3 D3 E1
        E3 A5 D5 E3
        A3
        beats: 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 4
        rests: 0 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0
        bar: 4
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
        bar: 4
        """,
        """
        title: Minor swing walk
        tempo: 90
        # i, VI and V in D minor, four notes a bar, the last leading on
        D0 D3 A0 A3
        A1 D0 D3 A2
        A0 A4 D2 D1
        D0 D3 A0 A3
        A1 D0 A0 A4
        D0
        beats: 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 4
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        bar: 4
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
        bar: 4
        """,
        """
        title: Broken chords in three
        tempo: 80
        # I, VI, ii and V in C, one chord note at a time. Let them ring together
        A3 D2 G0
        A0 D2 G2
        D0 G2 D3
        E3 D0 G0
        A3
        beats: 1 1 1 1 1 1 1 1 1 1 1 1 3
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        bar: 3
        """,
        """
        title: Fast minor waltz
        tempo: 140
        # i, VI and VII in E minor: a strong first beat and two light ones
        E0 A2 A2
        A3 E3 E3
        D0 A0 A0
        A3 E3 E3
        E0
        beats: 1 1 1 1 1 1 1 1 1 1 1 1 3
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        bar: 3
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
        bar: 4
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
        bar: 4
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
        bar: 4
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
        bar: 4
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
        bar: 3
        """,
        """
        title: Minor show waltz
        tempo: 110
        # VI, iv, V and i in E minor. It starts away from home and lands there
        A3 E3 E3
        A0 D2 D2
        A2 E2 E2
        E0 A2 A2
        A3 E3 E3
        A0 D2 D2
        A2 E2 E2
        E0
        beats: 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 3
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        bar: 3
        """,
        """
        title: Theatre swing
        tempo: 100
        # I, III, vi, v and I in D. The third chord note of III is the surprise
        D0 A0 D4 A0
        E2 A1 A4 E2
        A2 D4 E2 A2
        A0 D2 A3 A0
        D0 A0 D4 A0
        D0
        beats: 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 4
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        bar: 4
        """,
        """
        title: Bright pop roots
        tempo: 95
        # I, IV, iii and ii in C, a new root every bar
        A3 A3 E3 A3
        E1 E1 A3 E1
        A3 A3 E3 A3
        E0 E0 A2 E0
        A3 A3 E3 A3
        D0 D0 A0 D0
        E1 E1 A3 E1
        A3 A3 E3 A3
        A3
        beats: 1.5 0.5 1 1 1.5 0.5 1 1 1.5 0.5 1 1 1.5 0.5 1 1 1.5 0.5 1 1 1.5 0.5 1 1 1.5 0.5 1 1 1.5 0.5 1 1 4
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        bar: 4
        """,
        """
        title: Bouncy major roots
        tempo: 105
        # I, V, IV and vi in F, short notes with air between them
        E1 A3 E1 A3
        A3 E3 A3 E3
        A1 E1 A1 E1
        D0 A0 D0 A0
        E1
        beats: 0.5 1 0.5 1 0.5 1 0.5 1 0.5 1 0.5 1 0.5 1 0.5 1 4
        rests: 0 0.5 0 0.5 0 0.5 0 0.5 0 0.5 0 0.5 0 0.5 0 0.5 0 0
        bar: 4
        """,
        """
        title: Major turns minor
        tempo: 90
        # I, ii, IV and iv in A. The bass stays on D while the chord above turns sad
        A0 E0 A0
        A2 E2 A2
        D0 A0 D0
        D0 A0 D3
        A0
        beats: 2 1 1 2 1 1 2 1 1 2 1 1 4
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        bar: 4
        """,
        """
        title: Spy minor
        tempo: 110
        # i, iv and V in G minor, creeping between the chords
        E3 A1 D0 A1
        E3 A1 D0 A1
        A3 D1 D5 D1
        D0 A0 D4 A0
        E3
        beats: 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 1 4
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        bar: 4
        """,
        """
        title: Punk roots
        tempo: 100
        # I, V, vi and III in E, all eighths. Same force on every note
        E0 E0 E0 E0 E0 E0 E0 E0
        A2 A2 A2 A2 A2 A2 A2 A2
        A4 A4 A4 A4 A4 A4 A4 A4
        E4 E4 E4 E4 E4 E4 E4 E4
        E0
        beats: 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5 4
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        bar: 4
        """,
        """
        title: Fast disco in E minor
        tempo: 120
        # i, VI, V and iv in E minor: root on the beat, fifth between
        E0 A2 E0 E0 A2
        A3 E3 A3 A3 E3
        A2 E2 A2 A2 E2
        A0 D2 A0 A0 D2
        E0
        beats: 1 0.5 0.5 1 1 1 0.5 0.5 1 1 1 0.5 0.5 1 1 1 0.5 0.5 1 1 4
        rests: 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0
        bar: 4
        """
    )
}
