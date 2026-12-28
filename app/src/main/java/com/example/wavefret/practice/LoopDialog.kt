package com.example.wavefret.practice

import android.app.Activity
import android.content.DialogInterface
import android.widget.EditText
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import com.example.wavefret.R
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputLayout
import java.util.Locale

/**
 * Asks which bars go round and at what tempo. It stays open, saying what to
 * write, until there is something to play.
 *
 * Android framework glue; the loop is the tested [BarLoop].
 *
 * @property activity Screen it opens over. Type: Activity
 */
class LoopDialog(private val activity: Activity) {

    /**
     * @param song The whole song. Type: Exercise
     * @param tempoBpm Tempo to begin with. Type: Int
     * @param onChosen Plays the loop. Type: (BarLoop) -> Unit
     * @return Unit
     */
    fun show(song: Exercise, tempoBpm: Int, onChosen: (BarLoop) -> Unit) {
        val units = BarLoop.unitsIn(song)
        val countsBars = BarLines(song).areKnown
        val view = activity.layoutInflater.inflate(R.layout.dialog_loop, activity.findViewById(android.R.id.content), false)

        /** Labels a field and fills it in. */
        fun prepare(layoutId: Int, @StringRes hint: Int, value: Int): EditText {
            val layout = view.findViewById<TextInputLayout>(layoutId).apply { this.hint = activity.getString(hint) }
            return requireNotNull(layout.editText).apply { setText(String.format(Locale.getDefault(), "%d", value)) }
        }
        val firstEditText = prepare(R.id.loopFirstLayout, if (countsBars) R.string.loop_first_bar else R.string.loop_first_note, 1)
        val lastEditText = prepare(R.id.loopLastLayout, if (countsBars) R.string.loop_last_bar else R.string.loop_last_note, minOf(units, if (countsBars) USUAL_BARS else USUAL_NOTES))
        val tempoEditText = prepare(R.id.loopTempoLayout, R.string.loop_tempo, tempoBpm.coerceIn(BarLoop.TEMPOS_BPM))

        val dialog = MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.loop_title)
            .setMessage(R.string.loop_body)
            .setView(view)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.loop_start, null)
            .create()
        dialog.setOnShowListener {
            // Set here, so that a mistake doesn't close the dialog
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val (first, last, tempo) = listOf(firstEditText, lastEditText, tempoEditText).map { it.text.toString().toIntOrNull() ?: 0 }
                val loop = BarLoop.of(song, first, last, tempo)
                if (loop == null) {
                    view.findViewById<TextView>(R.id.loopErrorTextView).apply {
                        isVisible = true
                        text = activity.getString(
                            if (countsBars) R.string.loop_wrong_bars else R.string.loop_wrong_notes, units, BarLoop.TEMPOS_BPM.first, BarLoop.TEMPOS_BPM.last
                        )
                    }
                } else {
                    dialog.dismiss()
                    onChosen(loop)
                }
            }
        }
        dialog.show()
    }

    private companion object {
        const val USUAL_BARS = 2
        const val USUAL_NOTES = 8
    }
}
