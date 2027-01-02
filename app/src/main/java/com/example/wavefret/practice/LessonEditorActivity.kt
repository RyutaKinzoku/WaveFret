package com.example.wavefret.practice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.annotation.IdRes
import androidx.annotation.StringRes
import androidx.annotation.VisibleForTesting
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.wavefret.AppContainer
import com.example.wavefret.R
import com.example.wavefret.common.music.LatinNoteNames
import com.example.wavefret.common.music.NoteNameText
import com.example.wavefret.common.ui.WaveFretActivity
import com.example.wavefret.common.ui.applySystemBarPadding
import com.example.wavefret.common.ui.messageOn
import com.example.wavefret.practice.chords.ChordNames
import com.example.wavefret.practice.playalong.PlayAlongActivity
import com.example.wavefret.practice.share.SharedSong
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Lets the player check and fix a lesson, typically one transcribed from
 * audio: rename it, set its tempo, preview it as tab, and tap any note to
 * change its string or fret, delete it, or add a note after it. Leaving
 * with unsaved edits asks first.
 *
 * Android framework glue — every edit goes through the tested
 * [LessonEditor] and rows through [LessonNoteFormatter] — verified on-device.
 */
class LessonEditorActivity : WaveFretActivity() {

    private lateinit var rootView: ViewGroup
    private lateinit var notesRecyclerView: RecyclerView
    private lateinit var headerView: View
    private lateinit var tabStaffView: TabStaffView
    private lateinit var titleEditText: TextInputEditText
    private lateinit var tempoEditText: TextInputEditText

    private val appContainer = AppContainer(this)
    private val lessonNoteFormatter = LessonNoteFormatter()
    private val practiceDisplayFormatter = PracticeDisplayFormatter()
    private lateinit var lessonWriter: LessonWriter
    private val lessonEditor get() = LessonEditor(lessonWriter.lesson)
    private var originalTitle: String? = null
    /** Note the next choice changes, or the one that sounds. Type: Int */
    @VisibleForTesting
    internal val selectedNoteIndex get() = lessonWriter.selectedIndex
    private var hasUnsavedChanges = false
    private var hearingJob: Job? = null

    /** What was selected before the lesson was heard, to go on writing there. */
    private var writerBeforeHearing: LessonWriter? = null
    private lateinit var hearButton: MaterialButton
    private lateinit var hearFromButton: View
    private val lessonSynthPlayer = LessonSynthPlayer()

    /**
     * @param savedInstanceState Previously saved state, or null on first creation. Type: Bundle?
     * @return Unit
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_lesson_editor)
        rootView = findViewById(R.id.lessonEditorRoot)
        notesRecyclerView = findViewById(R.id.lessonEditorNotesRecyclerView)

        val draftTabText = savedInstanceState?.getString(STATE_DRAFT_TAB_TEXT) ?: intent.getStringExtra(EXTRA_DRAFT_TAB_TEXT)
        lessonWriter = LessonWriter(appContainer.tabTextParser.parse(requireNotNull(draftTabText)))
        savedInstanceState?.getDouble(STATE_EMPTY_BAR_END)?.takeIf { it > 0.0 }?.let { lessonWriter = lessonWriter.fillingUpTo(it) }
        originalTitle = intent.getStringExtra(EXTRA_ORIGINAL_TITLE)
        hasUnsavedChanges = savedInstanceState?.getBoolean(STATE_HAS_UNSAVED_CHANGES) ?: (originalTitle == null)

        val topAppBar = findViewById<MaterialToolbar>(R.id.topAppBar)
        val isNewSong = intent.getBooleanExtra(EXTRA_IS_NEW_SONG, false)
        topAppBar.setTitle(if (isNewSong) R.string.write_song_title else R.string.lesson_editor_title)
        topAppBar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        topAppBar.applySystemBarPadding(applyTop = true, applyBottom = false)
        findViewById<View>(R.id.lessonEditorBottomBar).applySystemBarPadding(applyTop = false, applyBottom = true)
        findViewById<MaterialButton>(R.id.lessonEditorSaveButton).setOnClickListener { saveLesson() }

        // The layout manager must exist before inflating a child against the list.
        notesRecyclerView.layoutManager = LinearLayoutManager(this)
        headerView = LayoutInflater.from(this).inflate(R.layout.header_lesson_editor, notesRecyclerView, false)
        headerView.findViewById<View>(R.id.lessonEditorHelpTextView).isVisible = !isNewSong
        // A song written here already has its lengths
        for (id in listOf(R.id.lessonEditorTapRhythmButton, R.id.lessonEditorTapRhythmHelpTextView, R.id.lessonEditorRhythmTextView)) {
            headerView.findViewById<View>(id).isVisible = !isNewSong
        }
        // An imported lesson is opened to check them
        headerView.findViewById<View>(R.id.writeSettingsPanel).isVisible = !isNewSong
        val pinnedView = findViewById<View>(R.id.lessonEditorPinned)
        tabStaffView = pinnedView.findViewById(R.id.lessonEditorTabStaffView)
        hearButton = pinnedView.findViewById(R.id.lessonEditorHearButton)
        hearFromButton = pinnedView.findViewById(R.id.lessonEditorHearFromButton)
        titleEditText = headerView.findViewById(R.id.lessonEditorTitleEditText)
        tempoEditText = headerView.findViewById(R.id.lessonEditorTempoEditText)
        val notationButton = pinnedView.findViewById<MaterialButton>(R.id.lessonEditorNotationButton)
        // Without it the three buttons share one row
        notationButton.icon = null
        NotationPreference.bindSwitch(notationButton, tabStaffView, ::renderWritingPanel)
        tabStaffView.onPlaceTapped = { place -> write { it.tap(place) } }
        bindWritingPanel()
        hearButton.setOnClickListener { if (hearingJob == null) hearFrom(0) else stopHearing(goesBack = false) }
        hearFromButton.setOnClickListener { hearFrom(selectedNoteIndex) }
        if (resources.configuration.run { screenHeightDp / fontScale } < LEAST_HEIGHT_TO_PIN_DP) {
            // Pinned, it would leave no room for the rest
            (pinnedView.parent as ViewGroup).removeView(pinnedView)
            (headerView as ViewGroup).addView(pinnedView, 0)
        }
        headerView.findViewById<View>(R.id.lessonEditorTapRhythmButton).setOnClickListener { showTapRhythm() }
        titleEditText.setText(ShownNames.of(resources, lessonEditor.lesson.title))
        // Plain ASCII digits, so the value parses back with toIntOrNull() in every locale.
        tempoEditText.setText(String.format(Locale.ROOT, "%d", lessonEditor.lesson.tempoBpm))
        titleEditText.addTextChangedListener(markChangedWatcher())
        tempoEditText.addTextChangedListener(markChangedWatcher())

        notesRecyclerView.adapter = LessonNotesAdapter()
        renderLesson()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = confirmLeaving()
        })
    }

    /**
     * Stops playback when the screen is no longer visible.
     *
     * @return Unit
     */
    override fun onPause() {
        super.onPause()
        stopHearing()
    }

    /**
     * Plays the lesson on a synthesized bass, the selection following each
     * note as it sounds.
     *
     * @param noteIndex First note to play. Type: Int
     * @return Unit
     */
    // Modelled in docs/tla/HearLesson.tla; change both together.
    private fun hearFrom(noteIndex: Int) {
        stopHearing()
        writerBeforeHearing = lessonWriter
        hearButton.setText(R.string.hear_lesson_stop)
        hearButton.setIconResource(R.drawable.ic_stop)
        hearFromButton.isEnabled = false
        hearingJob = lifecycleScope.launch {
            val order = playedOrder()
            lessonSynthPlayer.play(order.lesson, order.firstPlayed(noteIndex)) { soundingIndex -> selectNote(order.writtenIndices[soundingIndex]) }
            // Only a lesson heard to its end gets here; whoever stops one tidies up at once.
            stopHearing()
        }
    }

    /** @return The lesson at the tempo written on the screen. Type: Exercise */
    @VisibleForTesting
    internal fun lessonToHear(): Exercise = lessonEditor.changeTempo(tempoToPlay()).lesson

    /** @return The same with its repeats written out, to be heard. Type: PlayedOrder */
    @VisibleForTesting
    internal fun playedOrder(): PlayedOrder = PlayedOrder(lessonToHear())

    /**
     * Lets the player tap the rhythm from the selected note on, then plays
     * the result back so they hear at once whether it is right.
     *
     * @return Unit
     */
    private fun showTapRhythm() {
        stopHearing()
        val fromNoteIndex = selectedNoteIndex
        TapRhythmSheet(this, lifecycleScope).show(lessonEditor.lesson, fromNoteIndex, onNote = ::selectNote) { tapped ->
            if (fromNoteIndex == 0) tempoEditText.setText(String.format(Locale.ROOT, "%d", tapped.tempoBpm))
            applyEdit(lessonEditor.applyTappedRhythm(fromNoteIndex, tapped.rhythm).changeTempo(tempoToPlay()))
            selectNote(fromNoteIndex)
            hearFrom(fromNoteIndex)
        }
    }

    /** @return The tempo written on the screen, or the lesson's if it is not usable. Type: Int */
    private fun tempoToPlay(): Int =
        tempoEditText.text?.toString()?.toIntOrNull()?.takeIf { it in TEMPO_RANGE_BPM } ?: lessonEditor.lesson.tempoBpm

    /**
     * Stops the sound, if there is one.
     *
     * @param goesBack Whether to select again what was selected before it, instead of staying at the note that sounded. Type: Boolean
     * @return Unit
     */
    private fun stopHearing(goesBack: Boolean = true) {
        hearingJob?.cancel() ?: return
        hearingJob = null
        hearButton.setText(R.string.hear_lesson_whole)
        hearButton.setIconResource(R.drawable.ic_hear)
        hearFromButton.isEnabled = true
        val soundingIndex = selectedNoteIndex
        writerBeforeHearing?.takeIf { goesBack }?.let { lessonWriter = it }
        renderLesson()
        for (index in setOf(soundingIndex, selectedNoteIndex)) notesRecyclerView.adapter?.notifyItemChanged(index + 1)
    }

    /**
     * @param noteIndex Note to highlight in the tab and the list. Type: Int
     * @return Unit
     */
    @VisibleForTesting
    internal fun selectNote(noteIndex: Int) {
        val previousSelectedIndex = selectedNoteIndex
        lessonWriter = lessonWriter.select(noteIndex)
        renderLesson()
        notesRecyclerView.adapter?.notifyItemChanged(previousSelectedIndex + 1)
        notesRecyclerView.adapter?.notifyItemChanged(noteIndex + 1)
    }

    /**
     * Keeps edits across rotation and process death.
     *
     * @param outState Bundle to save into. Type: Bundle
     * @return Unit
     */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_DRAFT_TAB_TEXT, TabTextWriter().write(lessonEditor.lesson))
        outState.putBoolean(STATE_HAS_UNSAVED_CHANGES, hasUnsavedChanges)
        lessonWriter.emptyBarEnd?.takeIf { lessonWriter.hasEmptyPart }?.let { outState.putDouble(STATE_EMPTY_BAR_END, it) }
    }

    /**
     * @return Unit
     */
    private fun renderLesson() {
        val lesson = lessonEditor.lesson
        val previewProgress = PracticeProgress(
            currentNoteIndex = selectedNoteIndex,
            noteCount = lesson.noteCount,
            hitCount = 0,
            missCount = 0,
            lastReading = PitchReading.SILENT
        )
        val previewState = practiceDisplayFormatter.format(lesson, previewProgress).copy(
            noteStatuses = List(lesson.noteCount) { index ->
                if (index == selectedNoteIndex) TabNoteStatus.CURRENT else TabNoteStatus.UPCOMING
            }
        )
        tabStaffView.render(lesson, previewState)
        tabStaffView.selectedRestSlot = lessonWriter.selectedRest?.let { lessonWriter.selectedSlot }
        val rhythm = lesson.rhythm
        headerView.findViewById<TextView>(R.id.lessonEditorRhythmTextView).setText(
            when {
                rhythm == null && lesson.noteOnsetsMillis != null -> R.string.lesson_editor_rhythm_recorded
                rhythm == null -> R.string.lesson_editor_rhythm_unknown
                rhythm.isGuess -> R.string.lesson_editor_rhythm_guessed
                else -> R.string.lesson_editor_rhythm_written
            }
        )
        headerView.findViewById<TextView>(R.id.lessonEditorNotesHeading).text =
            getString(R.string.lesson_editor_notes_heading, lesson.noteCount)
        // Nothing is chosen while listening, and the notes go by quickly
        if (hearingJob == null) renderWritingPanel()
    }

    /**
     * Fills the choices that never change: lengths, beats in a bar, and
     * what the buttons do.
     *
     * @return Unit
     */
    private fun bindWritingPanel() {
        addWritingChips(R.id.writeLengthChipGroup, NoteSymbol.choices.map { symbol -> nameOf(symbol) to symbol }) { writer, symbol ->
            writer.chooseSymbol(symbol)
        }
        addWritingChips(R.id.writeKeyChipGroup, KeyTexts.IN_ORDER.map { KeyTexts.nameOf(resources, it) to it }, LessonWriter::chooseKey)
        addWritingChips(R.id.writeBarChipGroup, METERS.map { getString(R.string.write_beats_per_bar, it.first, it.second) to it }) { writer, (beats, unit) ->
            writer.chooseMeter(beats, unit)
        }
        addWritingChips(R.id.writeFretChipGroup, WRITABLE_FRETS.map { String.format(Locale.getDefault(), "%d", it) to it }, LessonWriter::chooseFret)
        addWritingChips(
            R.id.writeSignChipGroup,
            listOf(StaffPitch.Accidental.FLAT, StaffPitch.Accidental.NATURAL, StaffPitch.Accidental.SHARP).map { it.symbol to it },
            LessonWriter::chooseAccidental
        )
        // Their labels follow the selected note
        addWritingChips(R.id.writeStringChipGroup, lessonWriter.lesson.tuning.strings.mapIndexed { index, string -> LatinNoteNames.inText(this, string.name) to index }, LessonWriter::chooseString)
        val signNames = listOf(R.string.write_flat, R.string.write_natural, R.string.write_sharp)
        headerView.findViewById<ChipGroup>(R.id.writeSignChipGroup).children.zip(signNames.asSequence()).forEach { (chip, name) ->
            chip.contentDescription = getString(name)
            (chip as Chip).setTextSize(TypedValue.COMPLEX_UNIT_SP, SIGN_TEXT_SIZE_SP)
        }
        headerView.findViewById<View>(R.id.writeAddNoteButton).setOnClickListener { write(LessonWriter::addNote) }
        headerView.findViewById<View>(R.id.writeRestButton).setOnClickListener { write(LessonWriter::addRest) }
        headerView.findViewById<View>(R.id.writeFirstRestButton).setOnClickListener { write(LessonWriter::addFirstRest) }
        headerView.findViewById<View>(R.id.writeFirstNoteButton).setOnClickListener { write(LessonWriter::addFirstNote) }
        headerView.findViewById<View>(R.id.writeTripletChip).setOnClickListener { write(LessonWriter::toggleTriplet) }
        headerView.findViewById<View>(R.id.writeBarBeforeButton).setOnClickListener { write(LessonWriter::addEmptyBarBefore) }
        headerView.findViewById<View>(R.id.writeBarAfterButton).setOnClickListener { write(LessonWriter::addEmptyBarAfter) }
        headerView.findViewById<View>(R.id.writeCopyBarButton).setOnClickListener {
            write(LessonWriter::copyBar)
            val lastBar = StaffScore(lessonWriter.lesson).pieces.flatten().mapNotNull { it.barNumber }.max()
            Toast.makeText(this, getString(R.string.write_bar_copied, lastBar), Toast.LENGTH_SHORT).show()
        }
        for ((id, arrival) in listOf(R.id.writeSlideChip to Arrival.SLIDE, R.id.writeHammerChip to Arrival.HAMMER)) {
            headerView.findViewById<View>(id).setOnClickListener { toggleArrival(arrival) }
        }
        headerView.findViewById<View>(R.id.writeMarksButton).setOnClickListener {
            stopHearing()
            MarksSheet(this).show(lessonEditor, selectedNoteIndex) { notation -> write { it.write(notation) } }
        }
        val settingsPanel = headerView.findViewById<View>(R.id.writeSettingsPanel)
        headerView.findViewById<View>(R.id.writeSettingsButton).setOnClickListener { settingsPanel.isVisible = !settingsPanel.isVisible }
        headerView.findViewById<View>(R.id.writeTieButton).setOnClickListener {
            // First, so that the note tied is the one being written and not the one that sounds
            stopHearing()
            if (lessonWriter.canTie) write(LessonWriter::tie) else explain(R.string.write_tie_impossible)
        }
        headerView.findViewById<View>(R.id.writeDeleteButton).setOnClickListener { write(LessonWriter::delete) }
        headerView.findViewById<View>(R.id.writeUndoButton).setOnClickListener { write(LessonWriter::undo) }
        headerView.findViewById<Chip>(R.id.writeChordChip).setOnCheckedChangeListener { _, isChecked ->
            stopHearing()
            lessonWriter = lessonWriter.copy(addsToChord = isChecked)
        }
    }

    /**
     * @param reason Why what was tapped can't be written. Type: Int
     * @return Unit
     */
    private fun explain(@StringRes reason: Int) =
        messageOn(rootView, reason).setAnchorView(R.id.lessonEditorBottomBar).show()

    /**
     * @param arrival How the selected note is to be reached, or to be plucked again if it already is. Type: Arrival
     * @return Unit
     */
    private fun toggleArrival(arrival: Arrival) {
        // First, so that the note changed is the one being written and not the one that sounds
        stopHearing()
        if (!lessonWriter.canArrive(arrival)) {
            explain(if (arrival == Arrival.SLIDE) R.string.write_slide_impossible else R.string.write_hammer_impossible)
        }
        write { it.toggleArrival(arrival) }
    }

    /** Sums up what is folded away: title, time signature and tempo. */
    private fun renderSettingsButton() {
        val meter = lessonWriter.lesson.rhythm?.let { rhythm -> rhythm.beatsPerBar?.let { getString(R.string.write_beats_per_bar, it, rhythm.beatUnit) } }
        val summary = listOfNotNull(titleEditText.text?.toString()?.ifBlank { null }, meter, getString(R.string.write_tempo, tempoToPlay())).joinToString(SUMMARY_SEPARATOR)
        val button = headerView.findViewById<MaterialButton>(R.id.writeSettingsButton)
        button.text = summary
        button.contentDescription = getString(R.string.write_settings_description, summary)
    }

    /**
     * @param groupId Group to fill. Type: Int
     * @param choices Label and value of each chip. Type: List<Pair<String, V>>
     * @param edit What choosing one does. Type: (LessonWriter, V) -> LessonWriter
     * @return Unit
     */
    private fun <V : Any> addWritingChips(@IdRes groupId: Int, choices: List<Pair<String, V>>, edit: (LessonWriter, V) -> LessonWriter) {
        val chipGroup = headerView.findViewById<ChipGroup>(groupId)
        for ((label, value) in choices) {
            val chip = layoutInflater.inflate(R.layout.item_string_chip, chipGroup, false) as Chip
            chip.id = View.generateViewId()
            chip.text = label
            chip.tag = value
            // A tick would make the chip wider and move the ones beside it
            chip.isCheckedIconVisible = false
            chip.setOnClickListener { write { edit(it, value) } }
            chipGroup.addView(chip)
        }
    }

    /**
     * Does one edit of the writing panel and shows it.
     *
     * @param edit The edit. Type: (LessonWriter) -> LessonWriter
     * @return Unit
     */
    private fun write(edit: (LessonWriter) -> LessonWriter) {
        stopHearing()
        val before = lessonWriter
        lessonWriter = edit(before).copy(addsToChord = before.addsToChord)
        if (lessonWriter.lesson != before.lesson) hasUnsavedChanges = true
        renderLesson()
        val countBefore = before.lesson.noteCount
        val added = lessonWriter.lesson.noteCount - countBefore
        val adapter = notesRecyclerView.adapter ?: return
        if (added > 0) adapter.notifyItemRangeInserted(countBefore + 1, added)
        if (added < 0) adapter.notifyItemRangeRemoved(countBefore + 1 + added, -added)
        adapter.notifyItemRangeChanged(1, minOf(countBefore, lessonWriter.lesson.noteCount))
    }

    /** Checks the chips that describe the selected note; frets go with a tab and signs with a staff. */
    private fun renderWritingPanel() {
        val showsStaff = tabStaffView.showsStaff
        val isRest = lessonWriter.selectedRest != null
        // Its length is that of the next note
        val isEmptyBar = lessonWriter.isEmptyBarSelected
        headerView.findViewById<TextView>(R.id.writeHelpTextView).setText(
            if (isEmptyBar) (if (showsStaff) R.string.write_help_empty_bar_staff else R.string.write_help_empty_bar_tab) else if (lessonWriter.selectedRest == 0) R.string.write_help_first_rest else if (isRest) R.string.write_help_rest else if (showsStaff) R.string.write_help_staff else R.string.write_help_tab
        )
        val chordName = if (isRest) null else ChordNames(lessonWriter.lesson).of(lessonWriter.selectedIndex)
        headerView.findViewById<TextView>(R.id.writeChordNameTextView).apply {
            isVisible = chordName != null
            text = chordName?.let { getString(R.string.write_chord_is, NoteNameText(context).ofChord(it)) }
        }
        headerView.findViewById<View>(R.id.writeFretScroll).isVisible = !showsStaff && !isRest
        headerView.findViewById<View>(R.id.writeSignChipGroup).isVisible = showsStaff && !isRest
        headerView.findViewById<View>(R.id.writeChordChip).isVisible = !isRest
        headerView.findViewById<View>(R.id.writeMarksButton).isVisible = !isRest
        val followsANote = !isRest && lessonWriter.selectedIndex > 0
        headerView.findViewById<View>(R.id.writeTieButton).isVisible = followsANote && lessonWriter.lesson.rhythm != null
        for ((id, arrival) in listOf(R.id.writeSlideChip to Arrival.SLIDE, R.id.writeHammerChip to Arrival.HAMMER)) {
            val chip = headerView.findViewById<Chip>(id)
            chip.isVisible = followsANote
            chip.isChecked = followsANote && lessonWriter.lesson.arrivalAt(lessonWriter.selectedIndex) == arrival
        }
        val hasWholeBar = BarRepeater(lessonWriter.lesson).hasWholeBar
        headerView.findViewById<View>(R.id.writeCopyBarButton).isVisible = hasWholeBar && !isEmptyBar
        headerView.findViewById<View>(R.id.writeBarBeforeButton).isVisible = hasWholeBar && !isEmptyBar && lessonWriter.canAddEmptyBarBefore
        headerView.findViewById<View>(R.id.writeBarAfterButton).isVisible = hasWholeBar && !isEmptyBar
        headerView.findViewById<View>(R.id.writeFirstNoteButton).isVisible =
            !isEmptyBar && lessonWriter.lesson.noteOnsetsMillis == null && if (isRest) lessonWriter.selectedRest == 0 else lessonWriter.selectedIndex == 0
        val tripletChip = headerView.findViewById<Chip>(R.id.writeTripletChip)
        tripletChip.isEnabled = lessonWriter.chosenSymbol?.fitsInTriplet == true
        tripletChip.isChecked = lessonWriter.isTriplet
        renderSettingsButton()
        val startsWithRest = lessonWriter.lesson.rhythm?.let { it.restBeatsBefore.first() > 0.0 } ?: false
        headerView.findViewById<View>(R.id.writeFirstRestButton).isVisible = !isRest && lessonWriter.selectedIndex == 0 && !startsWithRest
        headerView.findViewById<TextView>(R.id.writeLengthHeading).text = lengthHeading(isRest, isEmptyBar)
        showStrings(isShown = showsStaff && !isRest)
        headerView.findViewById<ChipGroup>(R.id.writeLengthChipGroup).children.forEach { showLength(it as Chip, showsStaff, isRest && !isEmptyBar) }
        val written = lessonWriter.writtenPitch().accidental ?: StaffPitch.Accidental.NATURAL
        val shownNow = mapOf(
            R.id.writeLengthChipGroup to lessonWriter.chosenSymbol?.copy(isTriplet = false),
            R.id.writeBarChipGroup to lessonWriter.lesson.rhythm?.let { it.beatsPerBar to it.beatUnit },
            R.id.writeKeyChipGroup to lessonWriter.lesson.keyMap.start.fifths,
            R.id.writeFretChipGroup to lessonWriter.selectedTone.fret,
            R.id.writeSignChipGroup to written,
            R.id.writeStringChipGroup to lessonWriter.selectedTone.stringIndex
        )
        for ((groupId, value) in shownNow) {
            headerView.findViewById<ChipGroup>(groupId).children.forEach { (it as Chip).isChecked = it.tag == value }
        }
        headerView.findViewById<View>(R.id.writeUndoButton).isEnabled = lessonWriter.canUndo
        headerView.findViewById<View>(R.id.writeDeleteButton).isEnabled = isRest || lessonWriter.lesson.noteCount > 1
    }

    /**
     * @param isRest Whether a rest is selected. Type: Boolean
     * @param isEmptyBar Whether it is the silence of an added bar, so that the length is for the next note. Type: Boolean
     * @return What the lengths below are for, with the length itself when it takes several tied symbols. Type: String
     */
    private fun lengthHeading(isRest: Boolean, isEmptyBar: Boolean): String {
        if (isEmptyBar) return getString(R.string.write_note_length)
        val heading = getString(if (isRest) R.string.write_rest_length else R.string.write_note_length)
        val symbols = if (lessonWriter.lesson.rhythm == null) emptyList() else lessonWriter.writtenLength()
        return if (symbols.size < 2) heading else getString(R.string.write_length_is, heading, symbols.joinToString(TIE_SEPARATOR, transform = ::nameOf))
    }

    /**
     * A staff doesn't say which string plays a note, so it is chosen here.
     *
     * @param isShown Whether the choice is needed. Type: Boolean
     * @return Unit
     */
    private fun showStrings(isShown: Boolean) {
        headerView.findViewById<View>(R.id.writeStringHeading).isVisible = isShown
        val chipGroup = headerView.findViewById<ChipGroup>(R.id.writeStringChipGroup)
        chipGroup.isVisible = isShown
        if (!isShown) return
        val places = lessonWriter.places().associateBy { it.stringIndex }
        for (chip in chipGroup.children) {
            val place = places[chip.tag]
            chip.isVisible = place != null
            if (place != null) (chip as Chip).text = LatinNoteNames.inText(this, NotePlaceTexts.shortNameOf(resources, place, lessonWriter.lesson.tuning))
        }
    }

    /**
     * Shows a length by its name beside a tab, and by its symbol beside a staff.
     *
     * @param chip Chip of the length. Type: Chip
     * @param showsStaff Whether the staff is showing. Type: Boolean
     * @param isRest Whether a rest is selected. Type: Boolean
     * @return Unit
     */
    private fun showLength(chip: Chip, showsStaff: Boolean, isRest: Boolean) {
        val symbol = chip.tag as NoteSymbol
        chip.text = if (showsStaff) "" else nameOf(symbol)
        chip.contentDescription = nameOf(symbol)
        chip.chipIcon = if (showsStaff) NoteSymbolDrawable(this, symbol, isRest) else null
        chip.isChipIconVisible = showsStaff
        // Without words the symbol sits in the middle of its chip
        val textPadding = if (showsStaff) 0f else resources.getDimension(R.dimen.space_s)
        chip.textStartPadding = textPadding
        chip.textEndPadding = textPadding
        chip.chipIconSize = resources.getDimension(R.dimen.length_symbol_size)
    }

    /**
     * @param symbol A note length. Type: NoteSymbol
     * @return Its name. Type: String
     */
    private fun nameOf(symbol: NoteSymbol): String {
        val name = getString(noteValueName(symbol.value))
        return if (symbol.isDotted) getString(R.string.note_value_dotted, name) else name
    }

    /**
     * @param note Note or chord to move. Type: TabNote
     * @param stringIndex String its lowest note goes to. Type: Int
     * @param fret Fret it goes to. Type: Int
     * @return It there, with the chord's notes that are still above it. Type: TabNote
     */
    private fun movedNote(note: TabNote, stringIndex: Int, fret: Int): TabNote =
        TabNote(stringIndex, fret, note.chordTones.filter { it.stringIndex > stringIndex })

    /**
     * @param noteIndex Note the player tapped. Type: Int
     * @return Unit
     */
    internal fun showNoteEditor(noteIndex: Int) {
        stopHearing()
        selectNote(noteIndex)
        val lesson = lessonEditor.lesson
        val tabNote = lesson.notes[noteIndex]
        val noteSheet = BottomSheetDialog(this)
        val sheetView = layoutInflater.inflate(R.layout.bottom_sheet_edit_note, rootView, false)
        sheetView.findViewById<TextView>(R.id.editNoteTitleTextView).text =
            getString(R.string.edit_note_title, lessonNoteFormatter.formatNumber(noteIndex))

        val stringChipGroup = sheetView.findViewById<ChipGroup>(R.id.editNoteStringChipGroup)
        lesson.tuning.strings.forEachIndexed { stringIndex, bassString ->
            val stringChip = layoutInflater.inflate(R.layout.item_string_chip, stringChipGroup, false) as Chip
            stringChip.id = View.generateViewId()
            stringChip.text = LatinNoteNames.inText(this, bassString.name)
            stringChip.tag = stringIndex
            stringChip.isChecked = stringIndex == tabNote.stringIndex
            stringChipGroup.addView(stringChip)
        }
        val fretLabel = sheetView.findViewById<TextView>(R.id.editNoteFretLabel)
        val fretSlider = sheetView.findViewById<Slider>(R.id.editNoteFretSlider)
        fretSlider.value = tabNote.fret.toFloat().coerceIn(fretSlider.valueFrom, fretSlider.valueTo)
        fretLabel.text = getString(R.string.edit_note_fret_label, tabNote.fret)

        /** Applies the sheet's current string and fret to the note. */
        fun applyPosition() {
            val checkedChip = stringChipGroup.findViewById<Chip>(stringChipGroup.checkedChipId) ?: return
            val fret = fretSlider.value.toInt()
            fretLabel.text = getString(R.string.edit_note_fret_label, fret)
            applyEdit(lessonEditor.changeNote(noteIndex, movedNote(lessonEditor.lesson.notes[noteIndex], checkedChip.tag as Int, fret)))
            notesRecyclerView.adapter?.notifyItemChanged(noteIndex + 1)
        }
        stringChipGroup.setOnCheckedStateChangeListener { _, _ -> applyPosition() }
        fretSlider.addOnChangeListener { _, _, isFromUser -> if (isFromUser) applyPosition() }
        bindRhythmChoices(sheetView, noteIndex)

        val deleteButton = sheetView.findViewById<MaterialButton>(R.id.editNoteDeleteButton)
        deleteButton.isEnabled = lesson.noteCount > 1
        deleteButton.setOnClickListener {
            noteSheet.dismiss()
            applyEdit(lessonEditor.deleteNote(noteIndex))
            notesRecyclerView.adapter?.notifyItemRemoved(noteIndex + 1)
            notesRecyclerView.adapter?.notifyItemRangeChanged(0, lessonEditor.lesson.noteCount + 1)
        }
        sheetView.findViewById<MaterialButton>(R.id.editNoteInsertButton).setOnClickListener {
            noteSheet.dismiss()
            applyEdit(lessonEditor.insertNoteAfter(noteIndex, lessonEditor.lesson.notes[noteIndex]))
            notesRecyclerView.adapter?.notifyItemInserted(noteIndex + 2)
            notesRecyclerView.adapter?.notifyItemRangeChanged(0, lessonEditor.lesson.noteCount + 1)
            showNoteEditor(noteIndex + 1)
        }
        noteSheet.setContentView(sheetView)
        noteSheet.show()
    }

    /**
     * Shows the note's length and the rest after it as standard values; a
     * tap changes them and the tab preview shows the new rhythm at once.
     *
     * @param sheetView The note editor sheet. Type: View
     * @param noteIndex Note being edited. Type: Int
     * @return Unit
     */
    private fun bindRhythmChoices(sheetView: View, noteIndex: Int) {
        val rhythm = lessonEditor.lesson.rhythm
        val noteBeats = rhythm?.noteBeats?.get(noteIndex) ?: NoteValue.QUARTER.beats
        val restBeats = when {
            rhythm == null -> 0.0
            noteIndex == lessonEditor.lesson.noteCount - 1 -> rhythm.restBeatsAtEnd
            else -> rhythm.restBeatsBefore[noteIndex + 1]
        }
        val lengthChoices = NoteValue.entries.map { value -> getString(noteValueName(value)) to value.beats }
        addBeatChips(sheetView.findViewById(R.id.editNoteLengthChipGroup), lengthChoices, noteBeats) { beats ->
            applyEdit(lessonEditor.setNoteLength(noteIndex, beats))
        }
        val restChoices = listOf(getString(R.string.edit_note_no_rest) to 0.0) + NoteValue.entries.reversed().map { value ->
            getString(noteValueName(value)) to value.beats
        }
        addBeatChips(sheetView.findViewById(R.id.editNoteRestChipGroup), restChoices, restBeats) { beats ->
            applyEdit(lessonEditor.setRestAfter(noteIndex, beats))
        }
    }

    /**
     * @param chipGroup Group to fill. Type: ChipGroup
     * @param choices Label and length in beats of each chip. Type: List<Pair<String, Double>>
     * @param currentBeats Length to show as chosen. Type: Double
     * @param onChosen Called with the chosen length. Type: (Double) -> Unit
     * @return Unit
     */
    private fun addBeatChips(chipGroup: ChipGroup, choices: List<Pair<String, Double>>, currentBeats: Double, onChosen: (Double) -> Unit) {
        choices.forEach { (label, beats) ->
            val chip = layoutInflater.inflate(R.layout.item_string_chip, chipGroup, false) as Chip
            chip.id = View.generateViewId()
            chip.text = label
            chip.isChecked = beats == currentBeats
            chip.setOnClickListener { if (chip.isChecked) onChosen(beats) }
            chipGroup.addView(chip)
        }
    }

    /**
     * @param value A standard note value. Type: NoteValue
     * @return Its name. Type: Int
     */
    @StringRes
    private fun noteValueName(value: NoteValue): Int = when (value) {
        NoteValue.WHOLE -> R.string.note_value_whole
        NoteValue.HALF -> R.string.note_value_half
        NoteValue.QUARTER -> R.string.note_value_quarter
        NoteValue.EIGHTH -> R.string.note_value_eighth
        NoteValue.SIXTEENTH -> R.string.note_value_sixteenth
    }

    /**
     * @param editedLesson Editor holding the result of an edit. Type: LessonEditor
     * @return Unit
     */
    private fun applyEdit(editedLesson: LessonEditor) {
        lessonWriter = lessonWriter.edited(editedLesson)
        hasUnsavedChanges = true
        renderLesson()
    }

    /**
     * Validates title and tempo, stores the lesson and opens it: in
     * play-along when it has a song attached (step 2 after Listen mode),
     * otherwise in practice.
     *
     * @return Unit
     */
    private fun saveLesson() {
        val titleLayout = headerView.findViewById<TextInputLayout>(R.id.lessonEditorTitleLayout)
        val tempoLayout = headerView.findViewById<TextInputLayout>(R.id.lessonEditorTempoLayout)
        val typedTitle = titleEditText.text?.toString().orEmpty()
        val storedTitle = lessonEditor.lesson.title
        val title = if (typedTitle == ShownNames.of(resources, storedTitle)) storedTitle else typedTitle
        val tempoBpm = tempoEditText.text?.toString()?.toIntOrNull()
        titleLayout.error = if (title.isBlank()) getString(R.string.lesson_editor_title_required) else null
        tempoLayout.error = if (tempoBpm == null || tempoBpm !in TEMPO_RANGE_BPM) getString(R.string.lesson_editor_tempo_invalid) else null
        if (title.isBlank() || tempoBpm == null || tempoBpm !in TEMPO_RANGE_BPM) {
            headerView.findViewById<View>(R.id.writeSettingsPanel).isVisible = true
            notesRecyclerView.scrollToPosition(0)
            val wrongField = if (title.isBlank()) titleEditText else tempoEditText
            // Once the details are back on screen
            notesRecyclerView.post { wrongField.requestFocus() }
            return
        }
        val editedLesson = lessonEditor.rename(title).changeTempo(tempoBpm).lesson
        val repository = appContainer.importedExercisesRepository
        // Only the song being edited is replaced, never another one with the same name
        val savedLesson = if (editedLesson.title == originalTitle) editedLesson.also(repository::save) else repository.saveBeside(editedLesson)
        originalTitle?.takeIf { it != savedLesson.title }?.let(appContainer.importedExercisesRepository::delete)
        hasUnsavedChanges = false
        Toast.makeText(this, getString(R.string.lesson_editor_saved, ShownNames.of(resources, savedLesson.title)), Toast.LENGTH_SHORT).show()
        val canPlayAlong = savedLesson.mediaSource != null && savedLesson.noteOnsetsMillis != null
        startActivity(
            if (canPlayAlong) PlayAlongActivity.intentFor(this, savedLesson.title)
            // In place of the screen it was edited from, which has the song as it was
            else PracticeActivity.intentFor(this, savedLesson.title).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        )
        finish()
    }

    /**
     * @return Unit
     */
    private fun confirmLeaving() {
        if (!hasUnsavedChanges) {
            finish()
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.lesson_editor_discard_title)
            .setMessage(R.string.lesson_editor_discard_message)
            .setNegativeButton(R.string.lesson_editor_keep_editing, null)
            .setPositiveButton(R.string.lesson_editor_discard) { _, _ -> finish() }
            .show()
    }

    /** @return A watcher that marks the lesson as edited. Type: android.text.TextWatcher */
    private fun markChangedWatcher() = object : android.text.TextWatcher {
        override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) = Unit
        override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) {
            hasUnsavedChanges = true
            renderSettingsButton()
        }
        override fun afterTextChanged(editable: android.text.Editable?) = Unit
    }

    /** Header (details and preview) followed by one row per note. */
    private inner class LessonNotesAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        /**
         * @param position Row position. Type: Int
         * @return Header or note row type. Type: Int
         */
        override fun getItemViewType(position: Int): Int = if (position == 0) HEADER_VIEW_TYPE else NOTE_VIEW_TYPE

        /** @return Header plus one row per note. Type: Int */
        override fun getItemCount(): Int = lessonEditor.lesson.noteCount + 1

        /**
         * @param parent List the row goes in. Type: ViewGroup
         * @param viewType Header or note row. Type: Int
         * @return A holder for the row. Type: RecyclerView.ViewHolder
         */
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val rowView = if (viewType == HEADER_VIEW_TYPE) {
                (headerView.parent as? ViewGroup)?.removeView(headerView)
                headerView
            } else {
                LayoutInflater.from(parent.context).inflate(R.layout.item_lesson_note, parent, false)
            }
            return object : RecyclerView.ViewHolder(rowView) {}
        }

        /**
         * @param holder Row to fill. Type: RecyclerView.ViewHolder
         * @param position Row position. Type: Int
         * @return Unit
         */
        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            if (position == 0) return
            val noteIndex = position - 1
            val lesson = lessonEditor.lesson
            val tabNote = lesson.notes[noteIndex]
            val number = lessonNoteFormatter.formatNumber(noteIndex)
            val time = lessonNoteFormatter.formatTime(lesson.noteOnsetsMillis?.get(noteIndex))
            val notePosition = LatinNoteNames.inText(this@LessonEditorActivity, NotePlaceTexts.shortNameOf(resources, tabNote, lesson.tuning))
            holder.itemView.findViewById<TextView>(R.id.lessonNoteNumberTextView).text = number
            holder.itemView.findViewById<TextView>(R.id.lessonNoteTimeTextView).text = time
            holder.itemView.findViewById<TextView>(R.id.lessonNotePositionTextView).text = notePosition
            holder.itemView.contentDescription = getString(R.string.lesson_editor_note_description, number, time, notePosition)
            holder.itemView.isSelected = noteIndex == selectedNoteIndex
            holder.itemView.setOnClickListener { showNoteEditor(noteIndex) }
        }
    }

    companion object {
        private const val EXTRA_DRAFT_TAB_TEXT = "com.example.wavefret.practice.DRAFT_TAB_TEXT"
        private const val EXTRA_ORIGINAL_TITLE = "com.example.wavefret.practice.ORIGINAL_TITLE"
        private const val EXTRA_IS_NEW_SONG = "com.example.wavefret.practice.IS_NEW_SONG"
        private const val TIE_SEPARATOR = " + "
        private const val SIGN_TEXT_SIZE_SP = 22f
        private const val STATE_DRAFT_TAB_TEXT = "draftTabText"
        private const val STATE_HAS_UNSAVED_CHANGES = "hasUnsavedChanges"
        private const val STATE_EMPTY_BAR_END = "emptyBarEnd"
        private const val HEADER_VIEW_TYPE = 0
        private const val LEAST_HEIGHT_TO_PIN_DP = 600
        private const val NOTE_VIEW_TYPE = 1
        private val TEMPO_RANGE_BPM = SharedSong.TEMPO_RANGE_BPM
        private val METERS = listOf(
                2 to 4, 3 to 4, 4 to 4, 5 to 4, 6 to 4, 7 to 4, 2 to 2, 3 to 2, 3 to 8, 5 to 8, 6 to 8, 7 to 8, 9 to 8, 12 to 8
            )
        private const val SUMMARY_SEPARATOR = " · "

        /** None, then sharps and flats, fewest first. */
        private val WRITABLE_FRETS = 0..20

        /**
         * @param context Context starting the editor. Type: Context
         * @param lesson Lesson to edit. Type: Exercise
         * @param originalTitle Title it is stored under, or null for a new draft. Type: String?
         * @return An intent that opens the editor. Type: Intent
         */
        fun intentFor(context: Context, lesson: Exercise, originalTitle: String?): Intent {
            return Intent(context, LessonEditorActivity::class.java)
                .putExtra(EXTRA_DRAFT_TAB_TEXT, TabTextWriter().write(lesson))
                .putExtra(EXTRA_ORIGINAL_TITLE, originalTitle)
        }

        /**
         * @param context Context starting the editor. Type: Context
         * @return An intent that opens it with a new song to write. Type: Intent
         */
        fun intentForNewSong(context: Context): Intent =
            intentFor(context, LessonWriter.newSong(context.getString(R.string.write_song_name)), originalTitle = null)
                .putExtra(EXTRA_IS_NEW_SONG, true)
    }
}
