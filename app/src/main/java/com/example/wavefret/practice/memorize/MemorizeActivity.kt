package com.example.wavefret.practice.memorize

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.annotation.VisibleForTesting
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.wavefret.AppContainer
import com.example.wavefret.MainActivity
import com.example.wavefret.R
import com.example.wavefret.common.audio.BassPitchReadings
import com.example.wavefret.common.audio.Chime
import com.example.wavefret.common.audio.PlayedNoteListener
import com.example.wavefret.common.music.LatinNoteNames
import com.example.wavefret.common.music.NoteMapper
import com.example.wavefret.common.music.NoteNameText
import com.example.wavefret.common.player.PlayedNotes
import com.example.wavefret.common.time.ElapsedRealtimeClock
import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.common.ui.WaveFretActivity
import com.example.wavefret.common.ui.applySystemBarPadding
import com.example.wavefret.common.ui.showMicrophonePermissionNeeded
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.HitConfirmer
import com.example.wavefret.practice.LessonSynthPlayer
import com.example.wavefret.practice.LessonTimeline
import com.example.wavefret.practice.LetterMemory
import com.example.wavefret.practice.NotationPreference
import com.example.wavefret.practice.NoteMatcher
import com.example.wavefret.practice.NotePlaceTexts
import com.example.wavefret.practice.PitchReading
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.PracticeDisplayFormatter
import com.example.wavefret.practice.PracticeListeningPipeline
import com.example.wavefret.practice.PracticeProgress
import com.example.wavefret.practice.ShownNames
import com.example.wavefret.practice.StaffScore
import com.example.wavefret.practice.TabStaffView
import com.example.wavefret.practice.WaitModePracticeSession
import com.example.wavefret.practice.daily.DailyTexts
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult
import com.example.wavefret.practice.showpiece.Showpiece
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * Memorizes a song: hear a phrase, sing it, play it without the tab.
 * There is no clock, and a note that doesn't come is shown by itself.
 *
 * Android framework glue around the tested [MemorizeDrill], [StuckWatch] and
 * [LetterMemory]. Sound, silence and listening follow each other in one
 * coroutine, so the microphone never hears the app or the player singing.
 */
class MemorizeActivity : WaveFretActivity() {

    private val appContainer = AppContainer(this)
    private val clock = ElapsedRealtimeClock()
    private val practiceController by lazy { PracticeListeningPipeline.createController(clock) }
    private val bassPitchReadings by lazy { BassPitchReadings() }
    private val lessonSynthPlayer = LessonSynthPlayer()
    private val letterMemory by lazy { LetterMemory(this) }
    private val noteNameText by lazy { NoteNameText(this) }
    private val formatter = PracticeDisplayFormatter()

    private lateinit var title: String
    private lateinit var song: Exercise
    private lateinit var noteNames: List<List<String>>
    private lateinit var drill: MemorizeDrill

    private var drillJob: Job? = null
    private var hasAskedLetters = false
    private var stuckWatch: StuckWatch? = null
    private var notesPlayed = 0
    private var notesShown = 0
    private var shownInPhrase = 0
    private var shownNote: Int? = null

    private lateinit var nowTextView: TextView
    private lateinit var helpTextView: TextView
    private lateinit var tabStaffView: TabStaffView
    private lateinit var startButton: MaterialButton

    private val requestMicrophonePermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) start() else showMicrophonePermissionNeeded(findViewById(R.id.memorizeRoot), R.string.ear_training_permission_needed)
    }

    /**
     * @param savedInstanceState Previously saved state, or null on first creation. Type: Bundle?
     * @return Unit
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val lesson = appContainer.allExercises().lastOrNull { it.title == title } ?: return finish()
        song = piece().lessonFrom(lesson)
        noteNames = StaffScore(song).heads.map { chord -> chord.map { it.name } }
        drill = MemorizeDrill(song, piece().memorizedPhrases)

        enableEdgeToEdge()
        setContentView(R.layout.activity_memorize)
        findViewById<View>(R.id.memorizeRoot).applySystemBarPadding(applyTop = true, applyBottom = true)
        findViewById<MaterialToolbar>(R.id.topAppBar).apply {
            title = ShownNames.of(resources, this@MemorizeActivity.title)
            setNavigationOnClickListener { finish() }
        }
        nowTextView = findViewById(R.id.memorizeNowTextView)
        helpTextView = findViewById(R.id.memorizeHelpTextView)
        tabStaffView = findViewById(R.id.memorizeTabStaffView)
        tabStaffView.showsStaff = NotationPreference(this).showsStaff
        startButton = findViewById(R.id.memorizeStartButton)
        startButton.setOnClickListener { if (drillJob == null) requestStart() else stop() }
        findViewById<View>(R.id.memorizeHearButton).setOnClickListener { hearAgain() }
        findViewById<View>(R.id.memorizeWithTabButton).apply {
            // The last step has no tab either
            isVisible = piece().attempt().step.hidesTab.not()
            setOnClickListener { playWhole() }
        }
        showReady()
        // Whoever comes back knows what this is and has just asked for it.
        if (savedInstanceState == null && drill.knownPhraseCount > 0 && !appContainer.microphonePermissionManager.needsPermissionRequest()) start()
    }

    /** Stops the sound and lets go of the microphone as soon as the screen is hidden. */
    override fun onPause() {
        super.onPause()
        if (::startButton.isInitialized) stop()
    }

    /** @return The song's place in the player's list, as saved. Type: Showpiece */
    private fun piece(): Showpiece = appContainer.setlistRepository.load().pieceNamed(title) ?: Showpiece(title)

    /** Asks for the microphone if needed, then starts. */
    private fun requestStart() {
        if (appContainer.microphonePermissionManager.needsPermissionRequest()) requestMicrophonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        else start()
    }

    /** Goes through what is left, one thing after the other. */
    private fun start() {
        drillJob?.cancel()
        startButton.setText(R.string.practice_stop)
        startButton.setIconResource(R.drawable.ic_stop)
        drillJob = lifecycleScope.launch {
            if (!hasAskedLetters) lettersToAsk().forEach { hearLetter(it) }
            hasAskedLetters = true
            while (!drill.isDone) {
                showRound()
                if (drill.round == MemorizeDrill.Round.HEAR) playPhrase() else hearPlayer()
            }
            showEnd()
        }
    }

    /** Stops wherever the player is; the phrase starts over when they go on. */
    private fun stop() {
        if (drillJob == null) return
        drillJob?.cancel()
        drillJob = null
        if (!drill.isDone) showReady()
    }

    /** Plays the phrase once more, then it is the player's turn again. */
    private fun hearAgain() {
        if (drill.isDone) return
        hasAskedLetters = true
        drill.hearAgain()
        requestStart()
    }

    /** Plays the phrase, then leaves as long again to sing it, with the microphone off. */
    private suspend fun playPhrase() {
        val phrase = song.excerpt((drill.passage ?: return).notes)
        lessonSynthPlayer.play(phrase, 0) {}
        showNow(R.string.memorize_sing, R.string.memorize_sing_help)
        val phraseMillis = (LessonTimeline(phrase).totalBeats * MILLIS_PER_MINUTE / phrase.tempoBpm).toLong()
        delay(phraseMillis.coerceIn(SHORTEST_SINGING_MILLIS, LONGEST_SINGING_MILLIS))
        onHeard()
    }

    /** Gives the player a moment to get ready, then waits for each note of the phrase. */
    private suspend fun hearPlayer() {
        val phrase = song.excerpt((drill.passage ?: return).notes)
        delay(GET_READY_MILLIS)
        val session = WaitModePracticeSession(phrase, NoteMatcher(), HitConfirmer().apply { requireFreshAttack() })
        beginListening(clock.currentTimeMillis())
        practiceController.progressStream(session)
            .flowOn(Dispatchers.Default)
            .onEach { onProgress(it, clock.currentTimeMillis()) }
            .first { it.isComplete }
        delay(READ_IT_MILLIS)
    }

    /**
     * Asks for one note by its letter alone, and shows it if it doesn't come.
     *
     * @param name The letter. Type: String
     * @return Unit
     */
    private suspend fun hearLetter(name: String) {
        askLetter(name)
        val listener = PlayedNoteListener()
        val startMillis = clock.currentTimeMillis()
        var isShown = false
        bassPitchReadings.pitches().first { frequencyHz ->
            if (!isShown && clock.currentTimeMillis() - startMillis > LETTER_PATIENCE_MILLIS) {
                isShown = true
                showLetter(name)
            }
            listener.onPitch(frequencyHz)?.let { onLetterHeard(name, it, clock.currentTimeMillis() - startMillis) } == true
        }
        if (!isShown) letterMemory.onRight(name, today())
        chime(Chime.RIGHT)
        countPlayed(PlayedNotes.PER_ANSWER)
        helpTextView.setText(R.string.memorize_known)
        delay(READ_IT_MILLIS)
    }

    /** @return Letters of this song worth asking today; none for players who don't say Do, Re, Mi. Type: List<String> */
    @VisibleForTesting
    internal fun lettersToAsk(): List<String> =
        if (LatinNoteNames.helpOn(this)) letterMemory.toAsk(noteNames.filterIndexed { index, _ -> !song.notes[index].isDead }.mapNotNull { it.singleOrNull() }, today())
        else emptyList()

    /**
     * @param name The letter to ask for. Type: String
     * @return Unit
     */
    @VisibleForTesting
    internal fun askLetter(name: String) {
        hidePhrase()
        findViewById<TextView>(R.id.memorizeWhereTextView).setText(R.string.memorize_letter)
        nowTextView.text = name
        helpTextView.setText(R.string.memorize_letter_help)
    }

    /**
     * @param name The letter that didn't come. Type: String
     * @return Unit
     */
    @VisibleForTesting
    internal fun showLetter(name: String) {
        letterMemory.onHelped(name)
        showNote(noteNames.indexOf(listOf(name)))
    }

    /**
     * @param name The letter asked for. Type: String
     * @param midi Note heard. Type: Int
     * @param afterMillis How long after the letter appeared; a note heard at once was ringing already. Type: Long
     * @return Whether it is that note, wherever it was played. Type: Boolean
     */
    @VisibleForTesting
    internal fun onLetterHeard(name: String, midi: Int, afterMillis: Long): Boolean {
        if (afterMillis < STILL_RINGING_MILLIS) return false
        val note = song.notes[noteNames.indexOf(listOf(name))]
        return NoteMapper.midiNumberOf(note.expectedFrequencyHz(song.tuning))?.let { (midi - it) % SEMITONES_PER_OCTAVE == 0 } == true
    }

    /** The phrase has been heard and sung; now it is the player's turn. */
    @VisibleForTesting
    internal fun onHeard() {
        drill.onHeard()
        showRound()
    }

    /**
     * @param nowMillis When the microphone opened. Type: Long
     * @return Unit
     */
    @VisibleForTesting
    internal fun beginListening(nowMillis: Long) {
        val notes = (drill.passage ?: return).notes
        stuckWatch = StuckWatch(song.excerpt(notes), nowMillis)
        shownNote = null
        shownInPhrase = 0
    }

    /**
     * @param progress How far into the phrase the player is. Type: PracticeProgress
     * @param nowMillis Now. Type: Long
     * @return Unit
     */
    @VisibleForTesting
    internal fun onProgress(progress: PracticeProgress, nowMillis: Long) {
        val passage = drill.passage ?: return
        val watch = stuckWatch ?: return
        showNotes(progress.currentNoteIndex, progress.noteCount)
        val isWithTab = drill.round == MemorizeDrill.Round.WITH_TAB
        if (isWithTab) {
            val phrase = song.excerpt(passage.notes)
            if (!progress.isComplete) tabStaffView.render(phrase, formatter.format(phrase, progress))
        } else {
            val noteToShow = watch.onProgress(progress.currentNoteIndex, nowMillis)
            if (noteToShow != null && noteToShow != shownNote) {
                shownInPhrase++
                showNote(passage.notes.first + noteToShow)
            } else if (noteToShow == null && shownNote != null) showTurn()
            shownNote = noteToShow
        }
        if (progress.isComplete) onPhrasePlayed(progress.noteCount, isHelped = !isWithTab && watch.hasHelped)
    }

    /**
     * @param noteCount Notes in the phrase. Type: Int
     * @param isHelped Whether any had to be shown. Type: Boolean
     * @return Unit
     */
    private fun onPhrasePlayed(noteCount: Int, isHelped: Boolean) {
        val isFromMemory = drill.round == MemorizeDrill.Round.WITHOUT_TAB
        if (isFromMemory) {
            notesPlayed += noteCount
            notesShown += shownInPhrase
        }
        countPlayed(noteCount)
        val outcome = drill.onPlayed(isHelped)
        if (outcome == MemorizeDrill.Outcome.KNOWN) chime(Chime.RIGHT)
        nowTextView.text = ""
        helpTextView.setText(
            when (outcome) {
                MemorizeDrill.Outcome.KNOWN -> R.string.memorize_known
                MemorizeDrill.Outcome.LOOK_ONCE -> R.string.memorize_look_once
                MemorizeDrill.Outcome.TRY_AGAIN -> R.string.memorize_try_again
                MemorizeDrill.Outcome.LATER -> R.string.memorize_later
            }
        )
        showKnown()
        save(isFinished = drill.isDone)
    }

    /**
     * @param isFinished Whether there is nothing left to play today. Type: Boolean
     * @return Unit
     */
    private fun save(isFinished: Boolean) {
        val setlist = appContainer.setlistRepository.load()
        val learned = piece().withMemorized(drill.known, isEveryPhrase = isFinished && drill.knowsEveryPhrase)
        appContainer.setlistRepository.save(setlist.update(learned))
        if (!isFinished || notesPlayed == 0) return
        val dayBefore = appContainer.dailySet()
        val hitCount = notesPlayed - notesShown
        appContainer.practiceResultsRepository.record(
            PracticeResult(
                exerciseTitle = title + PracticeResult.MEMORIZED_SUFFIX, practiceMode = PracticeMode.WAIT,
                scorePercent = PERCENT * hitCount / notesPlayed, hitCount = hitCount, missCount = notesShown,
                completedAtMillis = appContainer.clock.currentTimeMillis()
            )
        )
        appContainer.dailyStepSince(dayBefore)
    }

    /** Says what this is, or where the player left it, before anything starts. */
    private fun showReady() {
        startButton.setText(R.string.practice_start)
        startButton.setIconResource(R.drawable.ic_play)
        hidePhrase()
        showKnown()
        showNow(R.string.memorize_title, R.string.memorize_intro)
        showWhere()
    }

    /** Sets the screen up for what the player does now. */
    @VisibleForTesting
    internal fun showRound() {
        val passage = drill.passage ?: return
        hidePhrase()
        showKnown()
        showWhere()
        when (drill.round) {
            MemorizeDrill.Round.HEAR -> showNow(R.string.memorize_listen, R.string.memorize_listen_help)
            MemorizeDrill.Round.WITHOUT_TAB -> {
                showTurn()
                showNotes(0, passage.notes.count())
            }
            MemorizeDrill.Round.WITH_TAB -> {
                showNow(R.string.memorize_look, R.string.memorize_look_help)
                showNotes(0, passage.notes.count())
                val phrase = song.excerpt(passage.notes)
                tabStaffView.render(phrase, formatter.format(phrase, PracticeProgress(0, phrase.noteCount, 0, 0, PitchReading.SILENT)))
                findViewById<View>(R.id.memorizeTabCard).isVisible = true
            }
        }
    }

    /**
     * Ends with what the player knows now. With phrases missing it is enough
     * for today and the day goes on; the whole song comes once all are known.
     */
    @VisibleForTesting
    internal fun showEnd() {
        hidePhrase()
        drillJob = null
        if (drill.knowsEveryPhrase) chime(Chime.ALL_DONE)
        nowTextView.text = getString(R.string.memorize_open_known, drill.knownPhraseCount, drill.phraseCount)
        helpTextView.setText(
            when {
                drill.knowsEverything -> R.string.memorize_all
                drill.knowsEveryPhrase -> R.string.memorize_enough_pairs
                drill.knownPhraseCount == 0 -> R.string.memorize_enough_none
                else -> R.string.memorize_enough
            }
        )
        for (id in listOf(R.id.memorizeWhereTextView, R.id.memorizeKnownTextView)) findViewById<View>(id).isVisible = false
        val day = appContainer.dailySet()
        val nextPart = day.next
        val nextName = if (nextPart == null) getString(R.string.daily_done_button) else getString(R.string.daily_next, DailyTexts.nameOf(resources, day, nextPart))
        val goOn = { leaveFor(nextPart?.let { DailyTexts.intentFor(this, day, it) }) }
        val leftButton = findViewById<MaterialButton>(R.id.memorizeHearButton)
        val rightButton = findViewById<MaterialButton>(R.id.memorizeWithTabButton)
        leftButton.icon = null
        rightButton.isVisible = !drill.knowsEverything
        if (drill.knowsEverything) {
            bindButton(startButton, getString(R.string.memorize_play_whole), ::playWhole)
            bindButton(leftButton, nextName, goOn)
        } else {
            bindButton(startButton, nextName, goOn)
            bindButton(leftButton, getString(R.string.memorize_keep)) {
                startActivity(intentFor(this, title))
                finish()
            }
            bindButton(rightButton, getString(R.string.memorize_play_whole), ::playWhole)
        }
        startButton.setIconResource(if (nextPart == null && !drill.knowsEverything) R.drawable.ic_check_circle else R.drawable.ic_play)
    }

    /**
     * @param button One of the buttons at the end. Type: MaterialButton
     * @param label What it says. Type: String
     * @param onClick What it does. Type: () -> Unit
     * @return Unit
     */
    private fun bindButton(button: MaterialButton, label: String, onClick: () -> Unit) {
        button.text = label
        button.setOnClickListener { onClick() }
    }

    /** Plays the whole song at the step it is at. */
    private fun playWhole() = leaveFor(PracticeActivity.intentToShow(this, title))

    /**
     * This screen opens from Home, a run's end card or the practice screen;
     * whatever comes next goes back to Home from there.
     *
     * @param next What to open, or null for Home itself. Type: Intent?
     * @return Unit
     */
    private fun leaveFor(next: Intent?) {
        val home = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        startActivities(listOfNotNull(home, next).toTypedArray())
        finish()
    }

    /** Says it is the player's turn, giving nothing away. */
    private fun showTurn() =
        showNow(R.string.memorize_now_you, if (drill.passage?.isPair == true) R.string.memorize_pair_help else R.string.memorize_now_you_help)

    /** Says which phrase this is. */
    private fun showWhere() {
        val number = drill.phraseNumber
        findViewById<TextView>(R.id.memorizeWhereTextView).text =
            if (number == null) getString(R.string.memorize_pair) else getString(R.string.memorize_phrase, number, drill.phraseCount)
    }

    /** Says how many phrases the player knows. */
    private fun showKnown() {
        findViewById<TextView>(R.id.memorizeKnownTextView).text = getString(R.string.memorize_open_known, drill.knownPhraseCount, drill.phraseCount)
    }

    /**
     * @param now What is happening, in a word or two. Type: Int
     * @param help What to do. Type: Int
     * @return Unit
     */
    private fun showNow(@StringRes now: Int, @StringRes help: Int) {
        nowTextView.setText(now)
        nowTextView.contentDescription = null
        helpTextView.setText(help)
    }

    /**
     * @param noteIndex Note of the song to give away: its name and its place. Type: Int
     * @return Unit
     */
    private fun showNote(noteIndex: Int) {
        nowTextView.text = noteNameText.of(noteNames[noteIndex])
        nowTextView.contentDescription = noteNameText.inWords(noteNames[noteIndex])
        helpTextView.text = LatinNoteNames.inText(this, NotePlaceTexts.placeOf(resources, song.notes[noteIndex], song.tuning))
    }

    /**
     * @param played Notes of the phrase played so far. Type: Int
     * @param count Notes it has. Type: Int
     * @return Unit
     */
    private fun showNotes(played: Int, count: Int) {
        findViewById<View>(R.id.memorizeNotesGroup).visibility = View.VISIBLE
        findViewById<TextView>(R.id.memorizeNotesTextView).text = getString(R.string.memorize_notes, played, count)
        findViewById<LinearProgressIndicator>(R.id.memorizeNotesIndicator).apply {
            max = count
            setProgressCompat(played, played > 0)
        }
    }

    /** Takes away the tab and the count of a phrase; the count keeps its room, so nothing jumps. */
    private fun hidePhrase() {
        findViewById<View>(R.id.memorizeTabCard).isVisible = false
        findViewById<View>(R.id.memorizeNotesGroup).visibility = View.INVISIBLE
    }

    /** @return Local day number of now. Type: Long */
    private fun today(): Long = LocalDay.of(appContainer.clock.currentTimeMillis())

    companion object {
        private const val EXTRA_TITLE = "title"
        private const val PERCENT = 100
        private const val SEMITONES_PER_OCTAVE = 12
        private const val MILLIS_PER_MINUTE = 60_000.0

        /** Time to see "Now you" and put the hands in place. */
        private const val GET_READY_MILLIS = 1_500L
        private const val READ_IT_MILLIS = 1_500L
        private const val SHORTEST_SINGING_MILLIS = 2_500L
        private const val LONGEST_SINGING_MILLIS = 8_000L
        private const val STILL_RINGING_MILLIS = 600L
        private const val LETTER_PATIENCE_MILLIS = 8_000L

        /**
         * @param context Context used to build the intent. Type: Context
         * @param title Title of the song in the player's list. Type: String
         * @return Opens it to be memorized. Type: Intent
         */
        fun intentFor(context: Context, title: String): Intent = Intent(context, MemorizeActivity::class.java).putExtra(EXTRA_TITLE, title)
    }
}
