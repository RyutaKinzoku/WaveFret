package com.example.wavefret.practice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.VisibleForTesting
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.wavefret.AppContainer
import com.example.wavefret.R
import com.example.wavefret.common.audio.Chime
import com.example.wavefret.common.audio.MediaCodecAudioDecoder
import com.example.wavefret.common.audio.Metronome
import com.example.wavefret.common.audio.OutputRoute
import com.example.wavefret.common.audio.ToneGeneratorClickPlayer
import com.example.wavefret.common.music.LatinNoteNames
import com.example.wavefret.common.music.NoteNameText
import com.example.wavefret.common.player.ExperiencePreference
import com.example.wavefret.common.time.ElapsedRealtimeClock
import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.common.ui.WaveFretActivity
import com.example.wavefret.common.ui.applySystemBarPadding
import com.example.wavefret.common.ui.showMicrophonePermissionNeeded
import com.example.wavefret.practice.chords.ChordNames
import com.example.wavefret.practice.daily.DailyPart
import com.example.wavefret.practice.daily.DailyStep
import com.example.wavefret.practice.daily.DailySummary
import com.example.wavefret.practice.daily.DailyTexts
import com.example.wavefret.practice.hands.HandCard
import com.example.wavefret.practice.hands.HandCardActivity
import com.example.wavefret.practice.hands.HandCardGate
import com.example.wavefret.practice.hands.HandCardStore
import com.example.wavefret.practice.hands.HandNeeds
import com.example.wavefret.practice.jam.OpenEPluck
import com.example.wavefret.practice.jam.TuneUp
import com.example.wavefret.practice.memorize.MemorizeActivity
import com.example.wavefret.practice.memorize.MemorizeDrill
import com.example.wavefret.practice.memorize.SongPlace
import com.example.wavefret.practice.playalong.LessonAudioStore
import com.example.wavefret.practice.playalong.PlayAlongActivity
import com.example.wavefret.practice.progression.ExercisePickerItem
import com.example.wavefret.practice.progression.ExercisePickerItemsBuilder
import com.example.wavefret.practice.progression.LessonPass
import com.example.wavefret.practice.progression.PerformanceRating
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult
import com.example.wavefret.practice.progression.PracticeSummary
import com.example.wavefret.practice.progression.PracticeSummaryBuilder
import com.example.wavefret.practice.progression.TimingSummary
import com.example.wavefret.practice.share.SongFormat
import com.example.wavefret.practice.share.SongSharer
import com.example.wavefret.practice.showpiece.LostRun
import com.example.wavefret.practice.showpiece.LostRunSummary
import com.example.wavefret.practice.showpiece.ShowStep
import com.example.wavefret.practice.showpiece.Showpiece
import com.example.wavefret.practice.showpiece.ShowpieceAttempt
import com.example.wavefret.practice.showpiece.ShowpieceOutcome
import com.example.wavefret.practice.showpiece.ShowpieceResult
import com.example.wavefret.practice.showpiece.ShowpieceSummary
import com.example.wavefret.practice.showpiece.ShowpieceTexts
import com.example.wavefret.practice.songimport.FretboardPositionFinder
import com.example.wavefret.practice.songimport.LessonProblem
import com.example.wavefret.practice.songimport.LessonProblemException
import com.example.wavefret.practice.songimport.LessonSynchronizer
import com.example.wavefret.practice.songimport.OnDeviceLessonTranscriber
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar
import java.io.IOException
import kotlin.math.abs
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Practice screen. The chosen exercise sits in a card that opens a picker
 * sheet (easiest first, with level, best score, mastery and the
 * recommendation); a mode toggle explains wait vs tempo mode; the tab is
 * previewed before starting; Start/Stop sits in the thumb zone; and a
 * finished run ends on a summary sheet with the score, badges and a
 * one-tap "next exercise". The app bar opens the song library to add songs.
 *
 * Android framework glue — every decision lives in the tested sessions,
 * [PracticeController], [PracticeDisplayFormatter], [TabStaffLayout],
 * [Metronome], importers and progression classes — so it is verified on-device.
 */
class PracticeActivity : WaveFretActivity() {

    private lateinit var rootView: ViewGroup
    private lateinit var exerciseCard: View
    private lateinit var exerciseTitleTextView: TextView
    private lateinit var exerciseDetailTextView: TextView
    private lateinit var practiceModeToggleGroup: MaterialButtonToggleGroup
    private lateinit var modeHelpTextView: TextView
    private lateinit var speedToggleGroup: MaterialButtonToggleGroup
    private lateinit var currentNoteTextView: TextView
    private lateinit var chordNameTextView: TextView

    /** Right notes of this run so far, and those of any run not yet added to the day. */
    private var lastHitCount = 0
    private var uncountedHits = 0

    /** Names of the chords in the lesson on screen, kept while it stays there. */
    private var chordNames: Pair<Exercise, ChordNames>? = null
    private var noteHeads: Pair<Exercise, List<List<StaffPitch>>>? = null
    private val noteNameText by lazy { NoteNameText(this) }
    private lateinit var pluckTextView: TextView
    private lateinit var feedbackTextView: TextView
    private lateinit var timingTextView: TextView
    private lateinit var tabStaffView: TabStaffView
    private lateinit var progressIndicator: LinearProgressIndicator
    private lateinit var noteProgressTextView: TextView
    private lateinit var startStopButton: MaterialButton

    private val appContainer = AppContainer(this)
    private val monotonicClock = ElapsedRealtimeClock()
    private val practiceDisplayFormatter = PracticeDisplayFormatter()
    private val exercisePickerItemsBuilder by lazy { ExercisePickerItemsBuilder(appContainer.exerciseProgression) }
    private val practiceSummaryBuilder by lazy { PracticeSummaryBuilder(appContainer.exerciseProgression) }
    private val practiceController = PracticeListeningPipeline.createController(monotonicClock)
    private val clickDelayStore by lazy { ClickDelayStore(this) }
    private var metronomeClickPlayer: ToneGeneratorClickPlayer? = null

    /** How the player hears the click of the current run. */
    private var clickRoute = OutputRoute.SPEAKER

    private var exercisePickerItems: List<ExercisePickerItem> = emptyList()
    private var selectedExercise: Exercise? = null

    /** The step of a riff being learned to play for people, or null in ordinary practice. */
    private var showpieceAttempt: ShowpieceAttempt? = null

    /** Where the phrases of the song played without the tab are. */
    private var songPlace: Pair<Exercise, SongPlace>? = null

    /** The tricky bit being practised, pauses between passes included, or null. */
    private var trickyDrill: TrickyDrill? = null
    private var barLoop: BarLoop? = null
    private val isExperienced by lazy { ExperiencePreference(this).experience.isExperienced }

    /** The song's parts, and which one is practised, or null for the whole song. */
    private var songParts: List<IntRange> = emptyList()
    private var partIndex: Int? = null

    /** What is on screen, and the note whose place the player asked to see while reading the staff. */
    private var shownProgress: Pair<Exercise, PracticeProgress>? = null
    private var revealedNoteIndex: Int? = null
    private var nextPassJob: Job? = null

    /** The tricky bit the open summary offers, which the open E would start, or null. */
    private var offeredDrill: TrickyDrill? = null

    /** Opens the next part of the day, while a card offers it. */
    private var offeredPart: Intent? = null

    /** Waits for the open E that starts a riff's run, or null while something else goes on. */
    private var pluckJob: Job? = null

    /** Whether an open E would start a run now. Type: Boolean */
    @get:VisibleForTesting
    internal val isListeningForPluck: Boolean get() = pluckJob != null
    private lateinit var handCardGate: HandCardGate

    private var openSummary: BottomSheetDialog? = null

    /** False while the screen shows a riff that was just learned: a stray pluck must not hide that. */
    private var canStartByPluck = true
    private var isInFront = false

    private val syncAudioPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { audioUri ->
        audioUri?.let(::syncLessonWithAudio)
    }
    private var practiceProgressJob: Job? = null

    /** What follows the run that has just ended, while its last note is still on screen. */
    private var endedRun: (() -> Unit)? = null
    private var metronomeJob: Job? = null
    private var hearingJob: Job? = null
    private val lessonSynthPlayer = LessonSynthPlayer()

    private val requestMicrophonePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) startPractice() else showMicrophonePermissionNeeded(rootView, R.string.practice_permission_needed)
    }

    /**
     * @param savedInstanceState Previously saved state, or null on first creation. Type: Bundle?
     * @return Unit
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_practice)
        handCardGate = HandCardGate(this, hasOffered = savedInstanceState != null)
        rootView = findViewById(R.id.practiceRoot)
        exerciseCard = findViewById(R.id.practiceExerciseCard)
        exerciseTitleTextView = findViewById(R.id.practiceExerciseTitleTextView)
        exerciseDetailTextView = findViewById(R.id.practiceExerciseDetailTextView)
        practiceModeToggleGroup = findViewById(R.id.practiceModeToggleGroup)
        modeHelpTextView = findViewById(R.id.practiceModeHelpTextView)
        speedToggleGroup = findViewById(R.id.practiceSpeedToggleGroup)
        currentNoteTextView = findViewById(R.id.practiceCurrentNoteTextView)
        chordNameTextView = findViewById(R.id.practiceChordNameTextView)
        pluckTextView = findViewById(R.id.practicePluckTextView)
        feedbackTextView = findViewById(R.id.practiceFeedbackTextView)
        timingTextView = findViewById(R.id.practiceTimingTextView)
        tabStaffView = findViewById(R.id.practiceTabStaffView)
        progressIndicator = findViewById(R.id.practiceProgressIndicator)
        noteProgressTextView = findViewById(R.id.practiceNoteProgressTextView)
        startStopButton = findViewById(R.id.practiceStartButton)

        val topAppBar = findViewById<MaterialToolbar>(R.id.topAppBar)
        topAppBar.setTitle(R.string.practice_title)
        topAppBar.setNavigationOnClickListener { finish() }
        topAppBar.inflateMenu(R.menu.menu_practice)
        topAppBar.setOnMenuItemClickListener { menuItem ->
            val exercise = selectedExercise
            when (menuItem.itemId) {
                R.id.practiceImportSongMenuItem -> startActivity(SongLibraryActivity.intentFor(this, showAddSong = true))
                R.id.practiceEditLessonMenuItem -> exercise?.let {
                    startActivity(LessonEditorActivity.intentFor(this, appContainer.writtenSong(it.title) ?: it, originalTitle = it.title))
                }
                R.id.practiceShareMenuItem -> exercise?.title?.let(::askHowToShare)
                R.id.practiceHandsMenuItem -> startActivity(HandCardActivity.intentForAll(this))
                R.id.practiceLoopMenuItem -> exercise?.let { askForLoop(it.title) }
                R.id.practiceAddAudioMenuItem -> exercise?.let { syncAudioPicker.launch(arrayOf("audio/*", "video/mp4")) }
                else -> return@setOnMenuItemClickListener false
            }
            true
        }
        topAppBar.applySystemBarPadding(applyTop = true, applyBottom = false)
        findViewById<View>(R.id.practiceBottomBar).applySystemBarPadding(applyTop = false, applyBottom = true)

        practiceModeToggleGroup.check(if (isExperienced) R.id.practiceTempoModeButton else R.id.practiceWaitModeButton)
        practiceModeToggleGroup.addOnButtonCheckedListener { _, _, isChecked -> if (isChecked) onPracticeModeChanged() }
        speedToggleGroup.check(R.id.practiceSlowSpeedButton)
        speedToggleGroup.addOnButtonCheckedListener { _, _, isChecked -> if (isChecked) onPracticeModeChanged() }
        exerciseCard.setOnClickListener { showExercisePicker() }
        findViewById<View>(R.id.practicePlayAlongButton).setOnClickListener {
            selectedExercise?.let { exercise -> startActivity(PlayAlongActivity.intentFor(this, exercise.title)) }
        }
        startStopButton.setOnClickListener { onStartStopClicked() }
        findViewById<View>(R.id.practiceHearButton).setOnClickListener { onHearClicked() }
        findViewById<View>(R.id.practicePartButton).setOnClickListener { showParts() }
        NotationPreference.bindSwitch(findViewById(R.id.practiceNotationButton), tabStaffView) {
            renderCurrentNote()
            showFingersLegend()
        }
        currentNoteTextView.setOnClickListener {
            revealedNoteIndex = shownProgress?.second?.currentNoteIndex
            renderCurrentNote()
        }

        if (isShowpiece()) {
            topAppBar.setTitle(R.string.setlist_title)
            topAppBar.menu.clear()
            exerciseCard.isClickable = false
            exerciseCard.isFocusable = false
            findViewById<View>(R.id.practiceExerciseChevron).isVisible = false
            practiceModeToggleGroup.isVisible = false
        }
        topAppBar.inflateMenu(R.menu.menu_hands)
        refreshExercises(preferredTitle = intent.getStringExtra(EXTRA_EXERCISE_TITLE))
    }

    /** @return Whether the screen was opened to learn a riff step by step. Type: Boolean */
    private fun isShowpiece(): Boolean = intent.getBooleanExtra(EXTRA_IS_SHOWPIECE, false)

    /**
     * @return Unit
     */
    override fun onResume() {
        super.onResume()
        isInFront = true
        showSongAsItIsNow()
        if (handCardGate.open(HandNeeds.of(selectedExercise?.notes.orEmpty()))) return
        listenForPluck()
    }

    /**
     * The song may have been changed, renamed or deleted on another screen since it was shown.
     *
     * @return Unit
     */
    private fun showSongAsItIsNow() {
        val title = selectedExercise?.title ?: return
        val piece = showpieceAttempt?.piece
        if (piece != null && piece != appContainer.showpieceNamed(title)) return refreshExercises(preferredTitle = title)
        val shown = exercisePickerItems.lastOrNull { it.exercise.title == title }?.exercise
        if (appContainer.allExercises().lastOrNull { it.title == title } == shown) return
        partIndex = null
        refreshExercises(preferredTitle = title)
    }

    /**
     * Stops listening and the metronome when the screen is no longer visible.
     *
     * @return Unit
     */
    override fun onPause() {
        super.onPause()
        isInFront = false
        stopListeningForPluck()
        stopHearing()
        // Leaving before the result shows must not lose the run
        goToResult()
        if (isFinishing) openSummary?.dismiss()
        leaveTrickyBit()
        leaveLoop()
        stopPractice()
        selectedExercise?.let(::showPreview)
        metronomeClickPlayer?.release()
        metronomeClickPlayer = null
    }

    /**
     * Reloads exercises and history, then selects the preferred title, the
     * current one, or the recommended one, in that order.
     *
     * @param preferredTitle Title to select if present, or null. Type: String?
     * @return Unit
     */
    private fun refreshExercises(preferredTitle: String?) {
        val results = appContainer.practiceResultsRepository.listResults()
        val importedTitles = appContainer.importedExercisesRepository.listExercises().map { it.title }.toSet()
        exercisePickerItems = exercisePickerItemsBuilder.build(
            appContainer.allExercises(), results, LocalDay.of(appContainer.clock.currentTimeMillis()), importedTitles
        )
        val chosenItem = exercisePickerItems.lastOrNull { it.exercise.title == preferredTitle }
            ?: exercisePickerItems.lastOrNull { it.exercise.title == selectedExercise?.title }
            ?: exercisePickerItems.firstOrNull { it.isRecommended }
            ?: exercisePickerItems.firstOrNull()
        chosenItem?.let(::selectExercise)
    }

    /**
     * @param pickerItem Exercise the player chose. Type: ExercisePickerItem
     * @return Unit
     */
    private fun selectExercise(pickerItem: ExercisePickerItem) {
        stopHearing()
        stopPractice()
        trickyDrill = null
        barLoop = null
        val isNewChoice = selectedExercise?.title != pickerItem.exercise.title
        songParts = if (isShowpiece()) emptyList() else SongParts.of(pickerItem.exercise)
        if (isNewChoice) partIndex = null
        selectedExercise = partIndex?.let { pickerItem.exercise.excerpt(songParts[it]) } ?: pickerItem.exercise
        findViewById<MaterialButton>(R.id.practicePartButton).apply {
            isVisible = songParts.size > 1
            text = nameOfPart(partIndex)
        }
        showSpeeds(pickerItem.exercise)
        if (isNewChoice) {
            selectSpeed(PracticeSpeed.startingFor(pickerItem.exercise.title, appContainer.practiceResultsRepository.listResults(), isExperienced))
        }
        val shownTitle = ShownNames.of(resources, pickerItem.exercise.title)
        exerciseTitleTextView.text = shownTitle
        exerciseDetailTextView.text = describeExercise(pickerItem)
        exerciseDetailTextView.contentDescription = null
        exerciseCard.contentDescription = getString(R.string.practice_choose_exercise_description, shownTitle)
        tabStaffView.contentDescription = getString(R.string.practice_tab_description, shownTitle)
        findViewById<View>(R.id.practicePlayAlongButton).isVisible =
            pickerItem.exercise.noteOnsetsMillis != null && pickerItem.exercise.mediaSource != null
        val practiceMenu = findViewById<MaterialToolbar>(R.id.topAppBar).menu
        listOf(R.id.practiceEditLessonMenuItem, R.id.practiceShareMenuItem, R.id.practiceAddAudioMenuItem).forEach { itemId ->
            practiceMenu.findItem(itemId)?.isVisible = pickerItem.isImported
        }
        findViewById<View>(R.id.practiceMemorizeButton).isVisible = false
        if (isShowpiece()) prepareShowStep(pickerItem.exercise)
        tabStaffView.indexFret = if (isExperienced) null else selectedExercise?.let { FingerNumbers.indexFretOf(it.notes) }
        showHandReminder(pickerItem.exercise.title)
        selectedExercise?.let(::showPreview)
    }

    /**
     * The day's warm-up is the time to look at the hands: one thing, never scored.
     *
     * @param title What is about to be played. Type: String
     * @return Unit
     */
    private fun showHandReminder(title: String) {
        val day = appContainer.dailySet()
        val isWarmUp = DailyPart.WARM_UP !in day.done && day.pieceFor(DailyPart.WARM_UP)?.title == title
        val needs = HandNeeds.of(selectedExercise?.notes.orEmpty()).let { if (showpieceAttempt?.step?.hidesTab == true) it.copy(hasFingers = false) else it }
        val today = LocalDay.of(appContainer.clock.currentTimeMillis())
        val card = if (!isWarmUp || isExperienced) null else HandCard.reminderOn(today, needs, HandCardStore(this).seen)
        findViewById<TextView>(R.id.practiceHandReminderTextView).apply {
            isVisible = card != null
            if (card != null) text = getString(R.string.hands_reminder, getString(card.reminder))
        }
    }

    /**
     * Sends the whole song, even while only a part of it is being practised.
     *
     * @param title The player's own song. Type: String
     * @return Unit
     */
    private fun askHowToShare(title: String) {
        val song = appContainer.writtenSong(title) ?: exercisePickerItems.lastOrNull { it.exercise.title == title }?.exercise ?: return
        MaterialAlertDialogBuilder(this)
            .setIcon(R.drawable.ic_share)
            .setTitle(R.string.share_song_title)
            .setAdapter(shareChoices()) { _, choice ->
                share(song, SongFormat.entries[choice])
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /**
     * @param song Song to send. Type: Exercise
     * @param format What to send it as. Type: SongFormat
     * @return Unit
     */
    private fun share(song: Exercise, format: SongFormat) {
        val preparing = MaterialAlertDialogBuilder(this).setMessage(R.string.share_song_preparing)
            // A stray touch must not stop it
            .setCancelable(false).setNegativeButton(R.string.cancel, null).create()
        val sharing = lifecycleScope.launch {
            try {
                val intent = withContext(Dispatchers.Default) { SongSharer(this@PracticeActivity).intentFor(song, format) }
                startActivity(intent)
            } catch (notWritten: IOException) {
                Toast.makeText(this@PracticeActivity, R.string.share_song_failed, Toast.LENGTH_LONG).show()
            } finally {
                preparing.dismiss()
            }
        }
        // Playing a whole song into a file takes a few seconds
        if (format == SongFormat.AUDIO) {
            preparing.setOnDismissListener { sharing.cancel() }
            preparing.show()
        }
    }

    /** @return A row for each way to send a song. Type: ArrayAdapter<SongFormat> */
    private fun shareChoices() = object : ArrayAdapter<SongFormat>(this, R.layout.item_add_song_option, SongFormat.entries) {
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val row = convertView ?: layoutInflater.inflate(R.layout.item_add_song_option, parent, false).apply {
                // The list takes the tap
                isClickable = false
                isFocusable = false
            }
            val format = SongFormat.entries[position]
            row.findViewById<ImageView>(R.id.addSongOptionIcon).setImageResource(format.icon)
            row.findViewById<TextView>(R.id.addSongOptionTitle).setText(format.label)
            row.findViewById<TextView>(R.id.addSongOptionBody).setText(format.explanation)
            return row
        }
    }

    /**
     * @param index One of the song's parts, or null for all of it. Type: Int?
     * @return Its name. Type: String
     */
    private fun nameOfPart(index: Int?): String =
        if (index == null) getString(R.string.part_whole_song) else getString(R.string.part_name, index + 1, songParts.size)

    /** Lets the player choose which part of a long song to practise. */
    private fun showParts() {
        val choices = listOf<Int?>(null) + songParts.indices
        val labels = choices.map { index ->
            val range = index?.let(songParts::get) ?: return@map nameOfPart(null)
            listOf(nameOfPart(index), getString(R.string.part_notes, range.first + 1, range.last + 1)).joinToString(DETAIL_SEPARATOR)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.part_choose)
            .setSingleChoiceItems(labels.toTypedArray(), choices.indexOf(partIndex)) { dialog, position ->
                dialog.dismiss()
                choosePart(choices[position])
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /**
     * @param index One of the song's parts, or null for all of it. Type: Int?
     * @return Unit
     */
    @VisibleForTesting
    internal fun choosePart(index: Int?) {
        partIndex = index
        exercisePickerItems.lastOrNull { it.exercise.title == selectedExercise?.title }?.let(::selectExercise)
    }

    /**
     * Sets the screen up for the riff's current step: its mode, its tempo
     * and whether the tab is there to help.
     *
     * @param lesson The riff's whole lesson. Type: Exercise
     * @return Unit
     */
    private fun prepareShowStep(lesson: Exercise) {
        val piece = appContainer.showpieceNamed(lesson.title)
        val attempt = piece.attempt()
        showpieceAttempt = attempt
        val riff = piece.lessonFrom(lesson).let { it.atTempo(attempt.tempoBpm(it.tempoBpm)) }
        selectedExercise = riff
        practiceModeToggleGroup.check(
            if (attempt.step.practiceMode == PracticeMode.TEMPO) R.id.practiceTempoModeButton else R.id.practiceWaitModeButton
        )
        exerciseDetailTextView.text = listOf(
            getString(R.string.setlist_step, attempt.step.ordinal + 1, ShowStep.entries.size, getString(ShowpieceTexts.nameOf(attempt.step))),
            getString(R.string.practice_exercise_tempo, riff.tempoBpm)
        ).joinToString(DETAIL_SEPARATOR)
        exerciseCard.contentDescription = null
        modeHelpTextView.setText(ShowpieceTexts.helpFor(attempt))
        findViewById<View>(R.id.practiceTabCard).isVisible = !attempt.step.hidesTab
        findViewById<View>(R.id.practicePlayAlongButton).isVisible = false
        showMemorizing(piece, piece.lessonFrom(lesson))
    }

    /**
     * Offers memorizing the riff, or says how much of it the player knows.
     *
     * @param piece The riff. Type: Showpiece
     * @param lesson What is learned of it. Type: Exercise
     * @return Unit
     */
    private fun showMemorizing(piece: Showpiece, lesson: Exercise) {
        findViewById<MaterialButton>(R.id.practiceMemorizeButton).apply {
            isVisible = piece.canBeMemorized
            val drill = MemorizeDrill(lesson, piece.memorizedPhrases)
            text = if (drill.knownPhraseCount == 0) getString(R.string.memorize_open)
            else getString(R.string.memorize_open_known, drill.knownPhraseCount, drill.phraseCount)
            setOnClickListener { startActivity(MemorizeActivity.intentFor(this@PracticeActivity, piece.title)) }
        }
    }

    /**
     * Gives the selected lesson the timing of an audio file: the file is
     * decoded and transcribed, the lesson's notes are lined up with what was
     * heard, and the file is kept for play-along.
     *
     * @param audioUri Audio file chosen by the player. Type: Uri
     * @return Unit
     */
    private fun syncLessonWithAudio(audioUri: Uri) {
        val lesson = selectedExercise ?: return
        val progressView = layoutInflater.inflate(R.layout.dialog_transcribing, rootView, false)
        progressView.findViewById<TextView>(R.id.transcribingStepTextView).setText(R.string.practice_syncing_audio)
        val progressDialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.practice_add_audio)
            .setView(progressView)
            .setCancelable(false)
            .create()
        val syncJob = lifecycleScope.launch {
            try {
                val syncedLesson = withContext(Dispatchers.Default) {
                    val decodedAudio = MediaCodecAudioDecoder(this@PracticeActivity).decode(audioUri)
                    val heardNotes = OnDeviceLessonTranscriber(this@PracticeActivity)
                        .transcribeNotes(decodedAudio.samples, decodedAudio.sampleRateHz, isFullSong = true)
                    val storedAudioName = contentResolver.openInputStream(audioUri)?.use { audioStream ->
                        LessonAudioStore(appContainer.appStorageDirectoryProvider).store(lesson.title + AUDIO_FILE_SUFFIX, audioStream)
                    } ?: throw LessonProblemException(LessonProblem.UNREADABLE_FILE)
                    LessonSynchronizer(FretboardPositionFinder(lesson.tuning))
                        .synchronize(lesson, heardNotes, LessonMediaSource.StoredAudio(storedAudioName))
                }
                appContainer.importedExercisesRepository.save(syncedLesson)
                progressDialog.dismiss()
                refreshExercises(preferredTitle = syncedLesson.title)
                Snackbar.make(rootView, R.string.practice_song_added, Snackbar.LENGTH_LONG)
                    .setAnchorView(startStopButton)
                    .setAction(R.string.practice_play_along) { startActivity(PlayAlongActivity.intentFor(this@PracticeActivity, syncedLesson.title)) }
                    .show()
            } catch (syncFailure: IllegalArgumentException) {
                progressDialog.dismiss()
                Snackbar.make(rootView, getString(R.string.transcription_failed, getString(LessonProblem.of(syncFailure, otherwise = LessonProblem.UNREADABLE_AUDIO).text)), Snackbar.LENGTH_LONG)
                    .setAnchorView(startStopButton)
                    .show()
            } catch (deniedFile: SecurityException) {
                progressDialog.dismiss()
                Snackbar.make(rootView, getString(R.string.transcription_failed, getString(LessonProblem.UNREADABLE_FILE.text)), Snackbar.LENGTH_LONG).setAnchorView(startStopButton).show()
            }
        }
        progressDialog.setButton(android.content.DialogInterface.BUTTON_NEGATIVE, getString(R.string.cancel)) { _, _ -> syncJob.cancel() }
        progressDialog.show()
    }

    /**
     * @param pickerItem Exercise to describe. Type: ExercisePickerItem
     * @return Secondary line such as "Beginner · 60 BPM · 8 notes · Best 85%". Type: String
     */
    private fun describeExercise(pickerItem: ExercisePickerItem): String {
        val detailParts = mutableListOf(
            getString(labelResourceFor(pickerItem.difficultyLevel)),
            getString(R.string.practice_exercise_tempo, pickerItem.exercise.tempoBpm),
            resources.getQuantityString(
                R.plurals.practice_exercise_notes, pickerItem.exercise.noteCount, pickerItem.exercise.noteCount
            )
        )
        pickerItem.bestScorePercent?.let { detailParts += getString(R.string.practice_exercise_best, it) }
        pickerItem.progressText(resources)?.let { detailParts += it }
        return detailParts.joinToString(DETAIL_SEPARATOR)
    }

    /**
     * Shows the exercise's first note and the tab before anything is played,
     * so the player can read ahead instead of facing an empty screen.
     *
     * @param exercise Exercise to preview. Type: Exercise
     * @return Unit
     */
    private fun showPreview(exercise: Exercise) {
        val start = buildWaitSession(exercise).currentProgress()
        renderProgress(exercise, start)
        showFingersLegend()
        tabStaffView.onStudied = { noteIndex -> showStudied(exercise, start, noteIndex) }
        val isFromMemory = showpieceAttempt?.step?.hidesTab == true
        val invitation = when {
            canHearPlucks() -> if (isFromMemory) R.string.show_feedback_from_memory_pluck else R.string.show_feedback_pluck
            isFromMemory -> R.string.show_feedback_from_memory
            else -> R.string.practice_feedback_ready
        }
        feedbackTextView.text = LatinNoteNames.inText(this, getString(invitation))
        feedbackTextView.setTextColor(colorFor(com.google.android.material.R.attr.colorOnSurfaceVariant))
    }

    /** Says what the small numbers under the tab are, while there are any. */
    private fun showFingersLegend() {
        findViewById<View>(R.id.practiceFingersTextView).isVisible = tabStaffView.hasFingers && showpieceAttempt?.step?.hidesTab != true
    }

    /**
     * @return Unit
     */
    private fun onPracticeModeChanged() {
        stopHearing()
        speedToggleGroup.isVisible = isTempoModeSelected() && !isShowpiece()
        modeHelpTextView.setText(
            if (isTempoModeSelected()) R.string.practice_mode_tempo_help else R.string.practice_mode_wait_help
        )
        selectedExercise?.let { exercise ->
            stopPractice()
            showPreview(exercise)
        }
    }

    /**
     * Writes on each speed how fast it is for this lesson.
     *
     * @param lesson Lesson at its own tempo. Type: Exercise
     * @return Unit
     */
    private fun showSpeeds(lesson: Exercise) = SPEED_BUTTONS.forEach { (speed, buttonId) ->
        val nameResource = when (speed) {
            PracticeSpeed.SLOW -> R.string.practice_speed_slow
            PracticeSpeed.MEDIUM -> R.string.practice_speed_medium
            PracticeSpeed.FULL -> R.string.practice_speed_full
        }
        val tempoBpm = speed.tempoFor(lesson.tempoBpm)
        val speedButton = findViewById<MaterialButton>(buttonId)
        speedButton.text = listOf(getString(nameResource), tempoBpm.toString()).joinToString(DETAIL_SEPARATOR)
        speedButton.contentDescription = listOf(getString(nameResource), getString(R.string.practice_exercise_tempo, tempoBpm)).joinToString()
    }

    /**
     * @param speed Speed to play at in tempo mode. Type: PracticeSpeed
     * @return Unit
     */
    private fun selectSpeed(speed: PracticeSpeed) = speedToggleGroup.check(SPEED_BUTTONS.getValue(speed))

    /**
     * Only tempo mode has a speed, and a riff learned step by step sets its own.
     *
     * @return The speed to play at. Type: PracticeSpeed
     */
    private fun currentSpeed(): PracticeSpeed =
        if (!isTempoModeSelected() || isShowpiece()) PracticeSpeed.FULL
        else SPEED_BUTTONS.entries.first { it.value == speedToggleGroup.checkedButtonId }.key

    /**
     * @return True if tempo mode is selected. Type: Boolean
     */
    private fun isTempoModeSelected(): Boolean = practiceModeToggleGroup.checkedButtonId == R.id.practiceTempoModeButton

    /**
     * @return Unit
     */
    private fun showExercisePicker() {
        val pickerSheet = BottomSheetDialog(this)
        val sheetView = layoutInflater.inflate(R.layout.bottom_sheet_exercise_picker, rootView, false)
        sheetView.findViewById<RecyclerView>(R.id.exercisePickerRecyclerView).apply {
            layoutManager = LinearLayoutManager(this@PracticeActivity)
            adapter = ExercisePickerAdapter(
                pickerItems = exercisePickerItems,
                describeExercise = ::describeExercise,
                onExerciseChosen = { pickerItem ->
                    selectExercise(pickerItem)
                    pickerSheet.dismiss()
                },
                onDeleteClicked = { pickerItem ->
                    pickerSheet.dismiss()
                    confirmDeleteSong(pickerItem.exercise)
                }
            )
        }
        pickerSheet.setContentView(sheetView)
        pickerSheet.show()
    }

    /**
     * Asks before removing an imported song; its practice history is kept.
     *
     * @param song Imported song to delete. Type: Exercise
     * @return Unit
     */
    private fun confirmDeleteSong(song: Exercise) {
        MaterialAlertDialogBuilder(this)
            .setIcon(R.drawable.ic_delete)
            .setTitle(R.string.delete_song_title)
            .setMessage(getString(R.string.delete_song_message, ShownNames.of(resources, song.title)))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                appContainer.importedExercisesRepository.delete(song.title)
                (song.mediaSource as? LessonMediaSource.StoredAudio)?.let { storedAudio ->
                    LessonAudioStore(appContainer.appStorageDirectoryProvider).delete(storedAudio.fileName)
                }
                if (selectedExercise?.title == song.title) selectedExercise = null
                refreshExercises(preferredTitle = null)
            }
            .show()
    }

    /**
     * Start when idle, stop (back to the preview) while running.
     *
     * @return Unit
     */
    private fun onStartStopClicked() {
        stopHearing()
        if (goToResult() && trickyDrill == null && barLoop == null) return
        when {
            trickyDrill != null -> {
                leaveTrickyBit()
                listenForPluck()
            }
            barLoop != null -> leaveLoop()
            practiceProgressJob != null -> selectedExercise?.let { exercise ->
                stopPractice()
                showPreview(exercise)
                listenForPluck()
            }
            appContainer.microphonePermissionManager.needsPermissionRequest() ->
                requestMicrophonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            else -> startPractice()
        }
    }

    /**
     * Shows a note the player slid to, without a verdict on those before it.
     *
     * @param exercise The lesson. Type: Exercise
     * @param start Its progress before playing. Type: PracticeProgress
     * @param noteIndex Note at the line. Type: Int
     * @return Unit
     */
    private fun showStudied(exercise: Exercise, start: PracticeProgress, noteIndex: Int) {
        val studied = start.copy(currentNoteIndex = noteIndex, playheadPosition = noteIndex.toDouble())
        val statuses = List(exercise.noteCount) { if (it == noteIndex) TabNoteStatus.CURRENT else TabNoteStatus.UPCOMING }
        tabStaffView.render(exercise, practiceDisplayFormatter.format(exercise, studied).copy(noteStatuses = statuses))
        noteProgressTextView.text = getString(R.string.practice_note_progress, noteIndex + 1, exercise.noteCount)
        progressIndicator.setProgressCompat(noteIndex, false)
        shownProgress = exercise to studied
        renderCurrentNote()
    }

    /**
     * Starts a run at the selected exercise, in the selected mode and speed.
     *
     * @param isByPluck True if the open E that started it is still ringing. Type: Boolean
     * @return Unit
     */
    private fun startPractice(isByPluck: Boolean = false) {
        if (selectedExercise?.notes?.all { it.isDead } == true) {
            Toast.makeText(this, R.string.practice_only_dead_notes, Toast.LENGTH_LONG).show()
            return
        }
        startRun(
            exercise = selectedExercise?.let(currentSpeed()::applyTo) ?: return,
            practiceMode = if (isTempoModeSelected()) PracticeMode.TEMPO else PracticeMode.WAIT,
            countInBeats = if (isShowpiece()) RIFF_COUNT_IN_BEATS else TempoModePracticeSession.DEFAULT_COUNT_IN_BEATS,
            isByPluck = isByPluck
        )
    }

    /**
     * Builds a fresh session and starts listening; in tempo mode it also
     * starts the count-in metronome.
     *
     * @param exercise What to play, at its speed. Type: Exercise
     * @param practiceMode Whether it waits for each note. Type: PracticeMode
     * @param countInBeats Beats counted before it in tempo mode. Type: Int
     * @param isByPluck True if the open E that started it is still ringing. Type: Boolean
     * @return Unit
     */
    private fun startRun(exercise: Exercise, practiceMode: PracticeMode, countInBeats: Int, isByPluck: Boolean) {
        stopPractice()
        stopListeningForPluck()
        tabStaffView.onStudied = null
        lastHitCount = 0
        val hitConfirmer = if (practiceMode == PracticeMode.TEMPO) HitConfirmer(TEMPO_MODE_REQUIRED_MATCHES) else HitConfirmer()
        val run = if (practiceMode == PracticeMode.TEMPO) startTempoSession(exercise, hitConfirmer, countInBeats) else buildWaitSession(exercise, hitConfirmer)
        val practiceSession = if (isByPluck) PluckStartedSession.guard(run, hitConfirmer) else run
        showRunning()
        renderProgress(exercise, practiceSession.currentProgress())

        practiceProgressJob = practiceController.progressStream(practiceSession)
            // Listening is heavy work, which would hold up the clicks and the tab
            .flowOn(Dispatchers.Default)
            .transformWhile { progress ->
                emit(progress)
                !progress.isComplete
            }
            .onEach { progress ->
                onProgress(exercise, progress)
                if (progress.isComplete) onRunEnded(exercise, practiceMode, progress)
            }
            .launchIn(lifecycleScope)
    }

    /**
     * Leaves the tab still for a moment, so the last note is seen right or
     * wrong before the result covers it.
     *
     * @param exercise What was played. Type: Exercise
     * @param practiceMode Whether it waited for each note. Type: PracticeMode
     * @param progress How it ended. Type: PracticeProgress
     * @return Unit
     */
    @VisibleForTesting
    internal fun onRunEnded(exercise: Exercise, practiceMode: PracticeMode, progress: PracticeProgress) {
        metronomeJob?.cancel()
        tabStaffView.playheadPositionProvider = null
        endedRun = {
            when {
                trickyDrill != null -> onPassCompleted(progress)
                barLoop != null -> onLoopCompleted(progress)
                else -> onPracticeCompleted(exercise, practiceMode, progress)
            }
        }
        practiceProgressJob = lifecycleScope.launch {
            delay(LAST_NOTE_SHOWN_MILLIS)
            goToResult()
        }
    }

    /**
     * Goes on from a run that has ended, at most once.
     *
     * @return Whether there was one. Type: Boolean
     */
    private fun goToResult(): Boolean {
        val goOn = endedRun ?: return false
        endedRun = null
        goOn()
        return true
    }

    /**
     * @param exercise Exercise to practice. Type: Exercise
     * @param hitConfirmer Decides when a note has been played. Type: HitConfirmer
     * @return A wait-mode session for it. Type: PracticeSession
     */
    private fun buildWaitSession(exercise: Exercise, hitConfirmer: HitConfirmer = HitConfirmer()): PracticeSession {
        tabStaffView.playheadPositionProvider = null
        return WaitModePracticeSession(exercise, NoteMatcher(), hitConfirmer)
    }

    /**
     * Starts the clock, metronome and smooth scrolling for tempo mode.
     *
     * @param exercise Exercise to practice. Type: Exercise
     * @param hitConfirmer Decides when a note has been played. Type: HitConfirmer
     * @param countInBeats Beats counted before the first note. Type: Int
     * @return A started tempo-mode session for it. Type: PracticeSession
     */
    private fun startTempoSession(exercise: Exercise, hitConfirmer: HitConfirmer, countInBeats: Int): PracticeSession {
        clickRoute = OutputRoute.current(this)
        val tempoSession = TempoModePracticeSession(
            exercise = exercise,
            noteMatcher = NoteMatcher(),
            hitConfirmer = hitConfirmer,
            countInBeats = countInBeats,
            latencyMillis = TempoModePracticeSession.DETECTION_LATENCY_MILLIS + (clickDelayStore.load(clickRoute) ?: ClickDelay.STARTING_MILLIS)
        )
        val beatClock = tempoSession.start(monotonicClock.currentTimeMillis())
        val clickPlayer = metronomeClickPlayer ?: ToneGeneratorClickPlayer().also { metronomeClickPlayer = it }
        val clicks = BarClicks.of(exercise)
        val metronome = Metronome(clickPlayer, monotonicClock, clicks.barBeats, clicks.everyBeats, countInBeats + clicks.firstBarBeat)
        val lessonTimeline = LessonTimeline(exercise)
        metronomeJob = lifecycleScope.launch {
            metronome.play(beatClock, beatCount = tempoSession.countInBeats + ceil(lessonTimeline.totalBeats).toInt())
        }
        tabStaffView.playheadPositionProvider = {
            // Until shortly before the first note the tab stands still, so the start can be read during the count.
            lessonTimeline.notePositionAtBeat(beatClock.beatPositionAt(monotonicClock.currentTimeMillis()) - tempoSession.countInBeats)
                .coerceAtLeast(-BEATS_SCROLLED_BEFORE_START)
        }
        return tempoSession
    }

    /**
     * Plays the lesson on a synthesized bass, following along on the tab,
     * or stops it if it is already playing.
     *
     * @return Unit
     */
    // Modelled in docs/tla/HearLesson.tla; change both together.
    private fun onHearClicked() {
        val exercise = selectedExercise?.let(currentSpeed()::applyTo) ?: return
        if (hearingJob != null) {
            stopHearing()
            showPreview(exercise)
            listenForPluck()
            return
        }
        if (practiceProgressJob != null) {
            stopPractice()
            showPreview(exercise)
        }
        stopListeningForPluck()
        tabStaffView.onStudied = null
        val hearButton = findViewById<MaterialButton>(R.id.practiceHearButton)
        hearButton.setText(R.string.hear_lesson_stop)
        hearButton.setIconResource(R.drawable.ic_stop)
        val previewProgress = buildWaitSession(exercise).currentProgress()
        feedbackTextView.setText(R.string.practice_feedback_hearing)
        hearingJob = lifecycleScope.launch {
            lessonSynthPlayer.play(exercise, fromNoteIndex = 0) { noteIndex ->
                renderProgress(exercise, previewProgress.copy(currentNoteIndex = noteIndex, playheadPosition = noteIndex.toDouble()))
                feedbackTextView.setText(R.string.practice_feedback_hearing)
            }
            // Only a lesson heard to its end gets here; whoever stops one tidies up at once.
            stopHearing()
            showPreview(exercise)
            listenForPluck()
        }
    }

    /** @return Whether a riff's run can be started from the bass. Type: Boolean */
    private fun canHearPlucks(): Boolean = isShowpiece() && !appContainer.microphonePermissionManager.needsPermissionRequest()

    /**
     * Lets the player start a riff's run without letting go of the bass.
     *
     * @return Unit
     */
    private fun listenForPluck() {
        val isBusy = pluckJob != null || practiceProgressJob != null || hearingJob != null || trickyDrill != null
        if (!isInFront || isFinishing || isBusy || !canStartByPluck || !canHearPlucks()) return
        pluckJob = lifecycleScope.launch {
            OpenEPluck.stream().collect(::onPluck)
        }
    }

    /** @return Unit */
    private fun stopListeningForPluck() {
        pluckJob?.cancel()
        pluckJob = null
    }

    /**
     * @param pluck What was heard while waiting for the open E. Type: TuneUp
     * @return Unit
     */
    @VisibleForTesting
    internal fun onPluck(pluck: TuneUp) {
        if (!canStartByPluck || practiceProgressJob != null || trickyDrill != null) return
        when (pluck) {
            TuneUp.Ready -> {
                val offered = offeredDrill
                val nextPart = offeredPart
                openSummary?.dismiss()
                when {
                    nextPart != null -> goOnWith(nextPart)
                    offered != null -> startTrickyBit(offered, isByPluck = true)
                    else -> startPractice(isByPluck = true)
                }
            }
            is TuneUp.OutOfTune -> {
                val shownTextView = openSummary?.findViewById<TextView>(R.id.practiceSummaryPluckTextView) ?: feedbackTextView
                shownTextView.text = LatinNoteNames.inText(this, getString(if (pluck.isLow) R.string.jam_start_low else R.string.jam_start_high))
            }
            TuneUp.OtherString, TuneUp.Waiting -> Unit
        }
    }

    /**
     * @return Unit
     */
    private fun stopHearing() {
        hearingJob?.cancel()
        hearingJob = null
        val hearButton = findViewById<MaterialButton>(R.id.practiceHearButton)
        hearButton.setText(R.string.hear_lesson)
        hearButton.setIconResource(R.drawable.ic_hear)
    }

    /**
     * Practises the hard part of a run by itself; the tab is there to help
     * even when the riff is played from memory.
     *
     * @param drill The practice, not started yet. Type: TrickyDrill
     * @param isByPluck True if the open E that started it is still ringing. Type: Boolean
     * @return Unit
     */
    private fun startTrickyBit(drill: TrickyDrill, isByPluck: Boolean = false) {
        offeredDrill = null
        trickyDrill = drill
        findViewById<View>(R.id.practiceTabCard).isVisible = true
        startPass(drill, isByPluck)
    }

    /**
     * @param drill The practice so far. Type: TrickyDrill
     * @param isByPluck True if the open E that started it is still ringing. Type: Boolean
     * @return Unit
     */
    private fun startPass(drill: TrickyDrill, isByPluck: Boolean = false) {
        showDrill(drill)
        startRun(drill.lesson, drill.practiceMode, TempoModePracticeSession.DEFAULT_COUNT_IN_BEATS, isByPluck)
    }

    /**
     * Counts a pass, then goes on by itself after a breath, or ends. Passes
     * are not recorded: only the whole piece counts as playing it.
     *
     * @param progress How the pass went. Type: PracticeProgress
     * @return Unit
     */
    @VisibleForTesting
    internal fun onPassCompleted(progress: PracticeProgress) {
        val before = trickyDrill ?: return
        val isSteady = !before.hasFoundNotes || TimingSummary.of(progress.hitOffsetsMillis.values)?.isSteadyAt(before.lesson.tempoBpm) ?: true
        val drill = before.afterPass(progress.missCount, isSteady)
        if (drill.ending != null) {
            leaveTrickyBit()
            showTrickyEnding(drill)
            return
        }
        stopPractice()
        trickyDrill = drill
        showRunning()
        showDrill(drill)
        renderProgress(drill.lesson, buildWaitSession(drill.lesson).currentProgress())
        feedbackTextView.setText(
            when {
                !before.hasFoundNotes -> R.string.tricky_in_time
                drill.lesson.tempoBpm > before.lesson.tempoBpm -> R.string.tricky_faster
                drill.cleanPasses > before.cleanPasses -> R.string.tricky_same_speed
                !isSteady && before.hasRightNotes(progress.missCount) -> R.string.tricky_uneven
                else -> R.string.tricky_again
            }
        )
        nextPassJob = lifecycleScope.launch {
            delay(PAUSE_BETWEEN_PASSES_MILLIS)
            nextPassJob = null
            startPass(drill)
        }
    }

    /**
     * Puts the whole piece back on the screen, if a part of it was being practised.
     *
     * @return Unit
     */
    private fun leaveTrickyBit() {
        if (trickyDrill == null) return
        stopPractice()
        trickyDrill = null
        refreshExercises(preferredTitle = selectedExercise?.title)
    }

    /**
     * @param drill The practice so far. Type: TrickyDrill
     * @return Unit
     */
    private fun showDrill(drill: TrickyDrill) {
        val needed = TrickyDrill.CLEAN_PASSES_NEEDED
        val passes = DONE_MARK.repeat(drill.cleanPasses) + TO_DO_MARK.repeat(needed - drill.cleanPasses)
        val speed = if (drill.hasFoundNotes) getString(R.string.practice_exercise_tempo, drill.lesson.tempoBpm) else getString(R.string.show_step_notes)
        exerciseDetailTextView.text = listOf(getString(R.string.tricky_name), passes, speed).joinToString(DETAIL_SEPARATOR)
        exerciseDetailTextView.contentDescription =
            listOf(getString(R.string.tricky_name), getString(R.string.tricky_passes_description, drill.cleanPasses, needed), speed).joinToString()
    }

    /**
     * Asks which bars go round and how fast.
     *
     * @param title The song on the screen, of which all bars can be chosen. Type: String
     * @return Unit
     */
    private fun askForLoop(title: String) {
        val song = exercisePickerItems.lastOrNull { it.exercise.title == title }?.exercise ?: return
        val tempoBpm = currentSpeed().tempoFor(song.tempoBpm)
        LoopDialog(this).show(song, tempoBpm, ::startLoop)
    }

    /**
     * @param loop Bars to play until stopped. Type: BarLoop
     * @return Unit
     */
    private fun startLoop(loop: BarLoop) {
        stopHearing()
        leaveTrickyBit()
        if (appContainer.microphonePermissionManager.needsPermissionRequest()) {
            requestMicrophonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        barLoop = loop
        startRun(loop.lesson, PracticeMode.TEMPO, TempoModePracticeSession.DEFAULT_COUNT_IN_BEATS, isByPluck = false)
        exerciseDetailTextView.text = listOf(
            getString(R.string.loop_name),
            getString(if (loop.countsBars) R.string.loop_bars else R.string.loop_notes, loop.first, loop.last),
            getString(R.string.practice_exercise_tempo, loop.lesson.tempoBpm)
        ).joinToString(DETAIL_SEPARATOR)
        exerciseDetailTextView.contentDescription = null
    }

    /**
     * Says how it went and goes on after a breath. A loop is not recorded:
     * only the whole piece counts as playing it.
     *
     * @param progress How the rounds went. Type: PracticeProgress
     * @return Unit
     */
    @VisibleForTesting
    internal fun onLoopCompleted(progress: PracticeProgress) {
        val loop = barLoop ?: return
        stopPractice()
        showRunning()
        val missed = progress.missedNoteIndices.size
        feedbackTextView.text = if (missed == 0) getString(R.string.loop_clean) else getString(R.string.loop_missed, missed, progress.noteCount)
        nextPassJob = lifecycleScope.launch {
            delay(PAUSE_BETWEEN_PASSES_MILLIS)
            nextPassJob = null
            startLoop(loop)
        }
    }

    /**
     * Puts the whole song back on the screen, if a few bars of it were going round.
     *
     * @return Unit
     */
    private fun leaveLoop() {
        if (barLoop == null) return
        stopPractice()
        barLoop = null
        refreshExercises(preferredTitle = selectedExercise?.title)
    }

    /**
     * @param drill The practice that has ended. Type: TrickyDrill
     * @return Unit
     */
    private fun showTrickyEnding(drill: TrickyDrill) {
        val endingSheet = BottomSheetDialog(this)
        val sheetView = layoutInflater.inflate(R.layout.bottom_sheet_practice_summary, rootView, false)
        chime(Chime.RIGHT)
        TrickySummary.bindEnding(sheetView, drill, isShowpiece()) {
            endingSheet.dismiss()
            startPractice()
        }
        showSummarySheet(endingSheet, sheetView)
    }

    /**
     * Shows that something is being played: the way to stop it, and none of the choices made before.
     *
     * @return Unit
     */
    private fun showRunning() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        findViewById<View>(R.id.practiceSetupGroup).isVisible = false
        startStopButton.setText(R.string.practice_stop)
        startStopButton.setIconResource(R.drawable.ic_stop)
    }

    /**
     * @return Unit
     */
    private fun stopPractice() {
        countPlayed(uncountedHits)
        uncountedHits = 0
        nextPassJob?.cancel()
        nextPassJob = null
        practiceProgressJob?.cancel()
        practiceProgressJob = null
        metronomeJob?.cancel()
        metronomeJob = null
        tabStaffView.playheadPositionProvider = null
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        findViewById<View>(R.id.practiceSetupGroup).isVisible = true
        startStopButton.setText(R.string.practice_start)
        startStopButton.setIconResource(R.drawable.ic_play)
    }

    /**
     * @param exercise Exercise being practiced. Type: Exercise
     * @param progress What the player has done so far in this run. Type: PracticeProgress
     * @return Unit
     */
    @VisibleForTesting
    internal fun onProgress(exercise: Exercise, progress: PracticeProgress) {
        uncountedHits += maxOf(0, progress.hitCount - lastHitCount)
        lastHitCount = progress.hitCount
        renderProgress(exercise, progress)
    }

    /**
     * @param exercise Exercise being practiced. Type: Exercise
     * @param progress Latest progress through it. Type: PracticeProgress
     * @return Unit
     */
    private fun renderProgress(exercise: Exercise, progress: PracticeProgress) {
        val displayState = practiceDisplayFormatter.format(exercise, progress)
        tabStaffView.render(exercise, displayState)
        noteProgressTextView.text = getString(R.string.practice_note_progress, displayState.currentNoteNumber, displayState.noteCount)
        progressIndicator.max = displayState.noteCount
        progressIndicator.setProgressCompat(progress.currentNoteIndex, true)

        shownProgress = exercise to progress
        renderCurrentNote()

        val isCountingIn = progress.beatsUntilStart > 0 && !progress.isComplete
        feedbackTextView.text =
            if (isCountingIn) getString(R.string.practice_feedback_count_in, progress.beatsUntilStart) else getString(feedbackTextFor(displayState.feedback))
        feedbackTextView.setTextColor(colorFor(feedbackColorAttributeFor(displayState.feedback)))
        renderTiming(displayState.latestHitTiming)
    }

    /**
     * Names the note to play now. While reading the staff its place on the
     * neck is the answer, so it is shown only when asked for.
     *
     * @return Unit
     */
    private fun renderCurrentNote() {
        val (exercise, progress) = shownProgress ?: return
        val isFromMemory = showpieceAttempt?.step?.hidesTab == true && trickyDrill == null && !progress.isComplete
        val note = exercise.notes.getOrNull(progress.currentNoteIndex).takeUnless { progress.isComplete || isFromMemory }
        val place = if (isFromMemory && isRunning(progress)) placeIn(exercise, progress) else null
        val isHidden = note != null && tabStaffView.showsStaff && revealedNoteIndex != progress.currentNoteIndex
        if (noteHeads?.first !== exercise) noteHeads = exercise to StaffScore(exercise).heads
        val names = noteHeads?.second?.getOrNull(progress.currentNoteIndex).orEmpty().map { it.name }
        currentNoteTextView.text = when {
            isHidden -> getString(R.string.notation_where)
            note != null -> noteNameText.of(names)
            place != null -> getString(R.string.memorize_phrase, place.phrase, place.phraseCount)
            isFromMemory -> LatinNoteNames.inText(this, ShowpieceTexts.startOf(resources, exercise))
            else -> getString(R.string.summary_score, practiceDisplayFormatter.format(exercise, progress).scorePercent ?: 0)
        }
        currentNoteTextView.contentDescription = note?.takeUnless { isHidden }?.let {
            getString(R.string.note_in_words, noteNameText.inWords(names), LatinNoteNames.inText(this, NotePlaceTexts.descriptionOf(resources, it, exercise.tuning)))
        }
        currentNoteTextView.isClickable = isHidden
        val hasChords = exercise.notes.any { it.isChord }
        if (chordNames?.first !== exercise) chordNames = exercise to ChordNames(exercise)
        val chordName = note?.let { chordNames?.second?.of(progress.currentNoteIndex) }
        chordNameTextView.visibility = if (chordName != null) View.VISIBLE else if (hasChords) View.INVISIBLE else View.GONE
        chordNameTextView.text = chordName?.let(noteNameText::ofChord)
        // A chord takes two lines; the tab below must not jump between a note and a chord
        pluckTextView.minLines = if (hasChords) 2 else 1
        pluckTextView.isInvisible = (note == null || isHidden) && place?.nextStart == null
        place?.nextStart?.let { pluckTextView.text = LatinNoteNames.inText(this, ShowpieceTexts.nextStartOf(resources, exercise, it)) }
        if (note != null && !isHidden) pluckTextView.text = LatinNoteNames.inText(this, NotePlaceTexts.howToPlay(resources, exercise, progress.currentNoteIndex))
        if (revealedNoteIndex != progress.currentNoteIndex) revealedNoteIndex = null
    }

    /**
     * @param progress A run, or the preview before one. Type: PracticeProgress
     * @return Whether the song is under way. Type: Boolean
     */
    private fun isRunning(progress: PracticeProgress): Boolean = practiceProgressJob != null || progress.hitCount + progress.missCount > 0

    /**
     * @param exercise What is played without the tab. Type: Exercise
     * @param progress How far it is. Type: PracticeProgress
     * @return Where the song is, to join in again after getting lost. Type: SongPlace.Place?
     */
    private fun placeIn(exercise: Exercise, progress: PracticeProgress): SongPlace.Place? {
        if (songPlace?.first !== exercise) songPlace = exercise to SongPlace(exercise)
        return songPlace?.second?.at(progress.playheadPosition)
    }

    /**
     * Says how far from the beat the latest note was played, in tempo mode.
     *
     * @param hitTiming Timing of the latest hit, or null before any. Type: HitTiming?
     * @return Unit
     */
    private fun renderTiming(hitTiming: HitTiming?) {
        timingTextView.isVisible = hitTiming != null
        if (hitTiming == null) return
        val offsetMillis = abs(hitTiming.roundedOffsetMillis).toInt()
        timingTextView.text = when (hitTiming.judgement) {
            TimingJudgement.ON_TIME -> getString(R.string.practice_timing_on_time)
            TimingJudgement.EARLY -> getString(R.string.practice_timing_early, offsetMillis)
            TimingJudgement.LATE -> getString(R.string.practice_timing_late, offsetMillis)
        }
        val colorAttribute = if (hitTiming.judgement == TimingJudgement.ON_TIME) com.google.android.material.R.attr.colorSecondary
        else com.google.android.material.R.attr.colorTertiary
        timingTextView.setTextColor(colorFor(colorAttribute))
    }

    /**
     * Stores the run and shows the summary sheet.
     *
     * @param exercise Exercise that was completed. Type: Exercise
     * @param practiceMode Mode it was played in. Type: PracticeMode
     * @param progress Final progress. Type: PracticeProgress
     * @return Unit
     */
    @VisibleForTesting
    internal fun onPracticeCompleted(exercise: Exercise, practiceMode: PracticeMode, progress: PracticeProgress) {
        // The finished run itself makes the day count
        uncountedHits = 0
        stopPractice()
        val dayBefore = appContainer.dailySet()
        val earlierResults = appContainer.practiceResultsRepository.listResults()
        val attempt = showpieceAttempt
        val speed = currentSpeed()
        val wholeLesson = exercisePickerItems.lastOrNull { it.exercise.title == exercise.title }?.exercise
        val isWholeLessonAtTempo = wholeLesson?.noteCount == exercise.noteCount && wholeLesson.tempoBpm == exercise.tempoBpm
        // A part or a slow run counts as practice, but not towards mastering the lesson.
        val isPart = partIndex != null || (attempt != null && !isWholeLessonAtTempo)
        val resultTitle = if (isPart) exercise.title + PracticeResult.PART_SUFFIX else speed.resultTitle(exercise.title)
        val timingSummary = if (practiceMode == PracticeMode.TEMPO) TimingSummary.of(progress.hitOffsetsMillis.values) else null
        val finishedResult = PracticeResult(
            exerciseTitle = resultTitle,
            practiceMode = practiceMode,
            scorePercent = practiceDisplayFormatter.format(exercise, progress).scorePercent ?: 0,
            hitCount = progress.hitCount,
            missCount = progress.missCount,
            completedAtMillis = appContainer.clock.currentTimeMillis(),
            isSteady = timingSummary?.isSteadyAt(exercise.tempoBpm) ?: true,
            passesAlone = isExperienced
        )
        // Tempo mode reaches the end without the player too, which is not practice
        if (progress.hitCount > 0) appContainer.practiceResultsRepository.record(finishedResult)
        val practiceSummary = practiceSummaryBuilder.build(finishedResult, earlierResults, appContainer.allExercises(), exercise.title)
            .let { if (speed == PracticeSpeed.FULL) it else it.copy(isJustMastered = false) }
        refreshExercises(preferredTitle = exercise.title)
        if (practiceMode == PracticeMode.TEMPO) ClickDelay.after(timingSummary, clickDelayStore.load(clickRoute))?.let { clickDelayStore.save(clickRoute, it) }
        val trickyPassage = if (practiceMode == PracticeMode.TEMPO) TrickyPassage.of(exercise, progress.missedNoteIndices) else null
        if (partIndex != null) {
            showSummary(practiceSummary, timingSummary, appContainer.dailyStepSince(dayBefore), trickyPassage = trickyPassage)
            return
        }
        if (attempt == null) {
            val today = LocalDay.of(finishedResult.completedAtMillis)
            val verdict = LessonVerdict.of(
                finishedResult, speed,
                before = LessonPass.progressOf(exercise.title, earlierResults, today),
                after = LessonPass.progressOf(exercise.title, earlierResults + finishedResult, today),
                isExperienced = isExperienced
            )
            val isTooFast = verdict.nextSpeed != null && verdict.nextSpeed < speed
            showSummary(
                practiceSummary, timingSummary, appContainer.dailyStepSince(dayBefore), lessonVerdict = verdict,
                missedNoteIndices = progress.missedNoteIndices, trickyPassage = trickyPassage.takeUnless { isTooFast || verdict.movesOn }
            )
            return
        }
        val showpieceResult = attempt.finish(finishedResult.scorePercent, LocalDay.of(finishedResult.completedAtMillis), finishedResult.isSteady, LessonPass.hasRightNotes(finishedResult))
        appContainer.setlistRepository.save(appContainer.setlistRepository.load().update(showpieceResult.piece))
        refreshExercises(preferredTitle = exercise.title)
        val hasFailed = finishedResult.scorePercent < attempt.step.passPercent || showpieceResult.outcome == ShowpieceOutcome.MISSED_SOME
        val today = LocalDay.of(finishedResult.completedAtMillis)
        val runsToday = (earlierResults + finishedResult).filter { LocalDay.of(it.completedAtMillis) == today }
        val lostRun = LostRun.of(attempt.piece, wholeLesson != null && attempt.piece.knowsEverything(wholeLesson), runsToday)
        showSummary(
            practiceSummary, timingSummary, appContainer.dailyStepSince(dayBefore), showpieceResult,
            isMemorizedNext = wholeLesson != null && showpieceResult.piece.isMemorizedNext(wholeLesson),
            trickyPassage = trickyPassage.takeIf { hasFailed && lostRun == null }, lostRun = lostRun
        )
    }

    /**
     * @param practiceSummary What to celebrate and suggest. Type: PracticeSummary
     * @param timingSummary How well a tempo-mode run kept time, or null. Type: TimingSummary?
     * @param dailyStep What the run changed about the day. Type: DailyStep
     * @param showpieceResult What the run changed for a riff learned step by step, or null. Type: ShowpieceResult?
     * @param lessonVerdict What the run was worth for a lesson, or null. Type: LessonVerdict?
     * @param missedNoteIndices Notes missed in the run. Type: Set<Int>
     * @param trickyPassage Part to offer practising by itself, or null. Type: TrickyPassage?
     * @param isMemorizedNext Whether the riff's phrases come before playing it whole. Type: Boolean
     * @param lostRun What helps after a run without the tab that fell apart, or null. Type: LostRun?
     * @return Unit
     */
    private fun showSummary(
        practiceSummary: PracticeSummary,
        timingSummary: TimingSummary?,
        dailyStep: DailyStep,
        showpieceResult: ShowpieceResult? = null,
        lessonVerdict: LessonVerdict? = null,
        missedNoteIndices: Set<Int> = emptySet(),
        trickyPassage: TrickyPassage? = null,
        isMemorizedNext: Boolean = false,
        lostRun: LostRun? = null
    ) {
        val summarySheet = BottomSheetDialog(this)
        val sheetView = layoutInflater.inflate(R.layout.bottom_sheet_practice_summary, rootView, false)
        sheetView.findViewById<TextView>(R.id.practiceSummaryRatingTextView).setText(ratingTextFor(practiceSummary.rating))
        val icon = showpieceResult?.let { SummaryIcon.forRiff(it.outcome) } ?: SummaryIcon.forLesson(practiceSummary)
        sheetView.findViewById<ImageView>(R.id.practiceSummaryIconImageView).setImageResource(icon)
        SummaryIcon.chimeFor(icon)?.let(::chime)
        sheetView.findViewById<TextView>(R.id.practiceSummaryScoreTextView).text =
            getString(R.string.summary_score, practiceSummary.result.scorePercent)
        sheetView.findViewById<TextView>(R.id.practiceSummaryHitsTextView).text =
            getString(R.string.summary_hits_misses, practiceSummary.result.hitCount, practiceSummary.result.missCount)
        val timingTextView = sheetView.findViewById<TextView>(R.id.practiceSummaryTimingTextView)
        timingTextView.isVisible = timingSummary != null
        if (timingSummary != null) timingTextView.text = describeTiming(timingSummary, practiceSummary.result.isSteady)
        sheetView.findViewById<View>(R.id.practiceSummaryNewBestChip).isVisible = practiceSummary.isNewBest
        sheetView.findViewById<View>(R.id.practiceSummaryMasteredChip).isVisible = practiceSummary.isJustMastered

        val lesson = selectedExercise
        if (lessonVerdict != null && lesson != null) {
            val nextExercise = practiceSummary.nextExercise
            LessonSummary.bind(
                sheetView, lessonVerdict, lesson, missedNoteIndices, practiceSummary.isJustMastered,
                nextLesson = nextExercise?.let { ShownNames.of(resources, it.title) },
                isExperienced = isExperienced,
                actions = object : LessonSummary.Actions {
                    override fun playAgain() {
                        summarySheet.dismiss()
                        startPractice()
                    }

                    override fun changeSpeed(speed: PracticeSpeed) {
                        summarySheet.dismiss()
                        selectSpeed(speed)
                    }

                    override fun useMetronome() {
                        summarySheet.dismiss()
                        practiceModeToggleGroup.check(R.id.practiceTempoModeButton)
                    }

                    override fun openNext() {
                        summarySheet.dismiss()
                        if (nextExercise != null) refreshExercises(preferredTitle = nextExercise.title)
                    }
                }
            )
        }
        partIndex?.let { played ->
            val next = (played + 1).takeIf { it in songParts.indices }
            PartSummary.bind(
                sheetView, nameOfPart(next),
                onNext = {
                    summarySheet.dismiss()
                    choosePart(next)
                },
                onAgain = {
                    summarySheet.dismiss()
                    startPractice()
                }
            )
        }
        val offersMemorizing = showpieceResult?.run { ShowpieceSummary.leadsToMemorizing(this, isMemorizedNext) } == true &&
            dailyStep.partToOffer(selectedExercise?.title) == null && !dailyStep.isDayDone
        showpieceResult?.let {
            ShowpieceSummary.bind(
                sheetView, it,
                onNextStep = {
                    summarySheet.dismiss()
                    startPractice()
                },
                onRunAgain = {
                    summarySheet.dismiss()
                    startPractice()
                },
                onDone = {
                    summarySheet.dismiss()
                    finish()
                },
                onMemorize = {
                    summarySheet.dismiss()
                    startActivity(MemorizeActivity.intentFor(this, it.piece.title))
                }.takeIf { _ -> offersMemorizing }
            )
        }
        val nextPart = dailyStep.partToOffer(selectedExercise?.title)
        DailySummary.bind(
            sheetView,
            line = DailyTexts.lineFor(resources, dailyStep, appContainer.gigRepository.load(), LocalDay.of(practiceSummary.result.completedAtMillis), appContainer.setlistRepository.load().ready.size),
            nextName = nextPart?.let { DailyTexts.nameOf(resources, dailyStep.after, it) },
            isDayDone = dailyStep.isDayDone,
            onNext = {
                summarySheet.dismiss()
                nextPart?.let { goOnWith(DailyTexts.intentFor(this, dailyStep.after, it)) }
            },
            onRunAgain = {
                summarySheet.dismiss()
                startPractice()
            },
            onDone = {
                summarySheet.dismiss()
                finish()
            }
        )
        // What was enough for today is not followed by more of the same.
        val offered = trickyPassage?.takeIf { nextPart == null && !dailyStep.isDayDone }?.let { TrickyDrill(it.lesson) }
        if (trickyPassage != null && offered != null) {
            TrickySummary.bindOffer(sheetView, trickyPassage, isShowpiece()) {
                summarySheet.dismiss()
                startTrickyBit(offered)
            }
        }
        canStartByPluck = showpieceResult?.outcome != ShowpieceOutcome.READY && !dailyStep.isDayDone
        var nextScreen = nextPart?.let { DailyTexts.intentFor(this, dailyStep.after, it) }
        if (lostRun != null) {
            val partAfter = dailyStep.after.next
            nextScreen = when (lostRun) {
                LostRun.MEMORIZE -> selectedExercise?.let { MemorizeActivity.intentFor(this, it.title) }
                LostRun.ENOUGH -> partAfter?.let { DailyTexts.intentFor(this, dailyStep.after, it) }
                LostRun.SLOWER -> null
            }
            // Plucking does what the main button says, never the whole song again by surprise
            canStartByPluck = lostRun == LostRun.SLOWER || nextScreen != null
            LostRunSummary.bind(
                sheetView, lostRun,
                nextName = partAfter?.let { DailyTexts.nameOf(resources, dailyStep.after, it) },
                onNext = {
                    summarySheet.dismiss()
                    nextScreen?.let(::goOnWith) ?: finish()
                },
                onRunAgain = {
                    summarySheet.dismiss()
                    startPractice()
                }
            )
        }
        showSummarySheet(summarySheet, sheetView, offered, nextScreen)
    }

    /**
     * Leaves for the next part of the day. The microphone is let go of
     * first, and the next screen waits for quiet before it takes a pluck,
     * so the string that brought the player there doesn't start it too.
     *
     * @param nextPart What opens it. Type: Intent
     * @return Unit
     */
    private fun goOnWith(nextPart: Intent) {
        stopListeningForPluck()
        startActivity(nextPart)
        finish()
    }

    /**
     * Shows an end-of-run card and listens for the open E, which does what the card offers first.
     *
     * @param summarySheet Sheet to show it in. Type: BottomSheetDialog
     * @param sheetView The card. Type: View
     * @param offered Tricky bit the card offers, or null. Type: TrickyDrill?
     * @param nextPart Opens the next part of the day, if offered. Type: Intent?
     * @return Unit
     */
    private fun showSummarySheet(summarySheet: BottomSheetDialog, sheetView: View, offered: TrickyDrill? = null, nextPart: Intent? = null) {
        sheetView.findViewById<TextView>(R.id.practiceSummaryPluckTextView).apply {
            isVisible = canStartByPluck && canHearPlucks()
            if (nextPart != null) setText(R.string.daily_pluck)
            LatinNoteNames.showIn(this)
        }
        summarySheet.setContentView(sheetView)
        summarySheet.behavior.skipCollapsed = true
        summarySheet.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        offeredDrill = offered
        offeredPart = nextPart
        summarySheet.setOnDismissListener {
            openSummary = null
            offeredDrill = null
            offeredPart = null
            canStartByPluck = true
            listenForPluck()
        }
        openSummary = summarySheet
        summarySheet.show()
        listenForPluck()
    }

    /**
     * @param practiceFeedback Feedback to describe. Type: PracticeFeedback
     * @return String resource describing it. Type: Int
     */
    private fun feedbackTextFor(practiceFeedback: PracticeFeedback): Int = when (practiceFeedback) {
        PracticeFeedback.LISTENING -> R.string.practice_feedback_listening
        PracticeFeedback.CORRECT -> R.string.practice_feedback_correct
        PracticeFeedback.WRONG_NOTE -> R.string.practice_feedback_wrong_note
        PracticeFeedback.COMPLETE -> R.string.practice_feedback_complete
    }

    /**
     * @param practiceFeedback Feedback to colour. Type: PracticeFeedback
     * @return Theme colour role for it. Type: Int
     */
    private fun feedbackColorAttributeFor(practiceFeedback: PracticeFeedback): Int = when (practiceFeedback) {
        PracticeFeedback.CORRECT, PracticeFeedback.COMPLETE -> com.google.android.material.R.attr.colorSecondary
        PracticeFeedback.WRONG_NOTE -> androidx.appcompat.R.attr.colorError
        PracticeFeedback.LISTENING -> com.google.android.material.R.attr.colorOnSurfaceVariant
    }

    /**
     * @param timingSummary How well a run kept time. Type: TimingSummary
     * @param isSteady Whether its notes came evenly. Type: Boolean
     * @return A line such as "On time 7 of 9 · usually 30 ms late · steady within ±20 ms". Type: String
     */
    private fun describeTiming(timingSummary: TimingSummary, isSteady: Boolean): String {
        val usualOffsetMillis = abs(timingSummary.usualOffsetMillis).toInt()
        val usual = when (timingSummary.tendency) {
            TimingJudgement.ON_TIME -> getString(if (isSteady) R.string.summary_timing_usual_on_time else R.string.summary_timing_usual_mixed)
            TimingJudgement.EARLY -> getString(R.string.summary_timing_usual_early, usualOffsetMillis)
            TimingJudgement.LATE -> getString(R.string.summary_timing_usual_late, usualOffsetMillis)
        }
        return getString(if (isSteady) R.string.summary_timing else R.string.summary_timing_uneven, timingSummary.onTimeCount, timingSummary.hitCount, usual, timingSummary.spreadMillis.toInt())
    }

    /**
     * @param performanceRating Verdict on a run. Type: PerformanceRating
     * @return String resource for its headline. Type: Int
     */
    private fun ratingTextFor(performanceRating: PerformanceRating): Int = when (performanceRating) {
        PerformanceRating.PERFECT -> R.string.summary_perfect
        PerformanceRating.GREAT -> R.string.summary_great
        PerformanceRating.GOOD -> R.string.summary_good
        PerformanceRating.KEEP_PRACTICING -> R.string.summary_keep_practicing
    }

    /**
     * @param colorAttribute Theme colour role. Type: Int
     * @return The resolved colour. Type: Int
     */
    private fun colorFor(colorAttribute: Int): Int = MaterialColors.getColor(rootView, colorAttribute)

    companion object {
        private const val EXTRA_EXERCISE_TITLE = "com.example.wavefret.practice.EXERCISE_TITLE"
        private const val EXTRA_IS_SHOWPIECE = "com.example.wavefret.practice.IS_SHOWPIECE"
        private val SPEED_BUTTONS = mapOf(
            PracticeSpeed.SLOW to R.id.practiceSlowSpeedButton,
            PracticeSpeed.MEDIUM to R.id.practiceMediumSpeedButton,
            PracticeSpeed.FULL to R.id.practiceFullSpeedButton
        )
        private const val DETAIL_SEPARATOR = " · "

        private const val TEMPO_MODE_REQUIRED_MATCHES = 1

        /** Two bars: time to get the hand in place after starting. */
        private const val RIFF_COUNT_IN_BEATS = 8
        private const val BEATS_SCROLLED_BEFORE_START = 2.0
        private const val PAUSE_BETWEEN_PASSES_MILLIS = 2_000L
        private const val LAST_NOTE_SHOWN_MILLIS = 1_000L
        private const val DONE_MARK = "●"
        private const val TO_DO_MARK = "○"
        private const val AUDIO_FILE_SUFFIX = ".audio"

        /**
         * @param context Context starting the screen. Type: Context
         * @param exerciseTitle Exercise to open with, or null for the recommended one. Type: String?
         * @return An intent that opens the practice screen. Type: Intent
         */
        fun intentFor(context: Context, exerciseTitle: String?): Intent {
            return Intent(context, PracticeActivity::class.java).putExtra(EXTRA_EXERCISE_TITLE, exerciseTitle)
        }

        /**
         * @param context Context starting the screen. Type: Context
         * @param title Riff to learn to play for people. Type: String
         * @return An intent that opens the riff's next step. Type: Intent
         */
        fun intentToShow(context: Context, title: String): Intent = intentFor(context, title).putExtra(EXTRA_IS_SHOWPIECE, true)
    }
}
