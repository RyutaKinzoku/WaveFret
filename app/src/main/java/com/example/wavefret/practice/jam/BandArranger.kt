package com.example.wavefret.practice.jam

import com.example.wavefret.common.audio.DrumSound
import com.example.wavefret.common.audio.KeysSound

/**
 * Writes the band's parts for one time through a riff. The keyboards stay
 * above the bass's register: it is good arranging, and it is what lets the
 * microphone tell the player apart from the band.
 */
object BandArranger {

    private const val BARS = Pulse.SLOTS / 16
    private const val SLOTS_PER_BAR = 16
    private const val LOWEST_KEYS_MIDI = 60
    private const val SEMITONES_PER_OCTAVE = 12
    private const val STAB_SLOTS = 2
    private const val STAB_LEVEL = 0.24f
    private const val PAD_LEVEL = 0.12f
    private const val BELL_LEVEL = 0.2f
    private const val CRASH_LEVEL = 0.4f
    private const val COUNT = "X...X...X...X..."

    /** The tune on top of the full band: slot in the riff, and which chord note. */
    private val BELL_TUNE = listOf(0 to 2, 3 to 3, 6 to 0, 10 to 2, 16 to 3, 19 to 2, 22 to 1, 26 to 0)

    /** How loud each drum sits in the mix, so the pattern's marks only shape the groove. */
    private val DRUM_MIX = mapOf(
        DrumSound.KICK to 0.8f, DrumSound.SNARE to 0.6f, DrumSound.RIM to 0.5f, DrumSound.CLAP to 0.45f,
        DrumSound.CLOSED_HAT to 0.26f, DrumSound.OPEN_HAT to 0.24f, DrumSound.SHAKER to 0.2f, DrumSound.CRASH to 0.5f
    )
    private val MARK_LEVELS = mapOf('X' to 1f, 'x' to 0.8f, 'o' to 0.45f)

    /**
     * @param riff The riff being played. Type: Riff
     * @param groove Style. Type: Groove
     * @param cue What the band should do this time. Type: BandCue
     * @return Every sound the band makes, in no particular order. Type: List<BandPart>
     */
    fun arrange(riff: Riff, groove: Groove, cue: BandCue): List<BandPart> =
        if (cue.phase == TurnPhase.GET_READY) hits(DrumSound.RIM, COUNT, bar = 0) else playThrough(riff, groove, cue)

    /**
     * @param riff The riff being played. Type: Riff
     * @param groove Style. Type: Groove
     * @param cue What the band should do this time. Type: BandCue
     * @return The band's parts for the whole riff. Type: List<BandPart>
     */
    private fun playThrough(riff: Riff, groove: Groove, cue: BandCue): List<BandPart> = buildList {
        addAll(drumsFrom(groove.drums))
        if (cue.layers >= 1) addAll(chordStabs(riff, groove))
        if (cue.layers >= 2) addAll(drumsFrom(groove.percussion))
        if (cue.layers >= 3) addAll(pads(riff))
        if (cue.layers >= BandCue.FULL_BAND) addAll(tune(riff))
        if (cue.phase == TurnPhase.LISTEN) riff.notes.forEach { add(BandPart.Bass(it)) }
        if (cue.opensWithCrash) add(BandPart.Drum(0, DrumSound.CRASH, CRASH_LEVEL))
    }

    /**
     * @param riff The set's last riff. Type: Riff
     * @return Everybody on one last chord. Type: List<BandPart>
     */
    fun ending(riff: Riff): List<BandPart> = buildList {
        add(BandPart.Drum(0, DrumSound.CRASH, CRASH_LEVEL))
        add(BandPart.Drum(0, DrumSound.KICK, DRUM_MIX.getValue(DrumSound.KICK)))
        voicing(riff.chords.first()).forEach {
            add(BandPart.Keys(0, KeysSound.ELECTRIC_PIANO, it, SLOTS_PER_BAR, STAB_LEVEL))
            add(BandPart.Keys(0, KeysSound.PAD, it, SLOTS_PER_BAR / 2, PAD_LEVEL))
        }
        add(BandPart.Bass(riff.notes.first().copy(lengthSteps = Riff.STEPS_PER_ROW)))
    }

    /**
     * @param patterns One bar for each drum. Type: Map<DrumSound, String>
     * @return Their hits over the whole riff. Type: List<BandPart>
     */
    private fun drumsFrom(patterns: Map<DrumSound, String>): List<BandPart> =
        patterns.flatMap { (sound, pattern) -> (0 until BARS).flatMap { bar -> hits(sound, pattern, bar) } }

    /**
     * @param sound Which drum. Type: DrumSound
     * @param pattern One bar of marks. Type: String
     * @param bar Which bar of the riff. Type: Int
     * @return Its hits in that bar. Type: List<BandPart>
     */
    private fun hits(sound: DrumSound, pattern: String, bar: Int): List<BandPart> = pattern.mapIndexedNotNull { slot, mark ->
        MARK_LEVELS[mark]?.let { level -> BandPart.Drum(bar * SLOTS_PER_BAR + slot, sound, level * DRUM_MIX.getValue(sound)) }
    }

    /**
     * @param riff The riff being played. Type: Riff
     * @param groove Style. Type: Groove
     * @return The electric piano's chords. Type: List<BandPart>
     */
    private fun chordStabs(riff: Riff, groove: Groove): List<BandPart> = riff.chords.flatMapIndexed { bar, chord ->
        groove.chordStabs.indices.filter { groove.chordStabs[it] == 'x' }.flatMap { slot ->
            voicing(chord).map { BandPart.Keys(bar * SLOTS_PER_BAR + slot, KeysSound.ELECTRIC_PIANO, it, STAB_SLOTS, STAB_LEVEL) }
        }
    }

    /**
     * @param riff The riff being played. Type: Riff
     * @return A held chord under each bar. Type: List<BandPart>
     */
    private fun pads(riff: Riff): List<BandPart> = riff.chords.flatMapIndexed { bar, chord ->
        voicing(chord).map { BandPart.Keys(bar * SLOTS_PER_BAR, KeysSound.PAD, it, SLOTS_PER_BAR, PAD_LEVEL) }
    }

    /**
     * @param riff The riff being played. Type: Riff
     * @return A small tune an octave above the chords. Type: List<BandPart>
     */
    private fun tune(riff: Riff): List<BandPart> = BELL_TUNE.map { (slot, chordNote) ->
        val note = voicing(riff.chords[slot / SLOTS_PER_BAR])[chordNote]
        BandPart.Keys(slot, KeysSound.BELL, note + SEMITONES_PER_OCTAVE, STAB_SLOTS, BELL_LEVEL)
    }

    /**
     * @param chord A chord. Type: Chord
     * @return Its notes folded into the octave from middle C, lowest first, so chords move smoothly. Type: List<Int>
     */
    private fun voicing(chord: Chord): List<Int> = chord.quality.semitones
        .map { LOWEST_KEYS_MIDI + Math.floorMod(chord.rootMidi + it - LOWEST_KEYS_MIDI, SEMITONES_PER_OCTAVE) }
        .sorted()
}
