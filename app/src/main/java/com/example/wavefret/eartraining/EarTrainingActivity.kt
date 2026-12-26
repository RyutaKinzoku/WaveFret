package com.example.wavefret.eartraining

import android.Manifest
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.core.view.children
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.wavefret.R
import com.example.wavefret.common.audio.AdaptiveSilenceGate
import com.example.wavefret.common.audio.AudioRecordPcmSource
import com.example.wavefret.common.audio.Chime
import com.example.wavefret.common.audio.DecimatingPitchDetector
import com.example.wavefret.common.audio.LowPassFilter
import com.example.wavefret.common.audio.LowPassFilteredPitchDetector
import com.example.wavefret.common.audio.PlayedNoteListener
import com.example.wavefret.common.audio.SlidingWindowAudioSource
import com.example.wavefret.common.audio.SynthNote
import com.example.wavefret.common.audio.SynthNotePlayer
import com.example.wavefret.common.audio.YinPitchDetector
import com.example.wavefret.common.music.NoteMapper
import com.example.wavefret.common.permission.MicrophonePermissionManager
import com.example.wavefret.common.permission.SystemPermissionChecker
import com.example.wavefret.common.ui.WaveFretActivity
import com.example.wavefret.common.ui.applySystemBarPadding
import com.example.wavefret.common.ui.showMicrophonePermissionNeeded
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * Ear training: plays the open E string, then a mystery note. In "Name
 * it" the player picks the note's name; in "Play it back" they play it on
 * the bass and the microphone checks it, in any octave. Each answer shows
 * where the note is on the E string and plays it again.
 *
 * The microphone only listens after the speaker has finished, so the app
 * never hears its own notes. Android framework glue around the tested
 * [EarTrainingQuiz] and [PlayedNoteListener]; verified on-device.
 */
class EarTrainingActivity : WaveFretActivity() {

    /** What the player does with the mystery note. */
    private enum class Mode { NAME_IT, PLAY_IT_BACK }

    private val quizzes = mapOf(Mode.NAME_IT to EarTrainingQuiz(), Mode.PLAY_IT_BACK to EarTrainingQuiz())
    private var mode = Mode.NAME_IT
    private val earTrainingQuiz: EarTrainingQuiz get() = quizzes.getValue(mode)
    private val synthNotePlayer = SynthNotePlayer()
    private val microphonePermissionManager by lazy { MicrophonePermissionManager(SystemPermissionChecker(this)) }
    private val audioSource = SlidingWindowAudioSource(AudioRecordPcmSource(samplesPerBufferCount = CAPTURE_SAMPLES), WINDOW_SAMPLES, HOP_SAMPLES)
    private val signalGate = AdaptiveSilenceGate()
    private val pitchDetector = LowPassFilteredPitchDetector(
        lowPassFilter = LowPassFilter(cutoffHz = PITCH_ANALYSIS_CUTOFF_HZ),
        innerPitchDetector = DecimatingPitchDetector(YinPitchDetector())
    )
    private var playedNoteListener = PlayedNoteListener()
    private var playbackJob: Job? = null
    private var listeningJob: Job? = null
    private lateinit var question: EarTrainingQuestion
    private var isSettled = false

    private lateinit var rootView: View
    private lateinit var levelTextView: TextView
    private lateinit var scoreTextView: TextView
    private lateinit var promptTextView: TextView
    private lateinit var listeningTextView: TextView
    private lateinit var choiceGroup: ChipGroup
    private lateinit var showMeButton: MaterialButton
    private lateinit var feedbackTextView: TextView
    private lateinit var nextButton: MaterialButton

    private val requestMicrophonePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) startListening() else showMicrophonePermissionNeeded(rootView, R.string.ear_training_permission_needed)
    }

    /**
     * @param savedInstanceState Previously saved state, or null on first creation. Type: Bundle?
     * @return Unit
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_ear_training)
        rootView = findViewById(R.id.earTrainingRoot)
        rootView.applySystemBarPadding(applyTop = true, applyBottom = true)
        val topAppBar = findViewById<MaterialToolbar>(R.id.topAppBar)
        topAppBar.setTitle(R.string.home_ear_training_title)
        topAppBar.setNavigationOnClickListener { finish() }

        levelTextView = findViewById(R.id.earTrainingLevelTextView)
        scoreTextView = findViewById(R.id.earTrainingScoreTextView)
        promptTextView = findViewById(R.id.earTrainingPromptTextView)
        listeningTextView = findViewById(R.id.earTrainingListeningTextView)
        choiceGroup = findViewById(R.id.earTrainingChoiceGroup)
        showMeButton = findViewById(R.id.earTrainingShowMeButton)
        feedbackTextView = findViewById(R.id.earTrainingFeedbackTextView)
        nextButton = findViewById(R.id.earTrainingNextButton)
        findViewById<MaterialButton>(R.id.earTrainingPlayButton).setOnClickListener { playQuestion() }
        showMeButton.setOnClickListener { revealAnswer() }
        nextButton.setOnClickListener {
            askNextQuestion()
            playQuestion()
        }
        findViewById<MaterialButtonToggleGroup>(R.id.earTrainingModeToggleGroup).addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            mode = if (checkedId == R.id.earTrainingPlayBackModeButton) Mode.PLAY_IT_BACK else Mode.NAME_IT
            stopPlaying()
            stopListening()
            askNextQuestion()
        }
        askNextQuestion()
    }

    /**
     * Stops the speaker and the microphone as soon as the screen is hidden.
     *
     * @return Unit
     */
    override fun onPause() {
        super.onPause()
        stopPlaying()
        stopListening()
    }

    /**
     * Shows a new question for the current mode; the notes play when asked to.
     *
     * @return Unit
     */
    private fun askNextQuestion() {
        question = earTrainingQuiz.nextQuestion()
        isSettled = false
        playedNoteListener = PlayedNoteListener()
        feedbackTextView.isVisible = false
        nextButton.isVisible = false
        val isPlayingBack = mode == Mode.PLAY_IT_BACK
        promptTextView.setText(if (isPlayingBack) R.string.ear_training_play_on_bass else R.string.ear_training_choose)
        choiceGroup.isVisible = !isPlayingBack
        showMeButton.isVisible = isPlayingBack
        listeningTextView.isVisible = true
        listeningTextView.setText(if (isPlayingBack) R.string.ear_training_tap_play else R.string.ear_training_listen_first)
        choiceGroup.removeAllViews()
        if (!isPlayingBack) question.choiceMidis.forEach(::addChoiceChip)
        renderProgress()
    }

    /**
     * @param choiceMidi Note the chip names. Type: Int
     * @return Unit
     */
    private fun addChoiceChip(choiceMidi: Int) {
        val choiceChip = layoutInflater.inflate(R.layout.item_string_chip, choiceGroup, false) as Chip
        choiceChip.id = View.generateViewId()
        choiceChip.text = NoteMapper.nameOf(choiceMidi)
        choiceChip.isCheckable = false
        choiceChip.isEnabled = false
        choiceChip.setOnClickListener { onChoice(choiceMidi) }
        choiceGroup.addView(choiceChip)
    }

    /**
     * @param chosenMidi Note the player picked. Type: Int
     * @return Unit
     */
    private fun onChoice(chosenMidi: Int) {
        if (isSettled) return
        val answer = earTrainingQuiz.answer(chosenMidi)
        choiceGroup.children.forEach { it.isEnabled = false }
        settle(answer, if (answer.isCorrect) R.string.ear_training_right else R.string.ear_training_wrong)
    }

    /**
     * @param frequencyHz Pitch read from the microphone, or null for silence. Type: Double?
     * @return Unit
     */
    private fun onPitchReading(frequencyHz: Double?) {
        if (isSettled) return
        val playedMidi = playedNoteListener.onPitch(frequencyHz) ?: return
        val answer = earTrainingQuiz.answerPlayed(playedMidi)
        if (answer.isCorrect) {
            stopListening()
            settle(answer, R.string.ear_training_right)
        } else {
            listeningTextView.text = getString(R.string.ear_training_try_again, NoteMapper.nameOf(playedMidi))
            renderProgress()
        }
    }

    /**
     * @return Unit
     */
    private fun revealAnswer() {
        if (isSettled) return
        stopPlaying()
        stopListening()
        settle(earTrainingQuiz.reveal(), R.string.ear_training_revealed)
    }

    /**
     * Ends the question: chimes if it was right, says where the note is, plays it, and offers the next one.
     *
     * @param answer How the question was answered. Type: EarTrainingAnswer
     * @param feedbackResource Message naming the note and its fret. Type: Int
     * @return Unit
     */
    private fun settle(answer: EarTrainingAnswer, @StringRes feedbackResource: Int) {
        isSettled = true
        val feedback = getString(feedbackResource, NoteMapper.nameOf(answer.targetMidi), answer.targetMidi - question.referenceMidi)
        feedbackTextView.text = if (answer.leveledUp) "$feedback ${getString(R.string.ear_training_level_up)}" else feedback
        feedbackTextView.isVisible = true
        nextButton.isVisible = true
        showMeButton.isVisible = false
        if (mode == Mode.PLAY_IT_BACK) listeningTextView.isVisible = false
        renderProgress()
        val isAnswered = answer.isCorrect && feedbackResource == R.string.ear_training_right
        val chime = (if (answer.leveledUp) Chime.ALL_DONE else Chime.RIGHT).takeIf { isAnswered }
        chime?.let(::chime)
        // The note waits for the chime to end
        play(listOf(SynthNote(NoteMapper.frequencyOf(answer.targetMidi), chime?.durationMillis ?: 0, NOTE_MILLIS)), isQuestion = false)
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
     * Plays the open E, a short pause, then the mystery note; in Play it
     * back, listening starts once they have finished.
     *
     * @return Unit
     */
    private fun playQuestion() {
        play(
            listOf(
                SynthNote(NoteMapper.frequencyOf(question.referenceMidi), 0, NOTE_MILLIS),
                SynthNote(NoteMapper.frequencyOf(question.targetMidi), NOTE_MILLIS + PAUSE_MILLIS, NOTE_MILLIS)
            ),
            isQuestion = true
        )
    }

    /**
     * @param notes Notes to play, replacing whatever is playing. Type: List<SynthNote>
     * @param isQuestion True for the open E and the mystery note, which are answered next. Type: Boolean
     * @return Unit
     */
    private fun play(notes: List<SynthNote>, isQuestion: Boolean) {
        stopPlaying()
        stopListening()
        playbackJob = lifecycleScope.launch {
            synthNotePlayer.play(notes)
            if (isQuestion) onQuestionHeard()
        }
    }

    /**
     * Takes answers from now on: nobody can name a note before hearing it.
     *
     * @return Unit
     */
    internal suspend fun onQuestionHeard() {
        if (isSettled) return
        if (mode == Mode.PLAY_IT_BACK) {
            delay(SETTLE_AFTER_PLAYBACK_MILLIS)
            requestListening()
        } else {
            choiceGroup.children.forEach { it.isEnabled = true }
            // Keeps its place, so the answers don't move under a finger.
            listeningTextView.isInvisible = true
        }
    }

    /**
     * @return Unit
     */
    private fun requestListening() {
        if (microphonePermissionManager.needsPermissionRequest()) {
            requestMicrophonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            startListening()
        }
    }

    /**
     * @return Unit
     */
    private fun startListening() {
        if (listeningJob != null || isSettled || mode != Mode.PLAY_IT_BACK) return
        playedNoteListener = PlayedNoteListener()
        listeningTextView.setText(R.string.ear_training_listening)
        listeningJob = audioSource.audioBufferStream()
            .map { audioWindow ->
                if (signalGate.hasSignal(audioWindow)) pitchDetector.detectPitch(audioWindow, audioSource.sampleRateHz) else null
            }
            .onEach(::onPitchReading)
            .launchIn(lifecycleScope)
    }

    /**
     * @return Unit
     */
    private fun stopListening() {
        listeningJob?.cancel()
        listeningJob = null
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
        const val SETTLE_AFTER_PLAYBACK_MILLIS = 300L
        const val CAPTURE_SAMPLES = 1024
        const val WINDOW_SAMPLES = 4096
        const val HOP_SAMPLES = 2048
        const val PITCH_ANALYSIS_CUTOFF_HZ = 1000.0
    }
}
