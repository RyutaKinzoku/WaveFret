package com.example.wavefret.practice.showpiece

import android.app.Activity
import android.content.Intent
import com.example.wavefret.AppContainer
import com.example.wavefret.practice.PracticeActivity
import kotlinx.coroutines.CoroutineScope

/**
 * Opens a riff's next step from any screen, so its progress is always kept
 * and a long song always asks for the part people know.
 *
 * Android framework glue; verified with rendered screens.
 *
 * @property activity Screen it is opened from. Type: Activity
 * @property scope Where a part is heard; cancelled with the screen. Type: CoroutineScope
 * @property startPlaying Opens a screen where the player plays. Type: (Intent) -> Unit
 */
class RiffOpener(private val activity: Activity, private val scope: CoroutineScope, private val startPlaying: (Intent) -> Unit) {

    private val appContainer = AppContainer(activity)

    /**
     * @param title The riff; it joins the player's list if it isn't there. Type: String
     * @return Unit
     */
    fun open(title: String) {
        val setlist = appContainer.setlistRepository.load().add(appContainer.newShowpiece(title))
        appContainer.setlistRepository.save(setlist)
        val piece = setlist.pieceNamed(title) ?: return
        val lesson = appContainer.allExercises().lastOrNull { it.title == title } ?: return
        if (piece.needsPart(lesson)) choosePart(piece) { openPractice(title) } else openPractice(title)
    }

    /**
     * @param piece The riff. Type: Showpiece
     * @param onChosen Called once the part is saved. Type: () -> Unit
     * @return Unit
     */
    fun choosePart(piece: Showpiece, onChosen: () -> Unit) {
        val lesson = appContainer.allExercises().lastOrNull { it.title == piece.title } ?: return
        RiffPartDialog(activity, scope).show(lesson, piece.part) { part ->
            // All of it is what was being learned already; any other part is new to the player
            val isSameMusic = piece.part == null && part == 0 until lesson.noteCount
            val chosen = (if (isSameMusic) piece else appContainer.newShowpiece(piece.title)).copy(part = part)
            appContainer.setlistRepository.save(appContainer.setlistRepository.load().update(chosen))
            onChosen()
        }
    }

    /**
     * @param title The riff. Type: String
     * @return Unit
     */
    private fun openPractice(title: String) = startPlaying(PracticeActivity.intentToShow(activity, title))
}
