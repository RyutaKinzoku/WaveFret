package com.example.wavefret.practice.progression

/**
 * Headline numbers for the home screen's progress card.
 *
 * @property totalRuns Completed practice runs ever. Type: Int
 * @property runsInLastSevenDays Completed runs in the last seven local days, today included. Type: Int
 * @property currentStreakDays Days played in a row; one missed day a week is forgiven without counting. Type: Int
 * @property daysPlayed Different days with practice, ever. Type: Int
 * @property wasRestDayCovered True if yesterday was missed and the streak goes on anyway. Type: Boolean
 */
data class PracticeStats(
    val totalRuns: Int,
    val runsInLastSevenDays: Int,
    val currentStreakDays: Int,
    val daysPlayed: Int = 0,
    val wasRestDayCovered: Boolean = false
) {
    /** True before the first completed run, so the home screen can onboard. Type: Boolean */
    val isNewPlayer: Boolean get() = totalRuns == 0
}
