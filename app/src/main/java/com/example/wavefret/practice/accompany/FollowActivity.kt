package com.example.wavefret.practice.accompany

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.VisibleForTesting
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.wavefret.R
import com.example.wavefret.common.audio.BassPitchReadings
import com.example.wavefret.common.audio.Chime
import com.example.wavefret.common.audio.MusicStream
import com.example.wavefret.common.audio.OutputRoute
import com.example.wavefret.common.audio.PlayedNoteListener
import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.common.permission.MicrophonePermissionManager
import com.example.wavefret.common.permission.SystemPermissionChecker
import com.example.wavefret.common.ui.WaveFretActivity
import com.example.wavefret.common.ui.applySystemBarPadding
import com.example.wavefret.common.ui.showMicrophonePermissionNeeded
import com.example.wavefret.practice.NotePlaceTexts
import com.example.wavefret.practice.songimport.FretboardPositionFinder
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.progressindicator.LinearProgressIndicator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * Chords come by one per bar, as they do beside a guitarist, and the
 * player lands on each one's bass note. The next chord always shows, so
 * there is time to get there.
 *
 * Android framework glue around the tested [FollowRun]; verified on-device.
 */
class FollowActivity : WaveFretActivity() {

    private val microphonePermissionManager by lazy { MicrophonePermissionManager(SystemPermissionChecker(this)) }
    private val bassPitchReadings by lazy { BassPitchReadings() }
    private val positionFinder = FretboardPositionFinder(BassTunings.STANDARD)
    private val usesLatinNames by lazy { AccompanyPreferences(this).usesLatinNames }
    private var playingJob: Job? = null
    private var tempoBpm = 0

    @VisibleForTesting
    internal lateinit var run: FollowRun

    private lateinit var nowTextView: TextView
    private lateinit var nextTextView: TextView
    private lateinit var placeTextView: TextView
    private lateinit var statusTextView: TextView
    private lateinit var placeSwitch: MaterialSwitch
    private lateinit var startButton: MaterialButton
    private lateinit var fasterButton: MaterialButton
    private lateinit var otherChordsButton: MaterialButton

    private val requestMicrophonePermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) start() else showMicrophonePermissionNeeded(findViewById(R.id.followRoot), R.string.ear_training_permission_needed)
    }

    /**
     * @param savedInstanceState Previously saved state, or null on first creation. Type: Bundle?
     * @return Unit
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_follow)
        findViewById<View>(R.id.followRoot).applySystemBarPadding(applyTop = true, applyBottom = true)
        findViewById<MaterialToolbar>(R.id.topAppBar).apply {
            setTitle(R.string.follow_title)
            setNavigationOnClickListener { finish() }
        }
        nowTextView = findViewById(R.id.followNowTextView)
        nextTextView = findViewById(R.id.followNextTextView)
        placeTextView = findViewById(R.id.followPlaceTextView)
        statusTextView = findViewById(R.id.followStatusTextView)
        placeSwitch = findViewById(R.id.followPlaceSwitch)
        startButton = findViewById(R.id.followStartButton)
        fasterButton = findViewById(R.id.followFasterButton)
        otherChordsButton = findViewById(R.id.followOtherChordsButton)
        tempoBpm = intent.getIntExtra(EXTRA_TEMPO, 0)

        placeSwitch.setOnCheckedChangeListener { _, isChecked -> placeTextView.isVisible = isChecked }
        startButton.setOnClickListener { if (playingJob == null) requestStart() else stop() }
        fasterButton.setOnClickListener {
            tempoBpm += FASTER_BPM
            prepare(run.chords)
            requestStart()
        }
        otherChordsButton.setOnClickListener { prepare(FollowRun.longEnough(GuitarProgressions.surprise())) }
        val parsed = ChordSymbolParser().parse(intent.getStringExtra(EXTRA_CHORDS).orEmpty()) as ChordSymbolParser.Parsed.Chords
        prepare(FollowRun.longEnough(parsed.chords))
    }

    /** Stops the band and the microphone as soon as the screen is hidden. */
    override fun onPause() {
        super.onPause()
        if (playingJob != null) stop()
    }

    /**
     * @param chords Chords to follow next, one per bar. Type: List<ChordSymbol>
     * @return Unit
     */
    private fun prepare(chords: List<ChordSymbol>) {
        run = FollowRun(chords, intent.getIntExtra(EXTRA_BEATS_PER_BAR, 0), tempoBpm)
        fasterButton.isVisible = false
        otherChordsButton.isVisible = intent.getBooleanExtra(EXTRA_IS_SURPRISE, false)
        startButton.setText(R.string.follow_start)
        startButton.setIconResource(R.drawable.ic_play)
        show(0.0)
        statusTextView.text = getString(R.string.follow_ready, tempoBpm)
    }

    /** Asks for the microphone if needed, then starts. */
    private fun requestStart() {
        if (microphonePermissionManager.needsPermissionRequest()) requestMicrophonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        else start()
    }

    /** Counts one bar in, then plays the chords through once while listening. */
    private fun start() {
        if (playingJob != null) return
        run = FollowRun(run.chords, run.beatsPerBar, tempoBpm)
        fasterButton.isVisible = false
        otherChordsButton.isVisible = false
        startButton.setText(R.string.reading_stop)
        startButton.setIconResource(R.drawable.ic_stop)
        playingJob = lifecycleScope.launch {
            MusicStream(SAMPLE_RATE_HZ, BUFFER_SECONDS).use { music -> playThrough(music) }
            playingJob = null
            showResult()
        }
    }

    /**
     * @param music Where the band plays. Type: MusicStream
     * @return Unit
     */
    private suspend fun playThrough(music: MusicStream) = coroutineScope {
        val band = FollowBand(run, isOnSpeaker = OutputRoute.current(this@FollowActivity) == OutputRoute.SPEAKER, SAMPLE_RATE_HZ)
        val playing = launch(Dispatchers.Default) {
            for (bar in 0..run.chords.size) if (!music.write(band.bar(bar))) return@launch
        }
        val playedNoteListener = PlayedNoteListener()
        val listening = bassPitchReadings.pitches().onEach { frequencyHz ->
            val midiNumber = playedNoteListener.onPitch(frequencyHz) ?: return@onEach
            val seconds = music.secondsAt(System.nanoTime()) ?: return@onEach
            run.onNote(midiNumber, seconds - HEARING_SECONDS)
        }.launchIn(this)
        while (true) {
            val seconds = music.secondsAt(System.nanoTime()) ?: 0.0
            if (run.isOver(seconds)) break
            show(seconds)
            delay(FRAME_MILLIS)
        }
        listening.cancel()
        playing.cancel()
    }

    /** Stops halfway, with nothing to say about it. */
    private fun stop() {
        playingJob?.cancel()
        playingJob = null
        prepare(run.chords)
    }

    /**
     * @param seconds Time since the count-in began. Type: Double
     * @return Unit
     */
    @VisibleForTesting
    internal fun show(seconds: Double) {
        val bar = run.barAt(seconds)
        val now = run.chords[bar ?: 0]
        nowTextView.text = if (bar == null) run.countAt(seconds).toString() else now.name(usesLatinNames)
        val color = if (bar != null && run.wasCaught(bar) == true) com.google.android.material.R.attr.colorSecondary else com.google.android.material.R.attr.colorOnSurface
        nowTextView.setTextColor(MaterialColors.getColor(nowTextView, color))
        val next = if (bar == null) now else run.chords.getOrNull(bar + 1)
        nextTextView.text = if (next == null) getString(R.string.follow_last) else getString(R.string.follow_next, next.name(usesLatinNames))
        placeTextView.text = placeOf(now)
        placeTextView.isVisible = placeSwitch.isChecked
        statusTextView.text = getString(R.string.follow_caught, run.caughtCount, run.changeCount)
        findViewById<LinearProgressIndicator>(R.id.followProgressIndicator).progress = (seconds / run.totalSeconds * PERCENT).toInt()
    }

    /**
     * @param chord A chord. Type: ChordSymbol
     * @return Where its bass note is nearest the open strings. Type: String
     */
    private fun placeOf(chord: ChordSymbol): String {
        val lowest = positionFinder.openStringMidiNumbers().first()
        val midiNumber = lowest + (chord.bassPitchClass - lowest).mod(PITCH_CLASSES)
        return NotePlaceTexts.shortNameOf(resources, positionFinder.positionFor(midiNumber, previousNote = null), BassTunings.STANDARD)
    }

    /** Says how many changes were caught and offers what helps most next. */
    @VisibleForTesting
    internal fun showResult() {
        val share = run.caughtCount.toDouble() / run.changeCount
        if (share >= READY_SHARE) chime(Chime.ALL_DONE)
        statusTextView.text = listOf(
            getString(R.string.follow_caught, run.caughtCount, run.changeCount),
            getString(
                when {
                    share >= READY_SHARE && placeSwitch.isChecked -> R.string.follow_result_hide_places
                    share >= READY_SHARE -> R.string.follow_result_ready
                    share >= HALF -> R.string.follow_result_close
                    else -> R.string.follow_result_early
                }
            )
        ).joinToString("\n")
        fasterButton.isVisible = share >= READY_SHARE
        otherChordsButton.isVisible = intent.getBooleanExtra(EXTRA_IS_SURPRISE, false)
        startButton.setText(R.string.follow_again)
        startButton.setIconResource(R.drawable.ic_replay)
    }

    companion object {
        private const val EXTRA_CHORDS = "com.example.wavefret.practice.accompany.CHORDS"
        private const val EXTRA_BEATS_PER_BAR = "com.example.wavefret.practice.accompany.BEATS_PER_BAR"
        private const val EXTRA_TEMPO = "com.example.wavefret.practice.accompany.TEMPO"
        private const val EXTRA_IS_SURPRISE = "com.example.wavefret.practice.accompany.IS_SURPRISE"
        private const val SAMPLE_RATE_HZ = 44_100
        private const val BUFFER_SECONDS = 0.3

        /** How long after its pluck a note is recognised. */
        private const val HEARING_SECONDS = 0.2
        private const val FRAME_MILLIS = 30L
        private const val FASTER_BPM = 10
        private const val PERCENT = 100
        private const val PITCH_CLASSES = 12
        private const val READY_SHARE = 0.9
        private const val HALF = 0.5

        /**
         * @param context Context starting the screen. Type: Context
         * @param chords Chords as they sound, one per bar. Type: List<ChordSymbol>
         * @param beatsPerBar Beats in a bar. Type: Int
         * @param tempoBpm Speed. Type: Int
         * @param isSurprise Whether other chords can be asked for. Type: Boolean
         * @return An intent that opens it. Type: Intent
         */
        fun intentFor(context: Context, chords: List<ChordSymbol>, beatsPerBar: Int, tempoBpm: Int, isSurprise: Boolean): Intent =
            Intent(context, FollowActivity::class.java)
                .putExtra(EXTRA_CHORDS, chords.joinToString(" ") { it.name(latin = false) })
                .putExtra(EXTRA_BEATS_PER_BAR, beatsPerBar)
                .putExtra(EXTRA_TEMPO, tempoBpm)
                .putExtra(EXTRA_IS_SURPRISE, isSurprise)
    }
}
