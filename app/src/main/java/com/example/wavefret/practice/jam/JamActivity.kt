package com.example.wavefret.practice.jam

import android.Manifest
import android.animation.ArgbEvaluator
import android.animation.ObjectAnimator
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.TypedValue
import android.view.Choreographer
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.annotation.VisibleForTesting
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.lifecycle.lifecycleScope
import com.example.wavefret.AppContainer
import com.example.wavefret.R
import com.example.wavefret.common.audio.AudioRecordPcmSource
import com.example.wavefret.common.audio.CaptureClock
import com.example.wavefret.common.audio.MusicStream
import com.example.wavefret.common.audio.OutputRoute
import com.example.wavefret.common.music.DailyTuningCheck
import com.example.wavefret.common.music.LatinNoteNames
import com.example.wavefret.common.player.ExperiencePreference
import com.example.wavefret.common.player.PlayerExperience
import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.common.ui.WaveFretActivity
import com.example.wavefret.common.ui.applySystemBarPadding
import com.example.wavefret.common.ui.showMicrophonePermissionNeeded
import com.example.wavefret.practice.daily.DailySet
import com.example.wavefret.practice.daily.DailyStep
import com.example.wavefret.practice.daily.DailyTexts
import com.example.wavefret.practice.hands.HandCardGate
import com.example.wavefret.practice.hands.HandNeeds
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult
import com.example.wavefret.practice.reminder.HabitActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.color.MaterialColors
import com.google.android.material.progressindicator.LinearProgressIndicator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The jam. Plucking the open E starts a band; from then on the bass, not
 * the screen, moves things along, until the recap a few minutes later.
 *
 * Android framework glue: it carries sound between the phone and the
 * tested [JamSession] and shows its [JamFrame]s. Verified on-device.
 */
class JamActivity : WaveFretActivity() {

    private val appContainer = AppContainer(this)

    private lateinit var rootView: View
    /** The string plucked before the answer may still be ringing. */
    private var hasJustAnswered = false
    private lateinit var placementGroup: View
    private lateinit var startGroup: View
    private lateinit var playGroup: View
    private lateinit var recapGroup: View
    private lateinit var startBodyTextView: TextView
    private lateinit var labelTextView: TextView
    private lateinit var promptTextView: TextView
    private lateinit var tipTextView: TextView
    private lateinit var runTextView: TextView
    private lateinit var riffView: RiffView
    private lateinit var bandView: BandView
    private lateinit var progressIndicator: LinearProgressIndicator

    private var microphoneJob: Job? = null

    /** Whether the bass is being listened to. Type: Boolean */
    @get:VisibleForTesting
    internal val isListening: Boolean get() = microphoneJob != null
    private lateinit var handCardGate: HandCardGate
    private var bandJob: Job? = null
    @Volatile private var setsEnded = 0
    private var hasAskedForMicrophone = false

    @Volatile private var session: JamSession? = null
    @Volatile private var music: MusicStream? = null
    private var shownTurn: Turn? = null
    private var shownPrompt: JamPrompt? = null
    private var focusRequest: AudioFocusRequest? = null

    private val requestMicrophonePermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) startListening() else showMicrophonePermissionNeeded(rootView, R.string.jam_permission_needed)
    }

    private val drawFrame = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            val seconds = music?.secondsAt(System.nanoTime())
            if (seconds != null) session?.frameAt(seconds)?.let(::showFrame)
            if (bandJob != null) Choreographer.getInstance().postFrameCallback(this)
        }
    }

    /**
     * @param savedInstanceState Previously saved state, or null on first creation. Type: Bundle?
     * @return Unit
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_jam)
        for (id in listOf(R.id.jamStartTitleTextView, R.id.jamRecapBodyTextView, R.id.jamRecapHintTextView)) LatinNoteNames.showIn(findViewById(id))
        handCardGate = HandCardGate(this, hasOffered = savedInstanceState != null)
        rootView = findViewById(R.id.jamRoot)
        rootView.applySystemBarPadding(applyTop = true, applyBottom = true)
        placementGroup = findViewById(R.id.jamPlacementGroup)
        startGroup = findViewById(R.id.jamStartGroup)
        playGroup = findViewById(R.id.jamPlayGroup)
        recapGroup = findViewById(R.id.jamRecapGroup)
        findViewById<View>(R.id.jamRecapMineralsButton).setOnClickListener { startActivity(Intent(this, MineralsActivity::class.java)) }
        startBodyTextView = findViewById(R.id.jamStartBodyTextView)
        labelTextView = findViewById(R.id.jamLabelTextView)
        promptTextView = findViewById(R.id.jamPromptTextView)
        tipTextView = findViewById(R.id.jamTipTextView)
        runTextView = findViewById(R.id.jamRunTextView)
        riffView = findViewById(R.id.jamRiffView)
        bandView = findViewById(R.id.jamBandView)
        progressIndicator = findViewById<LinearProgressIndicator>(R.id.jamProgressIndicator).apply { max = JamConductor.CARDS }

        mapOf(
            R.id.jamPlacementNewButton to PlayerExperience.NEW,
            R.id.jamPlacementSongsButton to PlayerExperience.KNOWS_SONGS,
            R.id.jamPlacementYearsButton to PlayerExperience.PLAYED_FOR_YEARS
        ).forEach { (buttonId, experience) -> findViewById<View>(buttonId).setOnClickListener { placePlayer(experience) } }
        findViewById<View>(R.id.jamRecapTooEasyButton).setOnClickListener { adjustLevel(isTooEasy = true) }
        findViewById<View>(R.id.jamRecapTooHardButton).setOnClickListener { adjustLevel(isTooEasy = false) }
        show(if (appContainer.jamProfileRepository.hasMetThePlayer()) startGroup else placementGroup)

        findViewById<View>(R.id.jamCloseButton).setOnClickListener { finish() }
        findViewById<View>(R.id.jamRecapDoneButton).setOnClickListener { finish() }
        findViewById<View>(R.id.jamRecapHabitButton).setOnClickListener { startActivity(Intent(this, HabitActivity::class.java)) }
        findViewById<View>(R.id.jamStartAnywayButton).setOnClickListener { startBand() }
        findViewById<View>(R.id.jamTunerButton).setOnClickListener {
            startActivity(Intent().setClassName(this, DailyTuningCheck.TUNER_ACTIVITY))
        }
    }

    /**
     * Turning the phone doesn't stop the music, so the screen adapts in place.
     *
     * @param newConfig The new shape of the screen. Type: Configuration
     * @return Unit
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        promptTextView.setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.jam_prompt_text))
        promptTextView.updateLayoutParams { height = resources.getDimensionPixelSize(R.dimen.jam_prompt_height) }
        labelTextView.updateLayoutParams<ViewGroup.MarginLayoutParams> { topMargin = resources.getDimensionPixelSize(R.dimen.jam_label_margin) }
    }

    /**
     * @return Unit
     */
    override fun onResume() {
        super.onResume()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        listenForTheBass()
    }

    /**
     * Nothing listens while the first question is open, so no string can
     * start the band before it is answered.
     *
     * @return Unit
     */
    private fun listenForTheBass() {
        if (placementGroup.isVisible || handCardGate.open(HandNeeds.OF_THE_JAM)) return
        if (!appContainer.microphonePermissionManager.needsPermissionRequest()) {
            startListening()
        } else if (!hasAskedForMicrophone) {
            // Once per visit: the answer itself brings the screen back here, and asking again would never end.
            hasAskedForMicrophone = true
            requestMicrophonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    /**
     * Silences the band and frees the microphone at once; a set cut short
     * still counts towards the level.
     *
     * @return Unit
     */
    override fun onPause() {
        super.onPause()
        microphoneJob?.cancel()
        microphoneJob = null
        session?.let { appContainer.jamProfileRepository.save(it.profile()) }
        if (bandJob != null) {
            stopBand()
            show(startGroup)
        }
    }

    /**
     * Listens from the moment the screen opens: first for the open E that
     * starts the band, then for the player's riffs.
     *
     * @return Unit
     */
    private fun startListening() {
        if (microphoneJob != null) return
        microphoneJob = lifecycleScope.launch(Dispatchers.Default) {
            val captureClock = CaptureClock(SAMPLE_RATE_HZ)
            val tuneUpListener = BassListener(SAMPLE_RATE_HZ)
            val tuneUpWatch = TuneUpWatch(needsQuietFirst = hasJustAnswered || intent.getBooleanExtra(EXTRA_FOLLOWS_PLAYING, false)) { setsEnded }
            AudioRecordPcmSource(SAMPLE_RATE_HZ, BassListener.SAMPLES_PER_READING, phoneMicrophone()).audioBufferStream().collect { samples ->
                val recordedAtNanos = captureClock.onSamples(samples.size, System.nanoTime())
                val playing = session
                if (playing != null) {
                    music?.secondsAt(recordedAtNanos)?.let { playing.hear(samples, it) }
                } else {
                    tuneUpListener.hear(samples, recordedAtNanos / NANOS_PER_SECOND)
                    val tuneUp = tuneUpWatch.onPitch(tuneUpListener.pitchHz())
                    if (tuneUp != TuneUp.Waiting) withContext(Dispatchers.Main) { onTuneUp(tuneUp) }
                }
            }
        }
    }

    /**
     * With a headset plugged in, the system would listen through the headset
     * instead, next to the player's mouth and far from the bass.
     *
     * @return The phone's own microphone, or null if it isn't listed. Type: AudioDeviceInfo?
     */
    private fun phoneMicrophone(): AudioDeviceInfo? = getSystemService(AudioManager::class.java)
        .getDevices(AudioManager.GET_DEVICES_INPUTS).firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC }

    /**
     * @param tuneUp What the pluck showed. Type: TuneUp
     * @return Unit
     */
    @VisibleForTesting
    internal fun onTuneUp(tuneUp: TuneUp) {
        if (placementGroup.isVisible || (recapGroup.isVisible && !canReplay)) return
        if (tuneUp == TuneUp.Ready) startBand() else if (startGroup.isVisible) showTuneUp(tuneUp)
    }

    /**
     * @param tuneUp What the pluck showed. Type: TuneUp
     * @return Unit
     */
    @VisibleForTesting
    internal fun showTuneUp(tuneUp: TuneUp) {
        @StringRes val message = when (tuneUp) {
            is TuneUp.OutOfTune -> if (tuneUp.isLow) R.string.jam_start_low else R.string.jam_start_high
            TuneUp.OtherString -> R.string.jam_start_other_string
            TuneUp.Ready, TuneUp.Waiting -> R.string.jam_start_body
        }
        startBodyTextView.text = LatinNoteNames.inText(this, getString(message))
    }

    /**
     * Plays one set from the first beat to the last chord.
     *
     * @return Unit
     */
    private fun startBand() {
        if (bandJob != null) return
        requestAudioFocus()
        val newMusic = MusicStream(SAMPLE_RATE_HZ, BUFFER_SECONDS)
        music = newMusic
        shownTurn = null
        shownPrompt = null
        show(playGroup)
        bandJob = lifecycleScope.launch {
            // Making the band's instruments takes a moment, so it is not done on the main thread.
            val newSession = withContext(Dispatchers.Default) {
                JamSession(appContainer.jamProfileRepository.load(), OutputRoute.current(this@JamActivity), SAMPLE_RATE_HZ)
            }
            session = newSession
            val isHeardToTheEnd = withContext(Dispatchers.Default) {
                newSession.playInto(newMusic::write).also { if (it) newMusic.awaitPlayedOut() }
            }
            if (isHeardToTheEnd) finishSet(newSession) else giveUpSet(newSession)
        }
        Choreographer.getInstance().postFrameCallback(drawFrame)
    }

    /**
     * @param finished The set just played. Type: JamSession
     * @return Unit
     */
    private fun finishSet(finished: JamSession) {
        val recap = finished.recap()
        val profile = finished.profile()
        appContainer.jamProfileRepository.save(profile)
        val dayBefore = appContainer.dailySet()
        if (!recap.isAbandoned) {
            appContainer.practiceResultsRepository.record(
                PracticeResult(
                    exerciseTitle = DailySet.JAM_TITLE,
                    practiceMode = PracticeMode.TEMPO,
                    scorePercent = recap.hitPercent,
                    hitCount = recap.hits,
                    missCount = finished.missCount,
                    completedAtMillis = appContainer.clock.currentTimeMillis()
                )
            )
        }
        stopBand(isRecorded = !recap.isAbandoned)
        showRecap(recap, profile.setsPlayed, appContainer.dailyStepSince(dayBefore))
    }

    /**
     * The speaker went away in the middle of a set: what was played counts,
     * and the player can start again.
     *
     * @param interrupted The set. Type: JamSession
     * @return Unit
     */
    private fun giveUpSet(interrupted: JamSession) {
        appContainer.jamProfileRepository.save(interrupted.profile())
        stopBand()
        show(startGroup)
        startBodyTextView.text = LatinNoteNames.inText(this, getString(R.string.jam_sound_stopped))
    }

    /**
     * @param isRecorded Whether the set was kept as a finished run; if not, its right notes still count for the day. Type: Boolean
     * @return Unit
     */
    private fun stopBand(isRecorded: Boolean = false) {
        if (!isRecorded) session?.let { countPlayed(it.recap().hits) }
        bandJob?.cancel()
        bandJob = null
        music?.close()
        music = null
        // In this order: a microphone that no longer sees the set must already know that it ended.
        setsEnded++
        session = null
        rootView.setBackgroundColor(colorOf(com.google.android.material.R.attr.colorSurface))
        releaseAudioFocus()
    }

    /**
     * @param frame What is happening right now. Type: JamFrame
     * @return Unit
     */
    @VisibleForTesting
    internal fun showFrame(frame: JamFrame) {
        if (!playGroup.isVisible) show(playGroup)
        riffView.show(frame, SystemClock.uptimeMillis())
        bandView.show(frame)
        if (frame.turn !== shownTurn) showTurn(frame.turn)
        val prompt = JamPrompt.of(frame)
        if (prompt != shownPrompt) {
            shownPrompt = prompt
            promptTextView.text = when (prompt) {
                JamPrompt.Listen -> getString(R.string.jam_prompt_listen)
                JamPrompt.Play -> getString(R.string.jam_prompt_play)
                is JamPrompt.CountIn -> prompt.beats.toString()
            }
        }
        val run = if (frame.run > 0) resources.getQuantityString(R.plurals.jam_run, frame.run, frame.run) else ""
        if (runTextView.text.toString() != run) runTextView.text = run
    }

    /**
     * Changes the whole screen's colour with whose turn it is, so it shows
     * even out of the corner of an eye.
     *
     * @param turn The turn that just started. Type: Turn
     * @return Unit
     */
    private fun showTurn(turn: Turn) {
        shownTurn = turn
        // Only a note call names notes; elsewhere "A" may be a word
        val label = JamTexts.labelOf(resources, turn)
        labelTextView.text = if (turn.riff.isNoteCall) LatinNoteNames.inText(this, label) else label
        tipTextView.setText(JamTexts.hintFor(turn))
        progressIndicator.setProgressCompat(turn.card, true)
        progressIndicator.contentDescription = getString(R.string.jam_progress_description, turn.card, JamConductor.CARDS)
        val stage = colorOf(
            when (turn.phase) {
                TurnPhase.LISTEN -> com.google.android.material.R.attr.colorSurface
                TurnPhase.GET_READY -> com.google.android.material.R.attr.colorTertiaryContainer
                TurnPhase.PLAY -> com.google.android.material.R.attr.colorPrimaryContainer
            }
        )
        ObjectAnimator.ofObject(rootView, "backgroundColor", ArgbEvaluator(), currentStage(), stage).setDuration(STAGE_CHANGE_MILLIS).start()
        stageColor = stage
    }

    private var stageColor: Int? = null

    /** @return The screen's colour now. Type: Int */
    private fun currentStage(): Int = stageColor ?: colorOf(com.google.android.material.R.attr.colorSurface)

    /**
     * @param recap How the set went. Type: JamRecap
     * @param setsPlayed Sets finished so far, this one included. Type: Int
     * @param dailyStep What the set changed about the day, if anything. Type: DailyStep?
     * @return Unit
     */
    @VisibleForTesting
    internal fun showRecap(recap: JamRecap, setsPlayed: Int = 0, dailyStep: DailyStep? = null) {
        stageColor = null
        show(recapGroup)
        findViewById<TextView>(R.id.jamRecapHeadlineTextView).setText(JamTexts.headlineFor(recap.mood))
        findViewById<View>(R.id.jamRecapBodyTextView).isVisible = recap.isAbandoned
        findViewById<View>(R.id.jamRecapStatsGroup).isVisible = !recap.isAbandoned
        showStat(R.id.jamRecapRunStat, recap.bestRun.toString(), if (recap.isRecordRun) R.string.jam_recap_run_record else R.string.jam_recap_run)
        showStat(R.id.jamRecapNailedStat, recap.nailed.size.toString(), R.string.jam_recap_nailed)
        showStat(R.id.jamRecapPocketStat, getString(R.string.jam_recap_percent, recap.pocketPercent), R.string.jam_recap_pocket)
        // Offered once, while the first set is still ringing.
        findViewById<View>(R.id.jamRecapHabitButton).isVisible = setsPlayed == 1 && !recap.isAbandoned
        showLevel(recap)
        offerAdjusting(recap)
        showNailedRiffs(recap.nailed)
        showDay(dailyStep)
    }

    /**
     * After the set that finishes the day the band stops offering more, so
     * tomorrow starts fresh; a set played first leads on to the rest.
     *
     * @param step What the set changed about the day, if anything. Type: DailyStep?
     * @return Unit
     */
    private fun showDay(step: DailyStep?) {
        val nextPart = step?.partToOffer(playedTitle = null)
        val isDayDone = step?.isDayDone == true
        canReplay = nextPart == null && !isDayDone
        val line = step?.let { DailyTexts.lineFor(resources, it, appContainer.gigRepository.load(), LocalDay.of(appContainer.clock.currentTimeMillis()), appContainer.setlistRepository.load().ready.size) }
        findViewById<TextView>(R.id.jamRecapDailyTextView).apply {
            isVisible = line != null
            text = line
        }
        findViewById<View>(R.id.jamRecapHintTextView).isVisible = canReplay
        findViewById<View>(R.id.jamRecapDoneButton).isVisible = !isDayDone
        findViewById<MaterialButton>(R.id.jamRecapAgainButton).apply {
            text = when {
                isDayDone -> getString(R.string.daily_done_button)
                step != null && nextPart != null -> getString(R.string.daily_next, DailyTexts.nameOf(resources, step.after, nextPart))
                else -> getString(R.string.jam_recap_again)
            }
            setIconResource(if (isDayDone) R.drawable.ic_check_circle else R.drawable.ic_play)
            setOnClickListener {
                if (canReplay) startBand() else {
                    if (step != null && nextPart != null) startActivity(DailyTexts.intentFor(this@JamActivity, step.after, nextPart))
                    finish()
                }
            }
        }
    }

    /** Whether the end card offers another set, by button or by plucking the open E. */
    private var canReplay = true

    /**
     * @param statId Which number. Type: Int
     * @param value It. Type: String
     * @param label What it counts. Type: Int
     * @return Unit
     */
    private fun showStat(statId: Int, value: String, @StringRes label: Int) {
        val statView = findViewById<View>(statId)
        statView.findViewById<TextView>(R.id.jamStatValueTextView).text = value
        statView.findViewById<TextView>(R.id.jamStatLabelTextView).setText(label)
    }

    /**
     * @param recap How the set went. Type: JamRecap
     * @return Unit
     */
    private fun showLevel(recap: JamRecap) {
        val minerals = recap.minerals
        val current = minerals.current
        val newSkill = recap.newSkill?.let { getString(JamTexts.nameOf(it)) }
        val newMineral = recap.newMineral?.let { getString(JamTexts.nameOf(it)) }
        findViewById<TextView>(R.id.jamRecapUnlockedTextView).apply {
            isVisible = newMineral != null || recap.foundTheLevel
            text = if (newMineral == null) getString(R.string.jam_recap_placed) else if (newSkill == null) getString(R.string.jam_recap_new_mineral, newMineral) else getString(R.string.jam_recap_new_mineral_and_skill, newMineral, newSkill)
        }
        findViewById<TextView>(R.id.jamRecapLevelTextView).apply {
            text = JamTexts.placeOf(resources, minerals)
            setCompoundDrawablesRelativeWithIntrinsicBounds(MineralGem.of(this@JamActivity, current ?: Mineral.entries.last(), minerals), null, null, null)
        }
        findViewById<LinearProgressIndicator>(R.id.jamRecapLevelIndicator).setProgressCompat(if (current == null) PERCENT else minerals.percent, true)
        val next = current?.let { Mineral.entries.getOrNull(it.ordinal + 1) }
        findViewById<TextView>(R.id.jamRecapNextTextView).apply {
            isVisible = next != null || minerals.isEasedOff
            text = when {
                minerals.isEasedOff -> getString(R.string.minerals_eased_off)
                next != null -> getString(R.string.jam_recap_next, getString(JamTexts.nameOf(next)), getString(JamTexts.nameOf(next.skill)))
                else -> ""
            }
        }
    }

    /**
     * Takes the answer to the only question of the first jam.
     *
     * @param experience How long the player has played. Type: PlayerExperience
     * @return Unit
     */
    private fun placePlayer(experience: PlayerExperience) {
        ExperiencePreference(this).experience = experience
        appContainer.jamProfileRepository.save(JamProfile.startingFor(experience))
        hasJustAnswered = true
        show(startGroup)
        listenForTheBass()
    }

    /**
     * Offers another level to anyone who was heard, also when the band gave up.
     *
     * @param recap How the set went. Type: JamRecap
     * @return Unit
     */
    private fun offerAdjusting(recap: JamRecap) {
        val profile = appContainer.jamProfileRepository.load()
        val canBeHarder = !recap.isAbandoned && profile.adjusted(isTooEasy = true) != null
        val canBeEasier = profile.adjusted(isTooEasy = false) != null
        findViewById<View>(R.id.jamRecapTooEasyButton).isVisible = canBeHarder
        findViewById<View>(R.id.jamRecapTooHardButton).isVisible = canBeEasier
        findViewById<View>(R.id.jamRecapAdjustGroup).isVisible = recap.isHeard && (canBeHarder || canBeEasier)
        findViewById<View>(R.id.jamRecapAdjustedTextView).isVisible = false
    }

    /**
     * @param isTooEasy What the player said about the set. Type: Boolean
     * @return Unit
     */
    private fun adjustLevel(isTooEasy: Boolean) {
        val adjusted = appContainer.jamProfileRepository.load().adjusted(isTooEasy) ?: return
        appContainer.jamProfileRepository.save(adjusted)
        findViewById<View>(R.id.jamRecapAdjustGroup).isVisible = false
        findViewById<TextView>(R.id.jamRecapAdjustedTextView).apply {
            isVisible = true
            val level = adjusted.level.toInt()
            text = getString(R.string.jam_recap_adjusted, getString(JamTexts.nameOf(JamSkill.forLevel(level))), level)
        }
    }

    /**
     * @param nailed Riffs nailed in the set. Type: List<Turn>
     * @return Unit
     */
    private fun showNailedRiffs(nailed: List<Turn>) {
        val worthKeeping = nailed.filter { it.card > 1 && !it.riff.isNoteCall }.distinctBy { it.riff.name }
        findViewById<View>(R.id.jamRecapKeepTextView).isVisible = worthKeeping.isNotEmpty()
        val riffsGroup = findViewById<ChipGroup>(R.id.jamRecapRiffsGroup)
        riffsGroup.removeAllViews()
        worthKeeping.forEach { turn ->
            val chip = layoutInflater.inflate(R.layout.item_string_chip, riffsGroup, false) as Chip
            chip.text = turn.riff.name
            var keptTitle: String? = null
            chip.setOnCheckedChangeListener { _, isKept ->
                keptTitle = if (isKept) {
                    appContainer.importedExercisesRepository.saveBeside(turn.riff.toLesson(turn.pulse.tempoBpm)).title
                } else {
                    keptTitle?.let(appContainer.importedExercisesRepository::delete)
                    null
                }
            }
            riffsGroup.addView(chip)
        }
    }

    /**
     * @param group The only group to show. Type: View
     * @return Unit
     */
    private fun show(group: View) {
        listOf(placementGroup, startGroup, playGroup, recapGroup).forEach { it.isVisible = it === group }
        if (group !== startGroup) return
        startBodyTextView.setText(R.string.jam_start_body)
        val isPlacing = appContainer.jamProfileRepository.load().isPlacing
        findViewById<TextView>(R.id.jamStartHowTextView).setText(if (isPlacing) R.string.jam_start_placing else R.string.jam_start_how)
    }

    /**
     * Pauses other music while the band plays.
     *
     * @return Unit
     */
    private fun requestAudioFocus() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attributes).build()
        getSystemService(AudioManager::class.java).requestAudioFocus(request)
        focusRequest = request
    }

    /** @return Unit */
    private fun releaseAudioFocus() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        focusRequest?.let { getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    /**
     * @param attribute Theme colour role. Type: Int
     * @return The colour. Type: Int
     */
    private fun colorOf(attribute: Int): Int = MaterialColors.getColor(rootView, attribute)

    companion object {

        /**
         * @param context Context to open it from. Type: Context
         * @return Opens the jam after another part of the day, when a string may still be ringing. Type: Intent
         */
        fun intentAfterPlaying(context: Context): Intent = Intent(context, JamActivity::class.java).putExtra(EXTRA_FOLLOWS_PLAYING, true)

        private const val EXTRA_FOLLOWS_PLAYING = "com.example.wavefret.practice.jam.FOLLOWS_PLAYING"
        private const val SAMPLE_RATE_HZ = 44_100
        private const val BUFFER_SECONDS = 0.6
        private const val NANOS_PER_SECOND = 1e9
        private const val STAGE_CHANGE_MILLIS = 180L
        private const val PERCENT = 100

        /** Another feature's screen, so it is opened by name rather than imported. */
    }
}
