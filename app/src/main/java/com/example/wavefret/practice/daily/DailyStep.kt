package com.example.wavefret.practice.daily

/**
 * What one finished run changed about the day, so its end card can lead on.
 *
 * @property before The day before the run. Type: DailySet
 * @property after The day with it. Type: DailySet
 */
data class DailyStep(private val before: DailySet, val after: DailySet) {

    /** Parts the run finished. Type: Set<DailyPart> */
    val finished: Set<DailyPart> get() = after.done - before.done

    /** True only for the run that finished the day. Type: Boolean */
    val isDayDone: Boolean get() = after.isDone && !before.isDone

    /**
     * A lesson the player opened on their own keeps its own advice; only the
     * day's planned warm-up leads on after a single run.
     *
     * @param playedTitle What was just played, or null after a jam. Type: String?
     * @return The part to go on with, or null if there is more to do where the player already is. Type: DailyPart?
     */
    fun partToOffer(playedTitle: String?): DailyPart? {
        val hasNextSong = after.isRehearsal && after.pieceFor(DailyPart.NEW) != before.pieceFor(DailyPart.NEW)
        val isPlannedWarmUp = playedTitle != null && before.pieceFor(DailyPart.WARM_UP)?.title == playedTitle
        val leadsOn = finished.any { it != DailyPart.WARM_UP || isPlannedWarmUp }
        return after.next?.takeIf { (leadsOn || hasNextSong) && (playedTitle == null || after.pieceFor(it)?.title != playedTitle) }
    }
}
