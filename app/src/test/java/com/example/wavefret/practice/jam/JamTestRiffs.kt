package com.example.wavefret.practice.jam

/**
 * @param notes The riff's notes. Type: RiffNote
 * @return A riff in E minor for tests. Type: Riff
 */
fun riffOf(vararg notes: RiffNote) = Riff(
    name = "Velvet Elevator",
    skill = JamSkill.OPEN_STRINGS,
    chords = listOf(Chord(rootMidi = 40, quality = ChordQuality.MINOR_SEVENTH), Chord(rootMidi = 40, quality = ChordQuality.MINOR_SEVENTH)),
    notes = notes.toList()
)
