package com.example.wavefret.practice.reading

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.annotation.VisibleForTesting
import androidx.core.content.edit
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.wavefret.R
import com.example.wavefret.common.audio.BassPitchReadings
import com.example.wavefret.common.audio.Chime
import com.example.wavefret.common.audio.PlayedNoteListener
import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.common.music.DailyTuningCheck
import com.example.wavefret.common.music.LatinNoteNames
import com.example.wavefret.common.permission.MicrophonePermissionManager
import com.example.wavefret.common.permission.SystemPermissionChecker
import com.example.wavefret.common.player.PlayedNotes
import com.example.wavefret.common.ui.WaveFretActivity
import com.example.wavefret.common.ui.applySystemBarPadding
import com.example.wavefret.common.ui.showMicrophonePermissionNeeded
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.LessonRhythm
import com.example.wavefret.practice.NotePlaceTexts
import com.example.wavefret.practice.NoteValue
import com.example.wavefret.practice.PitchReading
import com.example.wavefret.practice.PracticeDisplayFormatter
import com.example.wavefret.practice.PracticeProgress
import com.example.wavefret.practice.StaffScore
import com.example.wavefret.practice.TabStaffView
import com.example.wavefret.practice.songimport.FretboardPositionFinder
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * Teaches reading the bass clef by playing: a note appears on the staff,
 * the player finds it on the bass, and the next one comes by itself, so
 * the hands never leave the strings.
 *
 * Android framework glue around the tested [ReadingCourse] and
 * [PlayedNoteListener]; verified on-device.
 */
class ReadingActivity : WaveFretActivity() {

    private val microphonePermissionManager by lazy { MicrophonePermissionManager(SystemPermissionChecker(this)) }
    private val preferences by lazy { getSharedPreferences(PREFERENCES_NAME, MODE_PRIVATE) }
    private val positionFinder = FretboardPositionFinder(BassTunings.STANDARD)
    private val bassPitchReadings by lazy { BassPitchReadings() }
    private var playedNoteListener = PlayedNoteListener()
    private var listeningJob: Job? = null
    private var nextNoteJob: Job? = null
    private var shownAtMillis = 0L
    private lateinit var course: ReadingCourse
    private var stringTuningWatch = StringTuningWatch()

    @VisibleForTesting
    internal lateinit var shownNote: Exercise
        private set

    private lateinit var staffView: TabStaffView
    private lateinit var feedbackTextView: TextView
    private lateinit var listenButton: MaterialButton

    private val requestMicrophonePermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) startListening() else showMicrophonePermissionNeeded(findViewById(R.id.readingRoot), R.string.ear_training_permission_needed)
    }

    /**
     * @param savedInstanceState Previously saved state, or null on first creation. Type: Bundle?
     * @return Unit
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_reading)
        findViewById<View>(R.id.readingRoot).applySystemBarPadding(applyTop = true, applyBottom = true)
        findViewById<MaterialToolbar>(R.id.topAppBar).apply {
            setTitle(R.string.skill_reading_title)
            setNavigationOnClickListener { finish() }
        }
        staffView = findViewById<TabStaffView>(R.id.readingStaffView).apply {
            showsStaff = true
            showsWholeLesson = true
        }
        feedbackTextView = findViewById(R.id.readingFeedbackTextView)
        listenButton = findViewById(R.id.readingListenButton)
        findViewById<View>(R.id.readingTunerButton).setOnClickListener {
            startActivity(Intent().setClassName(this, DailyTuningCheck.TUNER_ACTIVITY))
        }
        listenButton.setOnClickListener { if (listeningJob == null) requestListening() else stopListening() }
        findViewById<View>(R.id.readingShowMeButton).setOnClickListener { showPlace() }

        val levelGroup = findViewById<ChipGroup>(R.id.readingLevelChipGroup)
        for (level in ReadingLevel.entries) {
            val chip = layoutInflater.inflate(R.layout.item_string_chip, levelGroup, false) as Chip
            chip.id = View.generateViewId()
            chip.tag = level
            chip.setText(nameOf(level))
            chip.setOnClickListener { startLevel(level) }
            levelGroup.addView(chip)
        }
        startLevel(ReadingLevel.entries.find { it.name == preferences.getString(LEVEL_KEY, null) } ?: ReadingLevel.OPEN_STRINGS)
    }

    /** Lets go of the microphone as soon as the screen is hidden. */
    override fun onPause() {
        super.onPause()
        stopListening()
    }

    /**
     * @param level Notes to practise from now on. Type: ReadingLevel
     * @return Unit
     */
    private fun startLevel(level: ReadingLevel) {
        course = ReadingCourse(level)
        showLevel()
        showNextNote()
    }

    /** Marks the level being practised, says how to read its notes, and remembers it for next time. */
    private fun showLevel() {
        preferences.edit { putString(LEVEL_KEY, course.level.name) }
        val levelGroup = findViewById<ChipGroup>(R.id.readingLevelChipGroup)
        for (index in 0 until levelGroup.childCount) (levelGroup.getChildAt(index) as Chip).let { it.isChecked = it.tag == course.level }
        findViewById<TextView>(R.id.readingTipTextView).text = LatinNoteNames.inText(this, getString(tipOf(course.level)))
    }

    /** Puts a new note on the staff. */
    private fun showNextNote() {
        nextNoteJob?.cancel()
        nextNoteJob = null
        val note = positionFinder.positionFor(course.next(), previousNote = null)
        shownNote = Exercise(
            NOTE_TITLE, BassTunings.STANDARD, NOTE_TEMPO_BPM, listOf(note),
            rhythm = LessonRhythm(listOf(NoteValue.WHOLE.beats), listOf(0.0), 0.0)
        )
        staffView.render(shownNote, PracticeDisplayFormatter().format(shownNote, PracticeProgress(0, 1, 0, 0, PitchReading.SILENT)))
        staffView.contentDescription = getString(R.string.reading_staff_description)
        feedbackTextView.setText(if (listeningJob == null) R.string.reading_start_hint else R.string.reading_play_it)
        stringTuningWatch = StringTuningWatch()
        findViewById<View>(R.id.readingTunerButton).isVisible = false
        showStreak()
        shownAtMillis = SystemClock.elapsedRealtime()
    }

    /** Says how many notes in a row were read, out of those that open the next level. */
    private fun showStreak() {
        val isLastLevel = course.level == ReadingLevel.entries.last()
        findViewById<TextView>(R.id.readingStreakTextView).text =
            if (isLastLevel) getString(R.string.reading_streak_last_level, course.streak)
            else getString(R.string.reading_streak, course.streak, ReadingCourse.NOTES_TO_UNLOCK)
    }

    /** Gives the note away: its name and where it is. */
    private fun showPlace() {
        course.giveUp()
        showStreak()
        feedbackTextView.text = getString(
            R.string.reading_it_is, nameAndPlace(),
            LatinNoteNames.inText(this, NotePlaceTexts.pluckedStringsOf(resources, shownNote.notes.single(), shownNote.tuning))
        )
    }

    /** @return The shown note's name and place, such as "G, E · fret 3". Type: String */
    private fun nameAndPlace(): String = getString(
        R.string.reading_name_and_place, LatinNoteNames.inText(this, StaffScore(shownNote).heads.single().single().name),
        LatinNoteNames.inText(this, NotePlaceTexts.shortNameOf(resources, shownNote.notes.single(), shownNote.tuning))
    )

    /**
     * @param frequencyHz Pitch heard, or null for silence. Type: Double?
     * @return Unit
     */
    @VisibleForTesting
    internal fun onPitch(frequencyHz: Double?) {
        val stringTuning = if (nextNoteJob == null) stringTuningWatch.onPitch(shownNote.notes.single(), frequencyHz) else StringTuning.FINE
        if (stringTuning != StringTuning.FINE) return showStringTuning(stringTuning)
        val playedMidi = playedNoteListener.onPitch(frequencyHz) ?: return
        if (nextNoteJob != null) return
        when (course.play(playedMidi)) {
            ReadingAnswer.RIGHT -> onRight()
            ReadingAnswer.WRONG_OCTAVE -> feedbackTextView.setText(R.string.reading_wrong_octave)
            ReadingAnswer.HIGHER_THAN_PLAYED -> feedbackTextView.setText(R.string.reading_higher)
            ReadingAnswer.LOWER_THAN_PLAYED -> feedbackTextView.setText(R.string.reading_lower)
        }
        showStreak()
    }

    /**
     * Says what is wrong with the string, instead of calling the note wrong.
     *
     * @param stringTuning What was heard. Type: StringTuning
     * @return Unit
     */
    private fun showStringTuning(stringTuning: StringTuning) {
        val stringName = LatinNoteNames.inText(this, shownNote.notes.single().stringName(shownNote.tuning))
        feedbackTextView.text = when (stringTuning) {
            StringTuning.TOO_LOW -> getString(R.string.reading_string_low, stringName)
            StringTuning.TOO_HIGH -> getString(R.string.reading_string_high, stringName)
            StringTuning.CHECK_OPEN_STRING -> getString(R.string.reading_check_open_string, stringName)
            StringTuning.OPEN_STRING_IS_FINE -> getString(R.string.reading_open_string_fine, stringName)
            StringTuning.FINE, StringTuning.WAIT -> return
        }
        if (stringTuning == StringTuning.TOO_LOW || stringTuning == StringTuning.TOO_HIGH) findViewById<View>(R.id.readingTunerButton).isVisible = true
    }

    /** Chimes, says where the note was and how long it took, then moves on by itself. */
    private fun onRight() {
        countPlayed(PlayedNotes.PER_ANSWER)
        chime(if (course.hasJustUnlocked) Chime.ALL_DONE else Chime.RIGHT)
        val seconds = (SystemClock.elapsedRealtime() - shownAtMillis) / MILLIS_PER_SECOND
        val feedback = getString(R.string.reading_right, nameAndPlace(), seconds)
        feedbackTextView.text = if (course.hasJustUnlocked) getString(R.string.reading_unlocked, feedback) else feedback
        if (course.hasJustUnlocked) showLevel()
        nextNoteJob = lifecycleScope.launch {
            delay(if (course.hasJustUnlocked) UNLOCKED_MILLIS else RIGHT_MILLIS)
            showNextNote()
        }
    }

    /** Asks for the microphone if needed, then listens. */
    private fun requestListening() {
        if (microphonePermissionManager.needsPermissionRequest()) requestMicrophonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        else startListening()
    }

    /** Listens until told to stop. */
    private fun startListening() {
        if (listeningJob != null) return
        playedNoteListener = PlayedNoteListener()
        listeningJob = bassPitchReadings.pitches().onEach(::onPitch).launchIn(lifecycleScope)
        shownAtMillis = SystemClock.elapsedRealtime()
        feedbackTextView.setText(R.string.reading_play_it)
        findViewById<View>(R.id.readingTunerButton).isVisible = false
        listenButton.setText(R.string.reading_stop)
        listenButton.setIconResource(R.drawable.ic_stop)
    }

    /** Lets go of the microphone; what was heard stays on screen. */
    private fun stopListening() {
        if (feedbackTextView.text == getString(R.string.reading_play_it)) feedbackTextView.setText(R.string.reading_start_hint)
        listeningJob?.cancel()
        listeningJob = null
        listenButton.setText(R.string.reading_start)
        listenButton.setIconResource(R.drawable.ic_mic)
        if (nextNoteJob != null) showNextNote()
    }

    /**
     * @param level A level. Type: ReadingLevel
     * @return Its name. Type: Int
     */
    @StringRes
    private fun nameOf(level: ReadingLevel): Int = when (level) {
        ReadingLevel.OPEN_STRINGS -> R.string.reading_level_open_strings
        ReadingLevel.LOW_NATURALS -> R.string.reading_level_low_naturals
        ReadingLevel.FIRST_POSITION -> R.string.reading_level_first_position
        ReadingLevel.SHARPS_AND_FLATS -> R.string.reading_level_sharps_and_flats
        ReadingLevel.ABOVE_THE_STAFF -> R.string.reading_level_above_the_staff
    }

    /**
     * @param level A level. Type: ReadingLevel
     * @return How to read its notes. Type: Int
     */
    @StringRes
    private fun tipOf(level: ReadingLevel): Int = when (level) {
        ReadingLevel.OPEN_STRINGS -> R.string.reading_tip_open_strings
        ReadingLevel.LOW_NATURALS -> R.string.reading_tip_low_naturals
        ReadingLevel.FIRST_POSITION -> R.string.reading_tip_first_position
        ReadingLevel.SHARPS_AND_FLATS -> R.string.reading_tip_sharps_and_flats
        ReadingLevel.ABOVE_THE_STAFF -> R.string.reading_tip_above_the_staff
    }

    private companion object {
        const val PREFERENCES_NAME = "reading"
        const val LEVEL_KEY = "level"
        const val NOTE_TITLE = "Note"
        const val NOTE_TEMPO_BPM = 60
        const val RIGHT_MILLIS = 1_200L
        const val UNLOCKED_MILLIS = 3_000L
        const val MILLIS_PER_SECOND = 1000.0
    }
}
