package com.example.wavefret.practice

import android.content.Context
import android.view.LayoutInflater
import android.widget.FrameLayout
import android.widget.TextView
import com.example.wavefret.R
import com.example.wavefret.common.audio.SynthNote
import com.example.wavefret.common.audio.SynthNotePlayer
import com.example.wavefret.common.music.LatinNoteNames
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Bottom sheet where the player taps a lesson's rhythm on a pad, hearing
 * each note while they hold it.
 *
 * Android framework glue around the tested [TapRhythm].
 *
 * @property context Screen that shows it. Type: Context
 * @property scope Where notes are played; cancelled with the screen. Type: CoroutineScope
 */
class TapRhythmSheet(private val context: Context, private val scope: CoroutineScope) {

    private val synthNotePlayer = SynthNotePlayer()
    private var soundingNote: Job? = null

    /**
     * @param lesson Lesson to tap. Type: Exercise
     * @param fromNoteIndex First note to tap. Type: Int
     * @param onNote Called with the index of each note as it is tapped. Type: (Int) -> Unit
     * @param onTapped Called with the rhythm when the player accepts it. Type: (TapRhythm.TappedRhythm) -> Unit
     * @return Unit
     */
    fun show(lesson: Exercise, fromNoteIndex: Int, onNote: (Int) -> Unit, onTapped: (TapRhythm.TappedRhythm) -> Unit) {
        val sheet = BottomSheetDialog(context)
        val sheetView = LayoutInflater.from(context).inflate(R.layout.bottom_sheet_tap_rhythm, FrameLayout(context), false)
        val nextNoteText = sheetView.findViewById<TextView>(R.id.tapRhythmNextTextView)
        val useButton = sheetView.findViewById<MaterialButton>(R.id.tapRhythmUseButton)
        val restartButton = sheetView.findViewById<MaterialButton>(R.id.tapRhythmRestartButton)
        val pad = sheetView.findViewById<TapPadView>(R.id.tapRhythmPad)
        var tapRhythm = TapRhythm(lesson.noteCount - fromNoteIndex)

        /** Shows which note comes next and what can be done now. */
        fun render() {
            val nextIndex = fromNoteIndex + tapRhythm.tappedCount
            nextNoteText.text = lesson.notes.getOrNull(nextIndex)?.let { note ->
                context.getString(R.string.tap_rhythm_next, nextIndex + 1, lesson.noteCount, LatinNoteNames.inText(context, note.stringName(lesson.tuning) + note.fret))
            } ?: context.getString(R.string.tap_rhythm_all_done)
            useButton.isEnabled = tapRhythm.tappedCount >= FEWEST_TAPS
            restartButton.isEnabled = tapRhythm.tappedCount > 0
            pad.isEnabled = !tapRhythm.isComplete
        }
        pad.onPress = { atMillis ->
            tapRhythm.press(atMillis)?.let { offset ->
                onNote(fromNoteIndex + offset)
                sound(lesson, fromNoteIndex + offset)
            }
        }
        pad.onLift = { atMillis ->
            tapRhythm.release(atMillis)
            soundingNote?.cancel()
            render()
        }
        restartButton.setOnClickListener {
            tapRhythm = TapRhythm(lesson.noteCount - fromNoteIndex)
            onNote(fromNoteIndex)
            render()
        }
        useButton.setOnClickListener {
            sheet.dismiss()
            onTapped(tapRhythm.result(lessonTempoBpm = lesson.tempoBpm.takeIf { fromNoteIndex > 0 }))
        }
        render()
        sheet.setOnDismissListener { soundingNote?.cancel() }
        sheet.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        sheet.behavior.skipCollapsed = true
        sheet.setContentView(sheetView)
        sheet.show()
    }

    /**
     * @param lesson Lesson being tapped. Type: Exercise
     * @param noteIndex Note to play until it is lifted. Type: Int
     * @return Unit
     */
    private fun sound(lesson: Exercise, noteIndex: Int) {
        soundingNote?.cancel()
        val frequencyHz = lesson.notes[noteIndex].expectedFrequencyHz(lesson.tuning)
        soundingNote = scope.launch { synthNotePlayer.play(listOf(SynthNote(frequencyHz, startMillis = 0L, durationMillis = LONGEST_HOLD_MILLIS))) }
    }

    private companion object {
        const val FEWEST_TAPS = 2
        const val LONGEST_HOLD_MILLIS = 6_000L
    }
}
