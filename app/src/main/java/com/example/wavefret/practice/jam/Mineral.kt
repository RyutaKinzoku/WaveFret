package com.example.wavefret.practice.jam

import kotlin.math.roundToInt

/**
 * A mineral for every jam level, roughly from the cheapest to the most
 * precious. A level's mineral is collected by finishing the level, so each
 * one stands for something the player can now play.
 */
enum class Mineral {
    SALT, COAL, IRON, COPPER, QUARTZ, SILVER, AMETHYST, GOLD, GARNET, AQUAMARINE, OPAL, SAPPHIRE, EMERALD, RUBY, DIAMOND;

    /** The level that earns it, starting at 1. Type: Int */
    val level: Int get() = ordinal + 1

    /** What it looks like. Type: MineralShape */
    val shape: MineralShape get() = when (this) {
        SALT, COAL -> MineralShape.ROCK
        IRON, COPPER, SILVER, GOLD -> MineralShape.METAL
        QUARTZ, AMETHYST, GARNET, AQUAMARINE, OPAL -> MineralShape.CRYSTAL
        SAPPHIRE, EMERALD, RUBY, DIAMOND -> MineralShape.GEM
    }

    /** What the player can play once they have it. Type: JamSkill */
    val skill: JamSkill get() = JamSkill.forLevel(level)
}

/**
 * How far the player has got, told in minerals. It follows the best level
 * ever reached: the jam may ease off for a while, but nothing collected is
 * taken away.
 *
 * @property bestLevel The highest level reached; its fraction is how much of that level is done. Type: Double
 * @property level The level the jam plays at now. Type: Double
 */
data class MineralProgress(private val bestLevel: Double, private val level: Double) {

    /** Minerals of the finished levels, in order. Type: List<Mineral> */
    val collected: List<Mineral> get() = Mineral.entries.take(bestLevel.toInt() - 1)

    /** The mineral being worked on, or null when all are collected. Type: Mineral? */
    val current: Mineral? get() = Mineral.entries.getOrNull(bestLevel.toInt() - 1)

    /** How much of the current one is done, 0..99. Type: Int */
    val percent: Int get() = ((bestLevel - bestLevel.toInt()) * PERCENT).roundToInt().coerceAtMost(ALMOST_DONE)

    /** True if the jam is playing something easier than the player's best for now. Type: Boolean */
    val isEasedOff: Boolean get() = bestLevel - level > NOTICEABLE

    /** True once every level is finished. Type: Boolean */
    val isMastered: Boolean get() = current == null

    private companion object {
        const val PERCENT = 100
        const val ALMOST_DONE = 99
        const val NOTICEABLE = 0.1
    }
}
