package com.example.wavefret.practice

import android.content.Context
import android.text.SpannableStringBuilder
import android.text.style.RelativeSizeSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import androidx.core.text.inSpans
import androidx.core.view.children
import androidx.core.view.isVisible
import com.example.wavefret.R
import com.example.wavefret.practice.chords.ChordNames
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.textfield.TextInputLayout
import java.util.Locale

/**
 * Bottom sheet with everything that can be written on a note besides where
 * it is played: how to play it, its bar's repeat signs, tempo and key, and its
 * chord name and words.
 *
 * Android framework glue around the tested [Notation].
 *
 * @property context Screen that shows it. Type: Context
 */
class MarksSheet(private val context: Context) {

    /**
     * @param editor The song. Type: LessonEditor
     * @param noteIndex Note to write on. Type: Int
     * @param onDone Called with what to write when the player is done. Type: (Notation) -> Unit
     * @return Unit
     */
    fun show(editor: LessonEditor, noteIndex: Int, onDone: (Notation) -> Unit) {
        val sheet = BottomSheetDialog(context)
        val view = LayoutInflater.from(context).inflate(R.layout.bottom_sheet_marks, FrameLayout(context), false)
        val note = editor.lesson.notes[noteIndex]
        val written = editor.notationAt(noteIndex)
        var marks = written.copy(marks = note.marks)
        val list = view.findViewById<ViewGroup>(R.id.marksList)
        for (mark in NoteMark.entries) {
            val row = LayoutInflater.from(context).inflate(R.layout.item_mark, list, false) as CheckBox
            row.tag = mark
            row.text = SpannableStringBuilder(MarkTexts.nameOf(context.resources, mark)).append('\n')
                .inSpans(RelativeSizeSpan(MEANING_SIZE)) { append(MarkTexts.meaningOf(context.resources, mark)) }
            row.isEnabled = mark.canBeOn(note)
            row.isChecked = mark in marks.marks
            row.setOnClickListener {
                marks = marks.toggle(mark)
                list.children.forEach { (it as CheckBox).isChecked = it.tag in marks.marks }
            }
            list.addView(row)
        }

        val bar = BarLines(editor.lesson).barOf(noteIndex)
        view.findViewById<View>(R.id.marksBarPanel).isVisible = bar != null
        val repeatStart = view.findViewById<CheckBox>(R.id.marksRepeatStart).apply { isChecked = written.startsRepeat }
        val repeatEnd = view.findViewById<CheckBox>(R.id.marksRepeatEnd).apply { isChecked = written.repeatTimes != null }
        val times = view.findViewById<ChipGroup>(R.id.marksRepeatTimes)
        for (count in Notation.REPEAT_TIMES) {
            val chip = LayoutInflater.from(context).inflate(R.layout.item_string_chip, times, false) as Chip
            chip.id = View.generateViewId()
            chip.text = String.format(Locale.getDefault(), "×%d", count)
            chip.tag = count
            times.addView(chip)
            chip.isChecked = count == (written.repeatTimes ?: Notation.REPEAT_TIMES.first)
        }
        times.isVisible = repeatEnd.isChecked
        repeatEnd.setOnCheckedChangeListener { _, isChecked -> times.isVisible = isChecked }

        val tempoLayout = view.findViewById<TextInputLayout>(R.id.marksTempoLayout)
        val tempo = view.findViewById<EditText>(R.id.marksTempoEditText)
        // The first bar has the tempo of the song, which is set with its title
        tempoLayout.isVisible = bar != null && bar > 0 || written.tempoBpm != null
        written.tempoBpm?.let { tempo.setText(String.format(Locale.ROOT, "%d", it)) }
        val keyBefore = editor.keyBefore(noteIndex).fifths
        val keyChange = view.findViewById<CheckBox>(R.id.marksKeyChange).apply {
            isVisible = tempoLayout.isVisible || written.keyFifths != null
            isChecked = written.keyFifths != null
        }
        val keys = view.findViewById<ChipGroup>(R.id.marksKeys)
        for (fifths in KeyTexts.IN_ORDER) {
            val chip = LayoutInflater.from(context).inflate(R.layout.item_string_chip, keys, false) as Chip
            chip.id = View.generateViewId()
            chip.text = KeyTexts.nameOf(context.resources, fifths)
            chip.tag = fifths
            keys.addView(chip)
            chip.isChecked = fifths == (written.keyFifths ?: keyBefore)
        }
        keys.isVisible = keyChange.isVisible && keyChange.isChecked
        keyChange.setOnCheckedChangeListener { _, isChecked -> keys.isVisible = isChecked }
        val chordName = view.findViewById<EditText>(R.id.marksChordEditText).apply { setText(written.chordName) }
        val nameFromNotes = ChordNames(editor.lesson).fromNotes(noteIndex)?.takeIf { it.length <= Notation.LONGEST_CHORD_NAME }
        view.findViewById<Chip>(R.id.marksUseChordChip).apply {
            isVisible = nameFromNotes != null
            text = context.getString(R.string.marks_use_chord, nameFromNotes)
            setOnClickListener { chordName.setText(nameFromNotes) }
        }
        val lyric = view.findViewById<EditText>(R.id.marksLyricEditText).apply { setText(written.lyric) }

        view.findViewById<View>(R.id.marksDoneButton).setOnClickListener {
            val tempoText = tempo.text.toString()
            val newTempo = tempoText.toIntOrNull()?.takeIf { it in Notation.TEMPO_RANGE_BPM }
            if (tempoText.isNotBlank() && newTempo == null) {
                tempoLayout.error = context.getString(R.string.marks_tempo_error, Notation.TEMPO_RANGE_BPM.first, Notation.TEMPO_RANGE_BPM.last)
                tempo.requestFocus()
                return@setOnClickListener
            }
            sheet.dismiss()
            onDone(
                marks.copy(
                    chordName = chordName.text.toString().trim().ifEmpty { null },
                    lyric = lyric.text.toString().trim().ifEmpty { null },
                    tempoBpm = newTempo,
                    keyFifths = if (keyChange.isChecked) (keys.children.first { (it as Chip).isChecked }.tag as Int).takeIf { it != keyBefore } else null,
                    startsRepeat = repeatStart.isChecked,
                    repeatTimes = if (repeatEnd.isChecked) times.children.first { (it as Chip).isChecked }.tag as Int else null
                )
            )
        }
        sheet.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        sheet.behavior.skipCollapsed = true
        sheet.setContentView(view)
        sheet.show()
    }

    private companion object {
        const val MEANING_SIZE = 0.85f
    }
}
