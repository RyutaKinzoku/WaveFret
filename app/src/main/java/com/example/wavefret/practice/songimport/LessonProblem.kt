package com.example.wavefret.practice.songimport

import androidx.annotation.StringRes
import com.example.wavefret.R

/**
 * Why a file, text or recording did not become a lesson.
 *
 * @property text What to tell the player, to go after "Couldn't read that:". Type: Int
 */
enum class LessonProblem(@param:StringRes val text: Int) {
    /** The file could not be opened. */
    UNREADABLE_FILE(R.string.import_song_unreadable_file),

    /** Not a kind of file WaveFret reads. */
    UNSUPPORTED_FILE(R.string.problem_unsupported_file),

    /** A Guitar Pro file from before version 7. */
    OLD_GUITAR_PRO(R.string.problem_old_guitar_pro),

    /** A score that is damaged or has nothing for a bass. */
    NO_BASS_NOTES(R.string.problem_no_bass_notes),

    /** Text without a bass tab. */
    NO_TAB_IN_TEXT(R.string.problem_no_tab_in_text),

    /** A recording without bass notes. */
    NO_NOTES_HEARD(R.string.problem_no_notes_heard),

    /** A recording of some other song. */
    DIFFERENT_SONG(R.string.problem_different_song),

    /** Audio this phone can't decode. */
    UNREADABLE_AUDIO(R.string.problem_unreadable_audio);

    companion object {
        /**
         * @param failure What went wrong. Type: IllegalArgumentException
         * @param otherwise The problem when the failure doesn't name one. Type: LessonProblem
         * @return The problem to tell the player. Type: LessonProblem
         */
        fun of(failure: IllegalArgumentException, otherwise: LessonProblem): LessonProblem =
            (failure as? LessonProblemException)?.problem ?: otherwise
    }
}

/**
 * A lesson could not be made, for a reason the player can act on.
 *
 * @property problem The reason. Type: LessonProblem
 */
class LessonProblemException(val problem: LessonProblem) : IllegalArgumentException(problem.name)
