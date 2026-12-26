package com.example.wavefret.practice.showpiece

import android.app.Activity
import android.view.LayoutInflater
import android.widget.FrameLayout
import android.widget.TextView
import com.example.wavefret.R
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.LessonSynthPlayer
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.RangeSlider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Lets the player pick the riff out of a long song, hearing it first.
 *
 * Android framework glue; verified with rendered screens.
 *
 * @property activity Screen that shows it. Type: Activity
 * @property scope Where the part is played; cancelled with the screen. Type: CoroutineScope
 */
class RiffPartDialog(private val activity: Activity, private val scope: CoroutineScope) {

    private var hearing: Job? = null

    /**
     * @param lesson The long lesson. Type: Exercise
     * @param currentPart Part chosen before, or null. Type: IntRange?
     * @param onChosen Called with the first and last note chosen. Type: (IntRange) -> Unit
     * @return Unit
     */
    fun show(lesson: Exercise, currentPart: IntRange?, onChosen: (IntRange) -> Unit) {
        val view = LayoutInflater.from(activity).inflate(R.layout.dialog_riff_part, FrameLayout(activity), false)
        val slider = view.findViewById<RangeSlider>(R.id.riffPartSlider)
        val label = view.findViewById<TextView>(R.id.riffPartLabel)
        val suggested = currentPart?.takeIf { it.last < lesson.noteCount } ?: (0 until minOf(SUGGESTED_NOTES, lesson.noteCount))
        slider.valueFrom = 1f
        slider.valueTo = lesson.noteCount.toFloat()
        slider.stepSize = 1f
        slider.setValues(suggested.first + 1f, suggested.last + 1f)

        /** The notes chosen now, counted from zero. */
        fun chosen(): IntRange = slider.values.let { (first, last) -> first.toInt() - 1..last.toInt() - 1 }

        /** Shows the chosen notes in words. */
        fun render() {
            label.text = activity.getString(R.string.riff_part_label, chosen().first + 1, chosen().last + 1, lesson.noteCount)
        }
        slider.addOnChangeListener { _, _, _ -> render() }
        render()
        view.findViewById<MaterialButton>(R.id.riffPartHearButton).setOnClickListener {
            hearing?.cancel()
            hearing = scope.launch { LessonSynthPlayer().play(lesson.excerpt(chosen()), fromNoteIndex = 0) { } }
        }
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.riff_part_title)
            .setMessage(R.string.riff_part_body)
            .setView(view)
            .setPositiveButton(R.string.riff_part_use) { _, _ -> onChosen(chosen()) }
            .setNeutralButton(R.string.riff_part_all) { _, _ -> onChosen(0 until lesson.noteCount) }
            .setNegativeButton(R.string.cancel, null)
            .setOnDismissListener { hearing?.cancel() }
            .show()
    }

    private companion object {
        /** About the length of a riff people recognise. Type: Int */
        const val SUGGESTED_NOTES = 16
    }
}
