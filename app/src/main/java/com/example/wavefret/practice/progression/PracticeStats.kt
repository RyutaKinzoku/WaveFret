package com.example.wavefret.practice.progression

/**
 * Headline numbers for the home screen's progress card.
 *
 * @property totalRuns Completed practice runs ever. Type: Int
 * @property runsInLastSevenDays Completed runs in the last seven local days, today included. Type: Int
 * @property currentStreakDays Days played in a row; one missed day a week is forgiven without counting. Type: Int
 * @property daysPlayed Different days with practice, ever. Type: Int
 * @property wasRestDayCovered True if yesterday was missed and the streak goes on anyway. Type: Boolean
 * @property isTodayCounted True once enough was played today to keep the streak. Type: Boolean
 * @property isDayOffLeft True if the next day not played would be forgiven. Type: Boolean
 * @property isLastChance True if the streak ends tonight unless today is played. Type: Boolean
 */
data class PracticeStats(
    val totalRuns: Int,
    val runsInLastSevenDays: Int,
    val currentStreakDays: Int,
    val daysPlayed: Int = 0,
    val wasRestDayCovered: Boolean = false,
    val isTodayCounted: Boolean = false,
    val isDayOffLeft: Boolean = false,
    val isLastChance: Boolean = false
) {
    /** True before the first day played, so the home screen can onboard. Type: Boolean */
    val isNewPlayer: Boolean get() = totalRuns == 0 && daysPlayed == 0
}
