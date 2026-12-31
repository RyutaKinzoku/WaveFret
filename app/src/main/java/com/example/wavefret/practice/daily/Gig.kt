package com.example.wavefret.practice.daily

/**
 * A day the player wants to play for, or with, someone. It decides what
 * the daily set teaches until then: each song in turn, then all of them
 * from start to finish.
 *
 * @property name What the player calls it. Type: String
 * @property day Local day number it is on. Type: Long
 * @property startDay Local day number it was planned on. Type: Long
 * @property titles Titles of the songs, in the order to learn them. Type: List<String>
 */
data class Gig(val name: String, val day: Long, val startDay: Long, val titles: List<String>) {

    /** Days at the end kept for rehearsing. Type: Long */
    private val rehearsalDays: Long
        get() = (day - startDay).let { if (it < SHORTEST_FULL_PLAN_DAYS) it / SHORT_PLAN_REHEARSAL_PART else FULL_REHEARSAL_DAYS }

    /**
     * @param today Local day number of now. Type: Long
     * @return Days until it, 0 on the day itself. Type: Long
     */
    fun daysLeft(today: Long): Long = day - today

    /**
     * @param today Local day number of now. Type: Long
     * @return True once the day has passed. Type: Boolean
     */
    fun isOver(today: Long): Boolean = today > day

    /**
     * @param today Local day number of now. Type: Long
     * @return True when every song is played every day instead of learning one. Type: Boolean
     */
    fun isRehearsal(today: Long): Boolean = daysLeft(today) <= rehearsalDays

    /** Days shared between the songs, before rehearsing. Type: Long */
    private val learningDays: Long get() = (day - startDay - rehearsalDays).coerceAtLeast(1)

    /**
     * @param title One of [titles]. Type: String
     * @return Local day number on which its turn comes, if the songs before it take all their days. Type: Long
     */
    fun firstDayOf(title: String): Long = startDay + (titles.indexOf(title) * learningDays + titles.size - 1) / titles.size

    /**
     * The days before rehearsal are shared evenly between the songs; a song
     * that is ready early leaves its days to the ones still unfinished.
     *
     * @param today Local day number of now. Type: Long
     * @param isReady Tells whether a song can be played from memory. Type: (String) -> Boolean
     * @return The song to work on, or null if all are ready. Type: String?
     */
    fun songToLearn(today: Long, isReady: (String) -> Boolean): String? {
        if (titles.isEmpty()) return null
        val turn = ((today - startDay) * titles.size / learningDays).toInt().coerceIn(titles.indices)
        return (titles.drop(turn) + titles.take(turn)).firstOrNull { !isReady(it) }
    }

    private companion object {
        const val SHORTEST_FULL_PLAN_DAYS = 30L
        const val SHORT_PLAN_REHEARSAL_PART = 3L
        const val FULL_REHEARSAL_DAYS = 10L
    }
}
