package com.example.wavefret.practice.jam

import kotlin.math.roundToInt

/**
 * A piece of the jam's sound, to be played right after the previous one.
 *
 * @property samples The band as PCM samples. Type: FloatArray
 * @property turn The turn it belongs to, or null for the closing chord. Type: Turn?
 */
class JamAudio(val samples: FloatArray, val turn: Turn?)

/**
 * What the screen shows at one moment.
 *
 * @property turn The turn being played. Type: Turn
 * @property step Where in its riff the music is, in half beats; negative while the player is counted in. Type: Double
 * @property notes Each note's outcome: true played, false missed, null not decided yet. Type: List<Boolean?>
 * @property run Notes played in a row. Type: Int
 */
data class JamFrame(val turn: Turn, val step: Double, val notes: List<Boolean?>, val run: Int)

/**
 * How a set went.
 *
 * @property hitPercent Share of the notes that were played. Type: Int
 * @property bestRun Most notes in a row. Type: Int
 * @property isRecordRun True if that is the player's best ever. Type: Boolean
 * @property inThePocket Notes played right on the beat. Type: Int
 * @property hits Notes played. Type: Int
 * @property nailed Riffs nailed, in order. Type: List<Turn>
 * @property levelBefore Best level before the set. Type: Double
 * @property levelAfter Best level after it. Type: Double
 * @property isAbandoned True if no right note was heard for a while and the band stopped by itself. Type: Boolean
 * @property levelNow The level the jam goes on at; lower than the best after a hard set. Type: Double
 * @property minerals Everything collected so far. Type: MineralProgress
 * @property newMineral The mineral collected in this set, or null. Type: Mineral?
 * @property foundTheLevel Whether this set found where the player's jam begins. Type: Boolean
 * @property isHeard Whether any string was heard, right or wrong. Type: Boolean
 */
data class JamRecap(
    val hitPercent: Int,
    val bestRun: Int,
    val isRecordRun: Boolean,
    val inThePocket: Int,
    val hits: Int,
    val nailed: List<Turn>,
    val levelBefore: Double,
    val levelAfter: Double,
    val isAbandoned: Boolean,
    val levelNow: Double = levelAfter,
    val minerals: MineralProgress = MineralProgress(levelAfter, levelNow),
    val newMineral: Mineral? = if (levelAfter.toInt() > levelBefore.toInt()) minerals.collected.lastOrNull() else null,
    val foundTheLevel: Boolean = false,
    val isHeard: Boolean = true
) {
    /** The skill unlocked in this set, or null. Type: JamSkill? */
    val newSkill: JamSkill? get() = if (levelAfter.toInt() > levelBefore.toInt()) JamSkill.entries.getOrNull(levelAfter.toInt() - 1) else null

    /** Share of the played notes that were right on the beat, in percent. Type: Int */
    val pocketPercent: Int get() = if (hits == 0) 0 else (inThePocket * PERCENT / hits).roundToInt()

    /** How to greet the player. Type: SetMood */
    val mood: SetMood get() = when {
        isAbandoned -> SetMood.LOST_YOU
        hitPercent >= TIGHT_PERCENT -> SetMood.TIGHT
        hitPercent >= GROOVING_PERCENT -> SetMood.GROOVING
        else -> SetMood.WARMING_UP
    }

    private companion object {
        const val TIGHT_PERCENT = 88
        const val GROOVING_PERCENT = 60
        const val PERCENT = 100.0
    }
}
