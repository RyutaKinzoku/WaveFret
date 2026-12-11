package com.example.wavefret.eartraining

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.wavefret.R
import com.example.wavefret.common.audio.SynthNote
import com.example.wavefret.common.audio.SynthNotePlayer
import com.example.wavefret.common.music.NoteMapper
import com.example.wavefret.common.ui.WaveFretActivity
import com.example.wavefret.common.ui.applySystemBarPadding
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Ear training: plays the open E string, then a mystery note, and the
 * player picks the mystery note's name; the answer shows where it is on
 * the E string and plays it again.
 *
 * Android framework glue around the tested [EarTrainingQuiz]; the notes
 * are played by [SynthNotePlayer]. Verified on-device.
 */
class EarTrainingActivity : WaveFretActivity() {

    private val earTrainingQuiz = EarTrainingQuiz()
    private val synthNotePlayer = SynthNotePlayer()
    private var playbackJob: Job? = null
    private lateinit var question: EarTrainingQuestion
    private var isAnswered = false

    private lateinit var levelTextView: TextView
    private lateinit var scoreTextView: TextView
    private lateinit var choiceGroup: ChipGroup
    private lateinit var feedbackTextView: TextView
    private lateinit var nextButton: MaterialButton

    /**
     * @param savedInstanceState Previously saved state, or null on first creation. Type: Bundle?
     * @return Unit
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_ear_training)
        findViewById<View>(R.id.earTrainingRoot).applySystemBarPadding(applyTop = true, applyBottom = true)
        val topAppBar = findViewById<MaterialToolbar>(R.id.topAppBar)
        topAppBar.setTitle(R.string.home_ear_training_title)
        topAppBar.setNavigationOnClickListener { finish() }

        levelTextView = findViewById(R.id.earTrainingLevelTextView)
        scoreTextView = findViewById(R.id.earTrainingScoreTextView)
        choiceGroup = findViewById(R.id.earTrainingChoiceGroup)
        feedbackTextView = findViewById(R.id.earTrainingFeedbackTextView)
        nextButton = findViewById(R.id.earTrainingNextButton)
        findViewById<MaterialButton>(R.id.earTrainingPlayButton).setOnClickListener { playQuestion() }
        nextButton.setOnClickListener {
            askNextQuestion()
            playQuestion()
        }
        askNextQuestion()
    }

    /**
     * @return Unit
     */
    override fun onPause() {
        super.onPause()
        stopPlaying()
    }

    /**
     * Shows a new question's choices; the notes play when asked to.
     *
     * @return Unit
     */
    private fun askNextQuestion() {
        question = earTrainingQuiz.nextQuestion()
        isAnswered = false
        feedbackTextView.isVisible = false
        nextButton.isVisible = false
        choiceGroup.removeAllViews()
        question.choiceMidis.forEach { choiceMidi ->
            val choiceChip = layoutInflater.inflate(R.layout.item_string_chip, choiceGroup, false) as Chip
            choiceChip.id = View.generateViewId()
            choiceChip.text = NoteMapper.nameOf(choiceMidi)
            choiceChip.isCheckable = false
            choiceChip.setOnClickListener { onChoice(choiceMidi) }
            choiceGroup.addView(choiceChip)
        }
        renderProgress()
    }

    /**
     * @param chosenMidi Note the player picked. Type: Int
     * @return Unit
     */
    private fun onChoice(chosenMidi: Int) {
        if (isAnswered) return
        isAnswered = true
        val answer = earTrainingQuiz.answer(chosenMidi)
        val fret = answer.targetMidi - question.referenceMidi
        val noteName = NoteMapper.nameOf(answer.targetMidi)
        val feedback = if (answer.isCorrect) getString(R.string.ear_training_right, noteName, fret)
        else getString(R.string.ear_training_wrong, noteName, fret)
        feedbackTextView.text = if (answer.leveledUp) "$feedback ${getString(R.string.ear_training_level_up)}" else feedback
        feedbackTextView.isVisible = true
        nextButton.isVisible = true
        for (index in 0 until choiceGroup.childCount) choiceGroup.getChildAt(index).isEnabled = false
        renderProgress()
        play(listOf(SynthNote(NoteMapper.frequencyOf(answer.targetMidi), 0, NOTE_MILLIS)))
    }

    /**
     * @return Unit
     */
    private fun renderProgress() {
        levelTextView.setText(levelName(earTrainingQuiz.level))
        scoreTextView.text = getString(
            R.string.ear_training_score, earTrainingQuiz.correctCount, earTrainingQuiz.answeredCount, earTrainingQuiz.streak
        )
    }

    /**
     * Plays the open E, a short pause, then the mystery note.
     *
     * @return Unit
     */
    private fun playQuestion() {
        play(
            listOf(
                SynthNote(NoteMapper.frequencyOf(question.referenceMidi), 0, NOTE_MILLIS),
                SynthNote(NoteMapper.frequencyOf(question.targetMidi), NOTE_MILLIS + PAUSE_MILLIS, NOTE_MILLIS)
            )
        )
    }

    /**
     * @param notes Notes to play, replacing whatever is playing. Type: List<SynthNote>
     * @return Unit
     */
    private fun play(notes: List<SynthNote>) {
        stopPlaying()
        playbackJob = lifecycleScope.launch { synthNotePlayer.play(notes) }
    }

    /**
     * @return Unit
     */
    private fun stopPlaying() {
        playbackJob?.cancel()
        playbackJob = null
    }

    /**
     * @param level Current level. Type: EarTrainingLevel
     * @return Its name. Type: Int
     */
    @StringRes
    private fun levelName(level: EarTrainingLevel): Int = when (level) {
        EarTrainingLevel.NEAR_OPEN_E -> R.string.ear_training_level_near_open_e
        EarTrainingLevel.WIDER_RANGE -> R.string.ear_training_level_wider_range
        EarTrainingLevel.ALL_TWELVE_NOTES -> R.string.ear_training_level_all_twelve_notes
    }

    private companion object {
        const val NOTE_MILLIS = 1_200L
        const val PAUSE_MILLIS = 300L
    }
}
