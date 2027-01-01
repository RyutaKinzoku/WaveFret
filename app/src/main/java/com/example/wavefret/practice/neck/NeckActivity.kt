package com.example.wavefret.practice.neck

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.VisibleForTesting
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.wavefret.R
import com.example.wavefret.common.audio.Chime
import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.common.music.DailyTuningCheck
import com.example.wavefret.common.music.LatinNoteNames
import com.example.wavefret.common.permission.MicrophonePermissionManager
import com.example.wavefret.common.permission.SystemPermissionChecker
import com.example.wavefret.common.player.PlayedNotes
import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.common.ui.WaveFretActivity
import com.example.wavefret.common.ui.applySystemBarPadding
import com.example.wavefret.common.ui.showMicrophonePermissionNeeded
import com.example.wavefret.practice.NotePlaceTexts
import com.example.wavefret.practice.TabNote
import com.example.wavefret.practice.reading.NoteQuestionListener
import com.example.wavefret.practice.reading.StringTuning
import com.example.wavefret.practice.reading.StringTuningTexts
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Teaches which note is at each fret: the player finds a named note on the
 * bass, or names a marked place. As the day's first minute it listens at
 * once, asks a few notes and leads on to the practice by itself.
 *
 * Android framework glue around the tested [NeckCourse] and
 * [NoteQuestionListener]; verified on-device.
 */
class NeckActivity : WaveFretActivity() {

    private val microphonePermissionManager by lazy { MicrophonePermissionManager(SystemPermissionChecker(this)) }
    private val store by lazy { NeckStore(this) }
    private val listener = NoteQuestionListener(lifecycleScope, ::onPlayed, ::showStringTuning)
    private val isDaily by lazy { intent.getBooleanExtra(EXTRA_IS_DAILY, false) }
    private var notesAnswered = 0
    private var nextNoteJob: Job? = null
    private lateinit var course: NeckCourse

    private lateinit var neckView: NeckView
    private lateinit var questionTextView: TextView
    private lateinit var feedbackTextView: TextView
    private lateinit var answerGroup: ViewGroup
    private lateinit var listenButton: MaterialButton

    /** What is being asked. Type: NeckQuestion */
    @VisibleForTesting
    internal val question: NeckQuestion get() = course.question

    /** Step being learned. Type: NeckLevel */
    @VisibleForTesting
    internal val level: NeckLevel get() = course.level

    private val requestMicrophonePermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) startListening() else showMicrophonePermissionNeeded(findViewById(R.id.neckRoot), R.string.ear_training_permission_needed)
    }

    /**
     * @param savedInstanceState Previously saved state, or null on first creation. Type: Bundle?
     * @return Unit
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_neck)
        findViewById<View>(R.id.neckRoot).applySystemBarPadding(applyTop = true, applyBottom = true)
        findViewById<MaterialToolbar>(R.id.topAppBar).apply {
            setTitle(if (isDaily) R.string.neck_daily_title else R.string.skill_neck_title)
            setNavigationOnClickListener { finish() }
        }
        neckView = findViewById(R.id.neckView)
        questionTextView = findViewById(R.id.neckQuestionTextView)
        feedbackTextView = findViewById(R.id.neckFeedbackTextView)
        answerGroup = findViewById(R.id.neckAnswerGroup)
        listenButton = findViewById(R.id.neckListenButton)
        listenButton.setOnClickListener { if (listener.isOn) stopListening() else requestListening() }
        findViewById<View>(R.id.neckTunerButton).setOnClickListener { startActivity(Intent().setClassName(this, DailyTuningCheck.TUNER_ACTIVITY)) }
        findViewById<View>(R.id.neckGotItButton).setOnClickListener {
            course.answer(NeckPlaces.midiOf(question.place))
            onRight()
        }
        findViewById<View>(R.id.neckShowButton).setOnClickListener { showNotes() }
        findViewById<View>(R.id.neckSkipButton).apply {
            isVisible = isDaily
            setOnClickListener { leadOn() }
        }
        findViewById<View>(R.id.neckLevelScrollView).isVisible = !isDaily
        course = NeckCourse(store.load())
        addLevelChips()
        showNext()
    }

    /** The day's round listens by itself, since the player has the bass in hand. */
    override fun onResume() {
        super.onResume()
        if (isDaily && !microphonePermissionManager.needsPermissionRequest()) startListening()
        else if (question.kind == NeckQuestionKind.FIND && !listener.isOn) showNext()
    }

    /** Lets go of the microphone as soon as the screen is hidden. */
    override fun onPause() {
        super.onPause()
        listener.stop()
        showListening()
    }

    /** One chip per step; any can be chosen. */
    private fun addLevelChips() {
        val levelGroup = findViewById<ChipGroup>(R.id.neckLevelChipGroup)
        for (level in NeckLevel.entries) {
            val chip = layoutInflater.inflate(R.layout.item_string_chip, levelGroup, false) as Chip
            chip.id = View.generateViewId()
            chip.tag = level
            chip.text = nameOf(level)
            chip.setOnClickListener {
                course.choose(level)
                showNext()
            }
            levelGroup.addView(chip)
        }
    }

    /** Asks the next note. */
    @VisibleForTesting
    internal fun showNext() {
        nextNoteJob?.cancel()
        nextNoteJob = null
        val placeBefore = if (notesAnswered > 0) question.place else null
        val question = course.next(canListen = listener.isOn)
        val isNaming = question.kind == NeckQuestionKind.NAME
        // While a name is asked, the bass may be played to hear the note
        listener.ask(question.place.takeUnless { isNaming }, placeBefore?.let(NeckPlaces::midiOf))
        questionTextView.text = questionText()
        feedbackTextView.text = ""
        findViewById<View>(R.id.neckTunerButton).isVisible = false
        findViewById<View>(R.id.neckGotItButton).isVisible = question.kind == NeckQuestionKind.MEET
        findViewById<View>(R.id.neckShowButton).isVisible = question.kind != NeckQuestionKind.MEET
        answerGroup.removeAllViews()
        if (isNaming) addAnswers()
        drawNeck(if (question.kind == NeckQuestionKind.MEET) listOf(question.place) else emptyList())
        showLevel()
    }

    /** @return What is asked, in words. Type: String */
    private fun questionText(): String {
        val place = question.place
        return when (question.kind) {
            NeckQuestionKind.MEET -> getString(R.string.neck_meet, bothNames(NeckPlaces.nameOf(place)), placeText())
            NeckQuestionKind.NAME -> getString(R.string.neck_name, placeText())
            NeckQuestionKind.FIND -> getString(
                if (place.fret in HIGH_FRETS) R.string.neck_find_high else R.string.neck_find, bothNames(NeckPlaces.nameOf(place)), stringText()
            )
        }
    }

    /** A button for each note, in the order they follow each other; the ones between the letters only once they are being learned. */
    private fun addAnswers() {
        val hasSharps = course.memory.keys.any { isSharp(NeckPlaces.nameOf(it)) }
        for (midiNumber in ONE_OCTAVE) {
            val name = NeckPlaces.nameOf(midiNumber)
            if (isSharp(name) && !hasSharps) continue
            val button = layoutInflater.inflate(R.layout.item_neck_answer, answerGroup, false) as MaterialButton
            button.text = if (LatinNoteNames.helpOn(this)) "$name\n${NeckPlaces.latinOf(name)}" else name
            button.setOnClickListener { onNamed(midiNumber, button) }
            answerGroup.addView(button)
        }
    }

    /**
     * @param midiNumber Note chosen, in any octave. Type: Int
     * @param button Its button. Type: View
     * @return Unit
     */
    private fun onNamed(midiNumber: Int, button: View) {
        if (nextNoteJob != null) return
        if (course.answer(midiNumber)) return onRight(PlayedNotes.PER_ANSWER)
        button.isEnabled = false
        onWrong(getString(R.string.neck_not, bothNames(NeckPlaces.nameOf(midiNumber))))
    }

    /**
     * @param midiNumber Note played. Type: Int
     * @return Unit
     */
    private fun onPlayed(midiNumber: Int) {
        if (course.answer(midiNumber)) return onRight(PlayedNotes.PER_ANSWER)
        val name = NeckPlaces.nameOf(midiNumber)
        val isSameName = name == NeckPlaces.nameOf(question.place)
        onWrong(if (isSameName) getString(R.string.neck_same_name, bothNames(name), stringText()) else getString(R.string.neck_played, bothNames(name)))
    }

    /**
     * @param frequencyHz Pitch heard, or null for silence. Type: Double?
     * @return Unit
     */
    @VisibleForTesting
    internal fun onPitch(frequencyHz: Double?) = listener.onPitch(frequencyHz)

    /**
     * @param feedback What was wrong. Type: String
     * @return Unit
     */
    private fun onWrong(feedback: String) {
        store.save(course.memory)
        feedbackTextView.text = feedback
        if (course.misses >= MISSES_TO_SHOW) showNotes(feedback + "\n")
    }

    /**
     * Gives the answer away: every note of the strings learned so far, by name.
     *
     * @param before What to say before it. Type: String
     * @return Unit
     */
    private fun showNotes(before: String = "") {
        course.giveUp()
        store.save(course.memory)
        val answer = before + getString(R.string.neck_it_is, bothNames(NeckPlaces.nameOf(question.place)), placeText())
        feedbackTextView.text = answer
        drawNeck(course.memory.keys + course.level.places, isPlaceShown = true)
    }

    /**
     * Chimes, shows the notes known so far, and goes on by itself.
     *
     * @param notesPlayed What the answer adds to the day. Type: Int
     * @return Unit
     */
    private fun onRight(notesPlayed: Int = 0) {
        store.save(course.memory)
        notesAnswered++
        listener.ask(null)
        if (notesPlayed > 0) countPlayed(notesPlayed)
        val isRoundDone = isDaily && notesAnswered >= DailyNeckRound.QUESTIONS
        chime(if (isRoundDone || course.hasJustFinishedLevel) Chime.ALL_DONE else Chime.RIGHT)
        questionTextView.text = getString(R.string.neck_right, bothNames(NeckPlaces.nameOf(question.place)), placeText())
        feedbackTextView.text = when {
            isRoundDone -> getString(R.string.neck_daily_done)
            course.hasJustFinishedLevel -> getString(R.string.neck_learned)
            else -> ""
        }
        drawNeck(course.memory.filter { (place, memory) -> memory.isKnownAt(place) }.keys + question.place, isPlaceShown = true)
        showLevel()
        nextNoteJob = lifecycleScope.launch {
            delay(if (isRoundDone || course.hasJustFinishedLevel) FINISHED_MILLIS else RIGHT_MILLIS)
            if (isRoundDone) leadOn() else showNext()
        }
    }

    /** No more notes today; what was opened below comes next. */
    private fun leadOn() {
        DailyNeckRound(this).markDone(LocalDay.of(System.currentTimeMillis()))
        finish()
    }

    /**
     * @param stringTuning What was heard. Type: StringTuning
     * @return Unit
     */
    private fun showStringTuning(stringTuning: StringTuning) {
        feedbackTextView.text = StringTuningTexts.textOf(this, stringTuning, question.place.stringIndex) ?: return
        if (StringTuningTexts.needsTuner(stringTuning)) findViewById<View>(R.id.neckTunerButton).isVisible = true
    }

    /**
     * @param named Places that show their note. Type: Collection<TabNote>
     * @param isPlaceShown Whether a note to find is given away. Type: Boolean
     * @return Unit
     */
    private fun drawNeck(named: Collection<TabNote>, isPlaceShown: Boolean = question.kind != NeckQuestionKind.FIND) {
        val place = question.place
        val frets = if (place.fret in HIGH_FRETS) HIGH_FRETS else LOW_FRETS
        neckView.picture = NeckPicture(frets, place.takeIf { isPlaceShown }, place.stringIndex, named)
        neckView.contentDescription = getString(
            R.string.neck_view_description, frets.first, frets.last,
            named.filter { it.fret in frets }.joinToString { "${bothNames(NeckPlaces.nameOf(it))}: ${LatinNoteNames.inText(this, NotePlaceTexts.descriptionOf(resources, it, BassTunings.STANDARD))}" }
        )
    }

    /** Says which step is being learned, how much of it is known, and what helps. */
    private fun showLevel() {
        val level = course.level
        val levelGroup = findViewById<ChipGroup>(R.id.neckLevelChipGroup)
        for (index in 0 until levelGroup.childCount) (levelGroup.getChildAt(index) as Chip).let { chip ->
            chip.isChecked = chip.tag == level
            if (chip.isChecked) chip.post { chip.requestRectangleOnScreen(Rect(0, 0, chip.width, chip.height)) }
        }
        findViewById<TextView>(R.id.neckKnownTextView).text =
            if (isDaily) getString(R.string.neck_daily_progress, (notesAnswered + 1).coerceAtMost(DailyNeckRound.QUESTIONS), DailyNeckRound.QUESTIONS)
            else getString(R.string.neck_known, nameOf(level), course.knownPlaces(level), level.places.size)
        val tip = when (level) {
            NeckLevel.SHARPS_AND_FLATS -> R.string.neck_tip_sharps
            NeckLevel.UP_TO_FRET_12 -> R.string.neck_tip_high
            else -> R.string.neck_tip_low
        }
        val listenTip = if (listener.isOn) "" else "\n\n" + getString(R.string.neck_tip_listen)
        val tips = LatinNoteNames.inText(this, getString(tip)) + listenTip
        findViewById<TextView>(R.id.neckTipTextView).text = tips
    }

    /** Asks for the microphone if needed, then listens. */
    private fun requestListening() {
        if (microphonePermissionManager.needsPermissionRequest()) requestMicrophonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        else startListening()
    }

    /** Listens until told to stop. */
    private fun startListening() {
        listener.start()
        showListening()
    }

    /** Lets go of the microphone; a note can't be found without it, so another is asked by name. */
    private fun stopListening() {
        listener.stop()
        showListening()
        if (question.kind == NeckQuestionKind.FIND && nextNoteJob == null) showNext()
    }

    /** Says on the button whether the microphone is on. */
    private fun showListening() {
        listenButton.setText(if (listener.isOn) R.string.reading_stop else R.string.reading_start)
        listenButton.setIconResource(if (listener.isOn) R.drawable.ic_stop else R.drawable.ic_mic)
        showLevel()
    }

    /**
     * @param level A step. Type: NeckLevel
     * @return Its name. Type: String
     */
    private fun nameOf(level: NeckLevel): String = when (level) {
        NeckLevel.SHARPS_AND_FLATS -> getString(R.string.reading_level_sharps_and_flats)
        NeckLevel.UP_TO_FRET_12 -> getString(R.string.neck_level_high)
        else -> getString(R.string.neck_level_string, LatinNoteNames.inText(this, BassTunings.STANDARD.strings[level.ordinal].name))
    }

    /** @return The asked string's name. Type: String */
    private fun stringText(): String = LatinNoteNames.inText(this, BassTunings.STANDARD.strings[question.place.stringIndex].name)

    /** @return Where the asked place is. Type: String */
    private fun placeText(): String = LatinNoteNames.inText(this, NotePlaceTexts.descriptionOf(resources, question.place, BassTunings.STANDARD))

    /**
     * @param name A name from [NeckPlaces.nameOf]. Type: String
     * @return It with its Do-Re-Mi name, if that helps. Type: String
     */
    private fun bothNames(name: String): String = when {
        !LatinNoteNames.helpOn(this) -> name
        isSharp(name) -> "$name (${NeckPlaces.latinOf(name)})"
        else -> "$name/${NeckPlaces.latinOf(name)}"
    }

    /**
     * @param name A name from [NeckPlaces.nameOf]. Type: String
     * @return Whether it lies between two letters. Type: Boolean
     */
    private fun isSharp(name: String): Boolean = '/' in name

    companion object {
        private const val EXTRA_IS_DAILY = "com.example.wavefret.practice.neck.IS_DAILY"
        private const val MISSES_TO_SHOW = 2
        private const val RIGHT_MILLIS = 1_500L
        private const val FINISHED_MILLIS = 2_500L
        private val LOW_FRETS = 0..4
        private val HIGH_FRETS = 5..12
        private val ONE_OCTAVE = 36..47

        /**
         * @param context Any context. Type: Context
         * @return Opens the day's round, on top of the screen to practise on. Type: Intent
         */
        fun dailyIntent(context: Context): Intent = Intent(context, NeckActivity::class.java).putExtra(EXTRA_IS_DAILY, true)
    }
}
