package com.example.wavefret.practice

import com.example.wavefret.common.music.BassTuning

/**
 * A practice piece: an ordered sequence of tab notes, the tuning they are
 * played in, and the tempo used when practicing in time.
 *
 * @property title Display name of the exercise. Type: String
 * @property tuning Tuning the notes are written for. Type: BassTuning
 * @property tempoBpm Tempo for tempo mode, one note per beat, in beats per minute. Type: Int
 * @property notes The notes to play, in order. Type: List<TabNote>
 * @property noteOnsetsMillis When each note starts in the original recording, or null
 *   for exercises without timing. Type: List<Long>?
 * @property mediaSource Recording the timings refer to, for play-along, or null. Type: LessonMediaSource?
 * @property rhythm Written rhythm with rests, or null to play one note per beat. Type: LessonRhythm?
 */
data class Exercise(
    val title: String,
    val tuning: BassTuning,
    val tempoBpm: Int,
    val notes: List<TabNote>,
    val noteOnsetsMillis: List<Long>? = null,
    val mediaSource: LessonMediaSource? = null,
    val rhythm: LessonRhythm? = null
) {
    init {
        require(notes.isNotEmpty()) { "Exercise must contain at least one note" }
        require(tempoBpm > 0) { "Tempo must be positive, was $tempoBpm" }
        require(notes.all { note -> note.allTones.all { it.stringIndex < tuning.strings.size } }) {
            "Every note must be on a string of the ${tuning.name} tuning"
        }
        require(rhythm == null || rhythm.noteBeats.size == notes.size) { "The rhythm must give every note a length" }
        if (noteOnsetsMillis != null) {
            require(noteOnsetsMillis.size == notes.size) { "There must be one timing per note" }
            require(noteOnsetsMillis.zipWithNext().all { (earlier, later) -> later >= earlier }) {
                "Note timings must not go backwards"
            }
        }
    }

    /**
     * @param offsetMillis Time to add to every note, e.g. where in a video listening started. Type: Long
     * @return The same lesson with every timing moved by the offset. Type: Exercise
     */
    fun withTimingsShiftedBy(offsetMillis: Long): Exercise =
        copy(noteOnsetsMillis = noteOnsetsMillis?.map { onsetMillis -> onsetMillis + offsetMillis })

    /**
     * Cuts out a part to practise on its own, such as the riff of a song.
     *
     * @param noteRange First and last note of the part. Type: IntRange
     * @return The part, with its rhythm and without the recording. Type: Exercise
     */
    fun excerpt(noteRange: IntRange): Exercise {
        val onsetsMillis = noteOnsetsMillis?.slice(noteRange)
        return copy(
            notes = notes.slice(noteRange),
            noteOnsetsMillis = onsetsMillis?.map { it - onsetsMillis.first() },
            mediaSource = null,
            rhythm = rhythm?.let { whole ->
                whole.copy(
                    noteBeats = whole.noteBeats.slice(noteRange),
                    restBeatsBefore = listOf(0.0) + whole.restBeatsBefore.slice(noteRange).drop(1),
                    restBeatsAtEnd = whole.restBeatsBefore.getOrNull(noteRange.last + 1) ?: whole.restBeatsAtEnd,
                    pickupBeats = whole.pickupFrom(LessonTimeline(this).noteStartBeat(noteRange.first))
                )
            }
        )
    }

    /** How many notes the exercise has. Type: Int */
    val noteCount: Int get() = notes.size
}
