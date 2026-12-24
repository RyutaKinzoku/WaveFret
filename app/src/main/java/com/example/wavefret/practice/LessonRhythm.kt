package com.example.wavefret.practice

/**
 * The written rhythm of a lesson, in beats as in tab with rhythm: how long
 * each note lasts and the silence (rest) before it, plus any rest after the
 * last note. Rests are part of the groove: the bass stops so the beat can
 * breathe.
 *
 * @property noteBeats Length of each note, in beats (a quarter note is 1). Type: List<Double>
 * @property restBeatsBefore Rest just before each note, in beats; 0 for none. Type: List<Double>
 * @property restBeatsAtEnd Rest after the last note, in beats. Type: Double
 * @property isGuess Whether it was worked out from a tab's spacing instead of read or played. Type: Boolean
 */
data class LessonRhythm(
    val noteBeats: List<Double>,
    val restBeatsBefore: List<Double>,
    val restBeatsAtEnd: Double = 0.0,
    val isGuess: Boolean = false
) {
    init {
        require(noteBeats.size == restBeatsBefore.size) { "Every note needs a length and a rest before it" }
        require(noteBeats.all { it > 0.0 }) { "Every note must last some time" }
        require(restBeatsBefore.all { it >= 0.0 } && restBeatsAtEnd >= 0.0) { "Rests cannot be negative" }
    }

    companion object {
        /**
         * @param noteCount Notes in the lesson. Type: Int
         * @return One beat per note and no rests, the rhythm of a lesson without one. Type: LessonRhythm
         */
        fun oneBeatPerNote(noteCount: Int): LessonRhythm =
            LessonRhythm(noteBeats = List(noteCount) { 1.0 }, restBeatsBefore = List(noteCount) { 0.0 })
    }
}
