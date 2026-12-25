package com.example.wavefret.practice.jam

import com.example.wavefret.common.audio.DrumSound
import kotlin.math.roundToInt

/**
 * The styles the band plays. Each pattern is one bar of sixteen slots:
 * "X" is an accent, "x" a normal hit, "o" a soft one.
 *
 * @property slowestBpm Tempo for a beginner. Type: Int
 * @property fastestBpm Tempo for the highest level. Type: Int
 * @property swing Where in the beat its second half starts; 0.5 is straight. Type: Double
 * @property drums The rhythm section, always there. Type: Map<DrumSound, String>
 * @property percussion What the second layer adds. Type: Map<DrumSound, String>
 * @property chordStabs When the electric piano plays the chord. Type: String
 */
enum class Groove(
    private val slowestBpm: Int,
    private val fastestBpm: Int,
    val swing: Double,
    val drums: Map<DrumSound, String>,
    val percussion: Map<DrumSound, String>,
    val chordStabs: String
) {
    ROCK(
        60, 116, 0.5,
        mapOf(DrumSound.KICK to "X.......X.x.....", DrumSound.SNARE to "....X.......X...", DrumSound.CLOSED_HAT to "x.o.x.o.x.o.x.o."),
        mapOf(DrumSound.OPEN_HAT to "..............o.", DrumSound.SHAKER to "o.o.o.o.o.o.o.o."),
        "x.....x.....x..."
    ),
    DISCO(
        66, 120, 0.5,
        mapOf(DrumSound.KICK to "X...X...X...X...", DrumSound.CLAP to "....x.......x...", DrumSound.CLOSED_HAT to "o...o...o...o..."),
        mapOf(DrumSound.OPEN_HAT to "..x...x...x...x.", DrumSound.SHAKER to "oooooooooooooooo"),
        "..x...x..x....x."
    ),
    HIP_HOP(
        60, 92, 0.58,
        mapOf(DrumSound.KICK to "X......x..x.....", DrumSound.SNARE to "....X.......X...", DrumSound.CLOSED_HAT to "x.x.x.x.x.x.x.x."),
        mapOf(DrumSound.RIM to ".......o......o.", DrumSound.SHAKER to "..o...o...o...o."),
        "x.........x....."
    ),
    REGGAE(
        58, 84, 0.6,
        mapOf(DrumSound.KICK to "........X.......", DrumSound.RIM to "........x.......", DrumSound.CLOSED_HAT to "x.o.x.o.x.o.x.o."),
        mapOf(DrumSound.SNARE to "...........o..o.", DrumSound.SHAKER to "..o...o...o...o."),
        "....x.......x..."
    ),
    SHUFFLE(
        60, 112, 0.66,
        mapOf(DrumSound.KICK to "X.......X.....x.", DrumSound.SNARE to "....X.......X...", DrumSound.CLOSED_HAT to "x.o.x.o.x.o.x.o."),
        mapOf(DrumSound.CLAP to "....o.......o...", DrumSound.SHAKER to "o.o.o.o.o.o.o.o."),
        "x.....x...x....."
    ),
    SOUL(
        62, 118, 0.5,
        mapOf(DrumSound.KICK to "X..x..x.X..x..x.", DrumSound.SNARE to "x...x...x...x...", DrumSound.CLOSED_HAT to "x.x.x.x.x.x.x.x."),
        mapOf(DrumSound.CLAP to "....o.......o...", DrumSound.SHAKER to "o.o.o.o.o.o.o.o."),
        "x...x...x...x..."
    ),
    FUNK(
        60, 104, 0.52,
        mapOf(DrumSound.KICK to "X..x......X.....", DrumSound.SNARE to "....X..o.o..X...", DrumSound.CLOSED_HAT to "xoxoxoxoxoxoxoxo"),
        mapOf(DrumSound.OPEN_HAT to "..........o.....", DrumSound.RIM to "...o......o...o."),
        "...x..x......x.."
    );

    /**
     * Speeds up slowly at first and faster later, because the early levels
     * already ask for new notes and rhythms.
     *
     * @param level The player's level, from 1. Type: Int
     * @return A tempo that grows with the level, within the style. Type: Int
     */
    fun tempoAt(level: Int): Int {
        val share = (level.coerceIn(1, TOP_LEVEL) - 1.0) / (TOP_LEVEL - 1)
        return (slowestBpm + (fastestBpm - slowestBpm) * share * share).roundToInt()
    }

    private companion object {
        val TOP_LEVEL = JamSkill.entries.size
    }
}
