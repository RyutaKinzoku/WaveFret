package com.example.wavefret.practice.progression

/**
 * The outcome of one completed run through an exercise; together these
 * form the player's personal hit/miss history.
 *
 * @property exerciseTitle Title of the exercise played. Type: String
 * @property practiceMode Whether it was played in wait or tempo mode. Type: PracticeMode
 * @property scorePercent Notes hit as a percentage of all notes. Type: Int
 * @property hitCount Notes played correctly. Type: Int
 * @property missCount Notes missed. Type: Int
 * @property completedAtMillis Wall-clock time the run finished. Type: Long
 * @property isSteady False if the notes came too unevenly for a good run. Type: Boolean
 * @property passesAlone True if the player was experienced when they played it: clean at full speed, it passes the lesson by itself. Type: Boolean
 */
data class PracticeResult(
    val exerciseTitle: String,
    val practiceMode: PracticeMode,
    val scorePercent: Int,
    val hitCount: Int,
    val missCount: Int,
    val completedAtMillis: Long,
    val isSteady: Boolean = true,
    val passesAlone: Boolean = false
) {
    companion object {

        /** Ends the title of a run at a riff's part or reduced speed, which doesn't count towards the lesson. Type: String */
        const val PART_SUFFIX = " (part)"

        /** Added to the title of a song gone through from memory, which is not a run in time either. Type: String */
        const val MEMORIZED_SUFFIX = " (memorized)"
    }
}
