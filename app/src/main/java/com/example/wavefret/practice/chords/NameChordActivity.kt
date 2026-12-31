package com.example.wavefret.practice.chords

import android.Manifest
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.lifecycleScope
import com.example.wavefret.R
import com.example.wavefret.common.audio.BassPitchReadings
import com.example.wavefret.common.audio.ChordListener
import com.example.wavefret.common.music.LatinNoteNames
import com.example.wavefret.common.music.NoteNameText
import com.example.wavefret.common.permission.MicrophonePermissionManager
import com.example.wavefret.common.permission.SystemPermissionChecker
import com.example.wavefret.common.player.PlayedNotes
import com.example.wavefret.common.ui.WaveFretActivity
import com.example.wavefret.common.ui.applySystemBarPadding
import com.example.wavefret.common.ui.showMicrophonePermissionNeeded
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach

/**
 * Names whatever chord is played, one after another, so both hands can stay
 * on the bass. It listens from the start if it may use the microphone.
 *
 * Android framework glue around the tested [ChordListener] and [ChordNames].
 */
class NameChordActivity : WaveFretActivity() {

    private val microphonePermissionManager by lazy { MicrophonePermissionManager(SystemPermissionChecker(this)) }
    private val bassPitchReadings by lazy { BassPitchReadings() }
    private var chordListener = ChordListener(SAMPLE_RATE)
    private var listeningJob: Job? = null
    private var isWanted = true
    private var lastChord: List<Int> = emptyList()

    private lateinit var nameTextView: TextView
    private lateinit var notesTextView: TextView
    private lateinit var listenButton: MaterialButton

    private val requestMicrophonePermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) startListening() else showMicrophonePermissionNeeded(findViewById(R.id.nameChordRoot), R.string.ear_training_permission_needed)
    }

    /**
     * @param savedInstanceState Previously saved state, or null on first creation. Type: Bundle?
     * @return Unit
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_name_chord)
        findViewById<View>(R.id.nameChordRoot).applySystemBarPadding(applyTop = true, applyBottom = true)
        findViewById<MaterialToolbar>(R.id.topAppBar).apply {
            setTitle(R.string.skill_name_chord_title)
            setNavigationOnClickListener { finish() }
        }
        nameTextView = findViewById(R.id.nameChordNameTextView)
        notesTextView = findViewById(R.id.nameChordNotesTextView)
        listenButton = findViewById(R.id.nameChordListenButton)
        listenButton.setOnClickListener {
            isWanted = listeningJob == null
            when {
                !isWanted -> stopListening()
                microphonePermissionManager.needsPermissionRequest() -> requestMicrophonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                else -> startListening()
            }
        }
    }

    /** Goes on listening, unless the player stopped it. */
    override fun onResume() {
        super.onResume()
        if (isWanted && !microphonePermissionManager.needsPermissionRequest()) startListening()
    }

    /** Lets go of the microphone as soon as the screen is hidden. */
    override fun onPause() {
        super.onPause()
        stopListening()
    }

    /** Names each chord until the player stops it. */
    private fun startListening() {
        if (listeningJob != null) return
        val listener = ChordListener(bassPitchReadings.sampleRateHz).also { chordListener = it }
        listeningJob = bassPitchReadings.sound().mapNotNull(listener::onSound).flowOn(Dispatchers.Default).onEach(::showChord).launchIn(lifecycleScope)
        listenButton.setText(R.string.name_chord_stop)
        listenButton.setIconResource(R.drawable.ic_stop)
    }

    /** What was named stays on screen. */
    private fun stopListening() {
        listeningJob?.cancel()
        listeningJob = null
        listenButton.setText(R.string.name_chord_listen)
        listenButton.setIconResource(R.drawable.ic_mic)
    }

    /**
     * @param window What the microphone heard, or null for silence. Type: FloatArray?
     * @return Unit
     */
    @VisibleForTesting
    internal fun onSound(window: FloatArray?) {
        chordListener.onSound(window)?.let(::showChord)
    }

    /**
     * @param midis Notes that were played, lowest first; none if they were unclear. Type: List<Int>
     * @return Unit
     */
    @VisibleForTesting
    internal fun showChord(midis: List<Int>) {
        if (midis.isEmpty()) {
            nameTextView.setText(R.string.name_chord_unclear)
            notesTextView.setText(R.string.name_chord_unclear_body)
            return
        }
        nameTextView.text = NoteNameText(this).ofChord(ChordNames.ofSound(midis))
        val notes = ChordNames.notesOfSound(midis)
        notesTextView.text = if (notes.size == 1) getString(R.string.name_chord_one_note) else getString(R.string.name_chord_notes, LatinNoteNames.inText(this, notes.joinToString(", ")))
        // Strumming the same chord on and on is not practice
        if (notes.size > 1 && midis != lastChord) countPlayed(PlayedNotes.PER_ANSWER)
        lastChord = midis
    }

    private companion object {
        const val SAMPLE_RATE = 44_100
    }
}
