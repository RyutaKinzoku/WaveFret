package com.example.wavefret.practice.jam

import com.example.wavefret.common.player.PlayerExperience

/**
 * What the jam remembers about the player and their phone. Where they play
 * and what they have earned are kept apart: starting higher earns nothing,
 * and trying another level takes nothing away.
 *
 * @property level Their level now, which sets how hard the jam is; its whole part is the newest skill. Type: Double
 * @property bestLevel The highest level reached since they started from where they are; hard sets don't lower it. Type: Double
 * @property bestRun Most notes in a row, ever. Type: Int
 * @property setsPlayed Sets finished. Type: Int
 * @property delaySeconds The delay learned for each way of listening, such as "speaker". Type: Map<String, Double>
 * @property earned Minerals whose level they played to the end. Type: Set<Mineral>
 * @property leftAt Share done, 0..1, of minerals they left for another. Type: Map<Mineral, Double>
 * @property isPlacing Whether the next set still has to find their level. Type: Boolean
 */
data class JamProfile(
    val level: Double = 1.0,
    val bestRun: Int = 0,
    val setsPlayed: Int = 0,
    val delaySeconds: Map<String, Double> = emptyMap(),
    val bestLevel: Double = level,
    val earned: Set<Mineral> = Mineral.finishedAt(bestLevel),
    val leftAt: Map<Mineral, Double> = emptyMap(),
    val isPlacing: Boolean = false
) {
    /** What they have collected so far. Type: MineralProgress */
    val minerals: MineralProgress get() = MineralProgress(bestLevel, level, earned, leftAt)

    /**
     * @param newLevel Their level after a set, or after the part of it that was played. Type: Double
     * @param isFinished Whether the set was played to its end. Type: Boolean
     * @return The profile with it. A set that finds the level earns nothing. Type: JamProfile
     */
    fun after(newLevel: Double, isFinished: Boolean): JamProfile {
        if (isPlacing) return copy(level = newLevel, bestLevel = newLevel, isPlacing = !isFinished)
        // From the best level: coming back after easing off is not playing a level to its end
        val finishedNow = Mineral.entries.filter { it.level >= bestLevel.toInt() && it.level < newLevel.toInt() }
        val left = Mineral.entries.getOrNull(newLevel.toInt() - 1)?.takeIf { finishedNow.isNotEmpty() }?.let { it.level + (leftAt[it] ?: 0.0) }
        val reached = maxOf(newLevel, left ?: newLevel)
        return copy(level = reached, bestLevel = maxOf(bestLevel, reached), earned = earned + finishedNow)
    }

    /**
     * @param mineral Where to play from now on. Type: Mineral
     * @return The profile there, going on where it was left. Type: JamProfile
     */
    fun startingAt(mineral: Mineral): JamProfile {
        val left = minerals.current?.let { leftAt + (it to bestLevel - it.level) } ?: leftAt
        val start = mineral.level + if (mineral in earned) 0.0 else left[mineral] ?: 0.0
        return copy(level = start, bestLevel = start, leftAt = left, isPlacing = false)
    }

    /**
     * Moves a whole level because the player says so; no mineral comes with it.
     *
     * @param isTooEasy True for harder, false for easier. Type: Boolean
     * @return The profile there, or null at the end of the ladder. Type: JamProfile?
     */
    fun adjusted(isTooEasy: Boolean): JamProfile? {
        if (!isTooEasy) {
            val easier = Mineral.entries.getOrNull(level.toInt() - 2) ?: return null
            return if (easier in earned) copy(level = level - 1, isPlacing = false) else startingAt(easier)
        }
        val next = Mineral.entries.getOrNull(level.toInt()) ?: return null
        return if (next.level <= bestLevel) copy(level = next.level.toDouble(), isPlacing = false) else startingAt(next)
    }

    companion object {
        /**
         * @param experience How long the player says they have played. Type: PlayerExperience
         * @return Where the band starts with them; nothing is earned by the answer. Type: JamProfile
         */
        fun startingFor(experience: PlayerExperience): JamProfile = when (experience) {
            PlayerExperience.NEW -> JamProfile()
            PlayerExperience.KNOWS_SONGS -> placedAt(JamSkill.OFF_BEAT)
            PlayerExperience.PLAYED_FOR_YEARS -> placedAt(JamSkill.WALKING)
        }

        /**
         * @param skill Skill to start from. Type: JamSkill
         * @return A profile there, whose first set finds the real level. Type: JamProfile
         */
        private fun placedAt(skill: JamSkill): JamProfile = JamProfile(level = skill.level.toDouble(), earned = emptySet(), isPlacing = true)
    }
}
