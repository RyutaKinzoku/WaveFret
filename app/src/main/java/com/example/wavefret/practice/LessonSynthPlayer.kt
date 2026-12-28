package com.example.wavefret.practice

import com.example.wavefret.common.audio.SynthNote
import com.example.wavefret.common.audio.SynthNotePlayer

/**
 * Plays a lesson's notes on a synthesized bass, so the player can hear
 * how the lesson should sound and check that its notes are right; the
 * rests of a written rhythm are played as silence.
 *
 * Android framework glue around the tested [LessonPlaybackSchedule] and
 * [SynthNotePlayer]; verified on-device.
 *
 * @property lessonPlaybackSchedule Decides when each note sounds. Type: LessonPlaybackSchedule
 * @property synthNotePlayer Plays the notes. Type: SynthNotePlayer
 */
class LessonSynthPlayer(
    private val lessonPlaybackSchedule: LessonPlaybackSchedule = LessonPlaybackSchedule(),
    private val synthNotePlayer: SynthNotePlayer = SynthNotePlayer()
) {

    /**
     * Plays until the lesson ends or the calling coroutine is cancelled,
     * which silences it at once.
     *
     * @param lesson Lesson to play. Type: Exercise
     * @param fromNoteIndex First note to play. Type: Int
     * @param onNote Called on the main thread with each note's index as it starts. Type: (Int) -> Unit
     * @return Unit
     */
    suspend fun play(lesson: Exercise, fromNoteIndex: Int, onNote: (Int) -> Unit) {
        val scheduledNotes = lessonPlaybackSchedule.schedule(lesson, fromNoteIndex)
        synthNotePlayer.play(scheduledNotes.map(ScheduledNote::toSynthNote)) { position ->
            onNote(scheduledNotes[position].noteIndex)
        }
    }
}

/** @return What the synthesized bass needs to know to play it. Type: SynthNote */
internal fun ScheduledNote.toSynthNote(): SynthNote = SynthNote(frequencyHz, startMillis, durationMillis, chordHz, glideMillis, touch)
