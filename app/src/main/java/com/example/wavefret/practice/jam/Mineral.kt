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

    companion object {
        /**
         * @param level A level reached by playing every one before it. Type: Double
         * @return The minerals of those before it. Type: Set<Mineral>
         */
        fun finishedAt(level: Double): Set<Mineral> = entries.take(level.toInt() - 1).toSet()
    }
}

/**
 * How far the player has got, told in minerals. The jam may ease off for a
 * while, but nothing collected is taken away.
 *
 * @property bestLevel The highest level reached from where they started; its fraction is how much of that level is done. Type: Double
 * @property level The level the jam plays at now. Type: Double
 * @property earned Minerals whose level was played to the end. Type: Set<Mineral>
 * @property leftAt Share done of minerals left for another. Type: Map<Mineral, Double>
 */
data class MineralProgress(
    private val bestLevel: Double,
    private val level: Double,
    private val earned: Set<Mineral> = Mineral.finishedAt(bestLevel),
    private val leftAt: Map<Mineral, Double> = emptyMap()
) {

    /** Minerals of the finished levels, in order. Type: List<Mineral> */
    val collected: List<Mineral> get() = earned.sorted()

    /** The mineral being worked on, or null past the last level. Type: Mineral? */
    val current: Mineral? get() = Mineral.entries.getOrNull(bestLevel.toInt() - 1)

    /** How much of the current one is done, 0..99. Type: Int */
    val percent: Int get() = percentOf(bestLevel - bestLevel.toInt())

    /**
     * @param mineral A mineral. Type: Mineral
     * @return How much of its level was played, 0..100. Type: Int
     */
    fun percentOf(mineral: Mineral): Int = when (mineral) {
        in earned -> PERCENT
        current -> percent
        else -> percentOf(leftAt[mineral] ?: 0.0)
    }

    /**
     * @param mineral A mineral. Type: Mineral
     * @return Whether the player started past it without playing it. Type: Boolean
     */
    fun isSkipped(mineral: Mineral): Boolean = mineral.level < bestLevel.toInt() && percentOf(mineral) == 0

    /**
     * @param share Share of an unfinished level, 0..1. Type: Double
     * @return It in percent, never quite done. Type: Int
     */
    private fun percentOf(share: Double): Int = (share * PERCENT).roundToInt().coerceAtMost(ALMOST_DONE)

    /** True if the jam is playing something easier than the player's best for now. Type: Boolean */
    val isEasedOff: Boolean get() = bestLevel - level > NOTICEABLE

    /** True once every level is finished. Type: Boolean */
    val isMastered: Boolean get() = earned.size == Mineral.entries.size

    private companion object {
        const val PERCENT = 100
        const val ALMOST_DONE = 99
        const val NOTICEABLE = 0.1
    }
}
