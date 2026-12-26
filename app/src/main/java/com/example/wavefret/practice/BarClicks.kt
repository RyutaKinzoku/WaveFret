package com.example.wavefret.practice

/**
 * Where a metronome clicks so that a lesson's bars can be heard.
 *
 * @property everyBeats Beats from one click to the next; a quarter note is 1. Type: Double
 * @property barBeats Beats from one loud click to the next. Type: Double
 * @property firstBarBeat When the first full bar starts, after any pickup. Type: Double
 */
data class BarClicks(val everyBeats: Double, val barBeats: Double, val firstBarBeat: Double) {

    companion object {
        private const val USUAL_BAR_BEATS = 4.0
        private const val EIGHTH_UNIT = 8

        /**
         * @param lesson Lesson to click along with. Type: Exercise
         * @return Its clicks: one per beat, or per eighth where bars count those. Type: BarClicks
         */
        fun of(lesson: Exercise): BarClicks {
            val rhythm = lesson.rhythm
            return BarClicks(
                everyBeats = if (rhythm != null && rhythm.beatUnit >= EIGHTH_UNIT) NoteValue.EIGHTH.beats else 1.0,
                barBeats = rhythm?.barBeats ?: USUAL_BAR_BEATS,
                firstBarBeat = rhythm?.pickupBeats ?: 0.0
            )
        }
    }
}
