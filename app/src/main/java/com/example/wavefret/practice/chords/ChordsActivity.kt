package com.example.wavefret.practice.chords

import android.Manifest
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.annotation.VisibleForTesting
import androidx.core.view.children
import androidx.lifecycle.lifecycleScope
import com.example.wavefret.R
import com.example.wavefret.common.audio.BassPitchReadings
import com.example.wavefret.common.audio.ChordDetector
import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.common.permission.MicrophonePermissionManager
import com.example.wavefret.common.permission.SystemPermissionChecker
import com.example.wavefret.common.ui.WaveFretActivity
import com.example.wavefret.common.ui.applySystemBarPadding
import com.example.wavefret.common.ui.showMicrophonePermissionNeeded
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.LessonRhythm
import com.example.wavefret.practice.LessonSynthPlayer
import com.example.wavefret.practice.NotationPreference
import com.example.wavefret.practice.NotePlaceTexts
import com.example.wavefret.practice.NoteValue
import com.example.wavefret.practice.PitchReading
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.PracticeDisplayFormatter
import com.example.wavefret.practice.PracticeProgress
import com.example.wavefret.practice.ShownNames
import com.example.wavefret.practice.StaffScore
import com.example.wavefret.practice.TabNote
import com.example.wavefret.practice.TabStaffView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * Chords for the bass: pick a root and a kind, see where the fingers go,
 * hear it, and let WaveFret say which of its notes it hears. The lessons
 * that use them are below.
 *
 * Android framework glue around the tested [ChordShape] and
 * [ChordDetector]; verified on-device.
 */
class ChordsActivity : WaveFretActivity() {

    private val microphonePermissionManager by lazy { MicrophonePermissionManager(SystemPermissionChecker(this)) }
    private val bassPitchReadings by lazy { BassPitchReadings() }
    private val chordDetector = ChordDetector()
    private val lessonSynthPlayer = LessonSynthPlayer()
    private var root = FIRST_ROOT
    private var shape = ChordShape.FIFTH
    private var hearingJob: Job? = null
    private var listeningJob: Job? = null
    private var lastHeard: List<Boolean?>? = null

    private lateinit var tabStaffView: TabStaffView
    private lateinit var resultTextView: TextView
    private lateinit var checkButton: MaterialButton

    private val requestMicrophonePermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) startListening() else showMicrophonePermissionNeeded(findViewById(R.id.chordsRoot), R.string.ear_training_permission_needed)
    }

    /**
     * @param savedInstanceState Previously saved state, or null on first creation. Type: Bundle?
     * @return Unit
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_chords)
        findViewById<View>(R.id.chordsRoot).applySystemBarPadding(applyTop = true, applyBottom = true)
        findViewById<MaterialToolbar>(R.id.topAppBar).apply {
            setTitle(R.string.skill_chords_title)
            setNavigationOnClickListener { finish() }
        }
        tabStaffView = findViewById<TabStaffView>(R.id.chordsTabStaffView).apply { showsWholeLesson = true }
        NotationPreference.bindSwitch(findViewById(R.id.chordsNotationButton), tabStaffView)
        resultTextView = findViewById(R.id.chordsResultTextView)
        checkButton = findViewById(R.id.chordsCheckButton)
        findViewById<View>(R.id.chordsHearButton).setOnClickListener { hearChord() }
        checkButton.setOnClickListener { if (listeningJob == null) requestListening() else stopListening() }

        addChips(findViewById(R.id.chordsRootChipGroup), ROOT_NAMES) { root = it }
        addChips(findViewById(R.id.chordsShapeChipGroup), ChordShape.entries.map { getString(nameOf(it)) to it }) { shape = it }
        val lessonsGroup = findViewById<ChipGroup>(R.id.chordsLessonsGroup)
        for (title in ChordTabs.titles) {
            val button = layoutInflater.inflate(R.layout.item_lesson_link, lessonsGroup, false) as MaterialButton
            button.text = ShownNames.of(resources, title)
            button.setOnClickListener { startActivity(PracticeActivity.intentFor(this, title)) }
            lessonsGroup.addView(button)
        }
        showChord()
    }

    /** Stops the speaker and the microphone as soon as the screen is hidden. */
    override fun onPause() {
        super.onPause()
        hearingJob?.cancel()
        stopListening()
    }

    /**
     * @param chipGroup Group to fill; its first chip starts chosen. Type: ChipGroup
     * @param choices Label and value of each chip. Type: List<Pair<String, V>>
     * @param onChosen Takes the chosen value. Type: (V) -> Unit
     * @return Unit
     */
    private fun <V> addChips(chipGroup: ChipGroup, choices: List<Pair<String, V>>, onChosen: (V) -> Unit) {
        for ((label, value) in choices) {
            val chip = layoutInflater.inflate(R.layout.item_string_chip, chipGroup, false) as Chip
            chip.id = View.generateViewId()
            chip.text = label
            chip.isCheckedIconVisible = false
            chip.setOnClickListener {
                onChosen(value)
                showChord()
            }
            chipGroup.addView(chip)
        }
        (chipGroup.children.first() as Chip).isChecked = true
    }

    /** @return The chosen chord as a lesson of one long note. Type: Exercise */
    private fun chordLesson(): Exercise = Exercise(
        CHORD_TITLE, BassTunings.STANDARD, CHORD_TEMPO_BPM, listOf(shape.on(root)),
        rhythm = LessonRhythm(listOf(NoteValue.WHOLE.beats), listOf(0.0), 0.0)
    )

    /** Shows where the chosen chord is played, and what it is good for. */
    private fun showChord() {
        lastHeard = null
        val lesson = chordLesson()
        tabStaffView.render(lesson, PracticeDisplayFormatter().format(lesson, PracticeProgress(0, 1, 0, 0, PitchReading.SILENT)))
        val names = StaffScore(lesson).heads.single().joinToString(NAME_SEPARATOR) { it.name }
        findViewById<TextView>(R.id.chordsNotesTextView).text =
            getString(R.string.chords_notes, names, NotePlaceTexts.shortNameOf(resources, lesson.notes.single(), lesson.tuning))
        tabStaffView.contentDescription = NotePlaceTexts.descriptionOf(resources, lesson.notes.single(), lesson.tuning)
        findViewById<TextView>(R.id.chordsUseTextView).setText(useOf(shape))
        resultTextView.setText(if (listeningJob == null) R.string.chords_check_hint else R.string.chords_listening)
    }

    /** Plays the chord; the microphone would hear it, so it stops listening first. */
    private fun hearChord() {
        stopListening()
        hearingJob?.cancel()
        hearingJob = lifecycleScope.launch { lessonSynthPlayer.play(chordLesson(), 0) {} }
    }

    /** Asks for the microphone if needed, then listens. */
    private fun requestListening() {
        if (microphonePermissionManager.needsPermissionRequest()) requestMicrophonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        else startListening()
    }

    /** Listens until told to stop. */
    private fun startListening() {
        if (listeningJob != null) return
        hearingJob?.cancel()
        listeningJob = bassPitchReadings.sound().onEach { window -> window?.let { onSound(it, bassPitchReadings.sampleRateHz) } }.launchIn(lifecycleScope)
        resultTextView.setText(R.string.chords_listening)
        checkButton.setText(R.string.reading_stop)
        checkButton.setIconResource(R.drawable.ic_stop)
    }

    /** Lets go of the microphone. */
    private fun stopListening() {
        listeningJob?.cancel()
        listeningJob = null
        checkButton.setText(R.string.chords_check)
        checkButton.setIconResource(R.drawable.ic_mic)
    }

    /**
     * Says which of the chord's notes sound, once two moments in a row agree.
     *
     * @param samples What the microphone heard. Type: FloatArray
     * @param sampleRate Samples per second. Type: Int
     * @return Unit
     */
    @VisibleForTesting
    internal fun onSound(samples: FloatArray, sampleRate: Int) {
        val chord: TabNote = shape.on(root)
        val heard = chordDetector.heardTones(samples, sampleRate, listOf(chord.expectedFrequencyHz(BassTunings.STANDARD)) + chord.chordHz(BassTunings.STANDARD))
        val isSteady = heard == lastHeard
        lastHeard = heard
        if (!isSteady || heard.none { it == true }) return
        val names = StaffScore(chordLesson()).heads.single().map { it.name }
        val missing = names.filterIndexed { index, _ -> heard[index] == false }
        val cantTell = names.filterIndexed { index, _ -> heard[index] == null }
        resultTextView.text = when {
            missing.isNotEmpty() -> getString(R.string.chords_missing, missing.joinToString(NAME_SEPARATOR))
            cantTell.isNotEmpty() -> getString(R.string.chords_heard_but, cantTell.joinToString(NAME_SEPARATOR))
            else -> getString(R.string.chords_heard)
        }
    }

    /**
     * @param shape A kind of chord. Type: ChordShape
     * @return Its name. Type: Int
     */
    @StringRes
    private fun nameOf(shape: ChordShape): Int = when (shape) {
        ChordShape.FIFTH -> R.string.chord_fifth
        ChordShape.OCTAVE -> R.string.chord_octave
        ChordShape.MAJOR_TENTH -> R.string.chord_major_tenth
        ChordShape.MINOR_TENTH -> R.string.chord_minor_tenth
        ChordShape.MAJOR -> R.string.chord_major
        ChordShape.MINOR -> R.string.chord_minor
        ChordShape.DOMINANT_SEVENTH -> R.string.chord_dominant_seventh
        ChordShape.MINOR_SEVENTH -> R.string.chord_minor_seventh
    }

    /**
     * @param shape A kind of chord. Type: ChordShape
     * @return When to use it. Type: Int
     */
    @StringRes
    private fun useOf(shape: ChordShape): Int = when (shape) {
        ChordShape.FIFTH -> R.string.chord_use_fifth
        ChordShape.OCTAVE -> R.string.chord_use_octave
        ChordShape.MAJOR_TENTH, ChordShape.MINOR_TENTH -> R.string.chord_use_tenth
        ChordShape.MAJOR, ChordShape.MINOR -> R.string.chord_use_three_notes
        ChordShape.DOMINANT_SEVENTH, ChordShape.MINOR_SEVENTH -> R.string.chord_use_seventh
    }

    private companion object {
        const val CHORD_TITLE = "Chord"
        const val CHORD_TEMPO_BPM = 100
        const val NAME_SEPARATOR = ", "

        /** Roots by how soon they turn up in songs with a guitar; 0 is C. */
        val ROOT_NAMES = listOf(
            "G" to 7, "A" to 9, "C" to 0, "D" to 2, "E" to 4, "F" to 5, "B" to 11, "B♭" to 10, "F♯" to 6, "E♭" to 3, "C♯" to 1, "G♯" to 8
        )
        const val FIRST_ROOT = 7
    }
}
