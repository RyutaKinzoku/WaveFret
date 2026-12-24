package com.example.wavefret

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.core.view.isVisible
import com.example.wavefret.common.ui.WaveFretActivity
import com.example.wavefret.common.ui.applySystemBarPadding
import com.example.wavefret.eartraining.EarTrainingActivity
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.SongLibraryActivity
import com.example.wavefret.practice.jam.JamActivity
import com.example.wavefret.practice.jam.JamSkill
import com.example.wavefret.practice.jam.JamTexts
import com.example.wavefret.practice.labelResourceFor
import com.example.wavefret.practice.progression.DifficultyScorer
import com.example.wavefret.practice.progression.PracticeStats
import com.example.wavefret.practice.progression.PracticeStatsCalculator
import com.example.wavefret.practice.reminder.HabitActivity
import com.example.wavefret.practice.showpiece.Setlist
import com.example.wavefret.practice.showpiece.SetlistActivity
import com.example.wavefret.practice.showpiece.ShowStep
import com.example.wavefret.recording.RecorderActivity
import com.example.wavefret.settings.SettingsActivity
import com.example.wavefret.tuner.TunerActivity
import com.google.android.material.card.MaterialCardView
import com.google.android.material.progressindicator.LinearProgressIndicator
import java.text.NumberFormat
import java.util.TimeZone

/**
 * Home: one tap from music. The jam is the primary action in the thumb
 * zone; above it are progress at a glance (streak, runs this week,
 * mastery), the next lesson, the player's songs and the tools.
 *
 * Android framework glue — the numbers come from the tested
 * [PracticeStatsCalculator] and [com.example.wavefret.practice.progression.ExerciseProgression]
 * — so it is verified manually on-device.
 */
class MainActivity : WaveFretActivity() {

    private val appContainer = AppContainer(this)
    private val practiceStatsCalculator by lazy { PracticeStatsCalculator(appContainer.exerciseProgression) }
    private val difficultyScorer = DifficultyScorer()

    private lateinit var greetingTextView: TextView
    private lateinit var streakValueTextView: TextView
    private lateinit var weekValueTextView: TextView
    private lateinit var masteredValueTextView: TextView
    private lateinit var masteryProgressIndicator: LinearProgressIndicator
    private lateinit var continueLabelTextView: TextView
    private lateinit var continueTitleTextView: TextView
    private lateinit var continueDetailTextView: TextView
    private lateinit var practiceButton: Button

    private var recommendedExerciseTitle: String? = null

    /**
     * @param savedInstanceState Previously saved state, or null on first creation. Type: Bundle?
     * @return Unit
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        findViewById<android.view.View>(R.id.homeScrollView).applySystemBarPadding(applyTop = true, applyBottom = false)
        findViewById<android.view.View>(R.id.homeJamContainer).applySystemBarPadding(applyTop = false, applyBottom = true)

        greetingTextView = findViewById(R.id.homeGreetingTextView)
        streakValueTextView = findViewById(R.id.homeStreakValueTextView)
        weekValueTextView = findViewById(R.id.homeWeekValueTextView)
        masteredValueTextView = findViewById(R.id.homeMasteredValueTextView)
        masteryProgressIndicator = findViewById(R.id.homeMasteryProgressIndicator)
        continueLabelTextView = findViewById(R.id.homeContinueLabelTextView)
        continueTitleTextView = findViewById(R.id.homeContinueTitleTextView)
        continueDetailTextView = findViewById(R.id.homeContinueDetailTextView)
        practiceButton = findViewById(R.id.homePracticeButton)

        findViewById<Button>(R.id.homeSettingsButton).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<MaterialCardView>(R.id.homeTunerCard).setOnClickListener {
            startActivity(Intent(this, TunerActivity::class.java))
        }
        findViewById<MaterialCardView>(R.id.homeEarTrainingCard).setOnClickListener {
            startActivity(Intent(this, EarTrainingActivity::class.java))
        }
        findViewById<MaterialCardView>(R.id.homeRecorderCard).setOnClickListener {
            startActivity(Intent(this, RecorderActivity::class.java))
        }
        findViewById<Button>(R.id.homeAddSongButton).setOnClickListener {
            startActivity(SongLibraryActivity.intentFor(this, showAddSong = true))
        }
        findViewById<Button>(R.id.homeOpenLibraryButton).setOnClickListener {
            startActivity(SongLibraryActivity.intentFor(this, showAddSong = false))
        }
        findViewById<MaterialCardView>(R.id.homeHabitCard).setOnClickListener {
            startActivity(Intent(this, HabitActivity::class.java))
        }
        findViewById<Button>(R.id.homeSetlistButton).setOnClickListener {
            startActivity(Intent(this, SetlistActivity::class.java))
        }
        findViewById<Button>(R.id.homeJamButton).setOnClickListener {
            startActivity(Intent(this, JamActivity::class.java))
        }
        practiceButton.setOnClickListener {
            startActivity(PracticeActivity.intentFor(this, recommendedExerciseTitle))
        }
    }

    /**
     * Refreshes progress every time the player comes back, e.g. after a run.
     *
     * @return Unit
     */
    override fun onResume() {
        super.onResume()
        val exercises = appContainer.allExercises()
        val results = appContainer.practiceResultsRepository.listResults()
        val nowMillis = appContainer.clock.currentTimeMillis()
        val practiceStats = practiceStatsCalculator.calculate(
            results, exercises, nowMillis, TimeZone.getDefault().getOffset(nowMillis)
        )
        renderProgress(practiceStats)
        renderSetlist(appContainer.setlistRepository.load())
        val jamSkill = JamSkill.forLevel(appContainer.jamProfileRepository.load().level.toInt())
        findViewById<TextView>(R.id.homeJamTitleTextView).text = getString(R.string.home_jam_title, jamSkill.level, getString(JamTexts.nameOf(jamSkill)))

        val recommendedExercise = appContainer.exerciseProgression.recommendNext(exercises, results)
        recommendedExerciseTitle = recommendedExercise?.title
        if (recommendedExercise == null) {
            continueLabelTextView.setText(R.string.home_continue_label_all_mastered)
            continueTitleTextView.setText(R.string.home_continue_all_mastered_body)
            continueDetailTextView.isVisible = false
            practiceButton.setText(R.string.home_open_practice_button)
        } else {
            continueLabelTextView.setText(
                if (practiceStats.isNewPlayer) R.string.home_continue_label_new else R.string.home_continue_label
            )
            continueTitleTextView.text = recommendedExercise.title
            continueDetailTextView.isVisible = true
            continueDetailTextView.text = listOf(
                getString(labelResourceFor(difficultyScorer.score(recommendedExercise).level)),
                getString(R.string.practice_exercise_tempo, recommendedExercise.tempoBpm),
                resources.getQuantityString(
                    R.plurals.practice_exercise_notes, recommendedExercise.noteCount, recommendedExercise.noteCount
                )
            ).joinToString(DETAIL_SEPARATOR)
            practiceButton.text = getString(R.string.home_practice_button, recommendedExercise.title)
        }
    }

    /**
     * Says what the player can already play for someone, and what is next.
     *
     * @param setlist The player's riffs. Type: Setlist
     * @return Unit
     */
    private fun renderSetlist(setlist: Setlist) {
        val readyCount = setlist.ready.size
        val next = setlist.next
        findViewById<TextView>(R.id.homeSetlistTitleTextView).text =
            if (readyCount == 0) getString(R.string.home_setlist_none_yet)
            else resources.getQuantityString(R.plurals.home_setlist_ready, readyCount, readyCount)
        findViewById<TextView>(R.id.homeSetlistDetailTextView).text =
            if (next == null) getString(R.string.home_setlist_choose)
            else getString(R.string.home_setlist_next, next.title, next.attempt().step.ordinal + 1, ShowStep.entries.size)
    }

    /**
     * @param practiceStats Numbers to show. Type: PracticeStats
     * @return Unit
     */
    private fun renderProgress(practiceStats: PracticeStats) {
        greetingTextView.text = when {
            practiceStats.isNewPlayer -> getString(R.string.home_greeting_new)
            practiceStats.currentStreakDays > 1 -> getString(R.string.home_greeting_streak, practiceStats.currentStreakDays)
            else -> getString(R.string.home_greeting_returning)
        }
        val integerFormat = NumberFormat.getIntegerInstance()
        streakValueTextView.text = integerFormat.format(practiceStats.currentStreakDays)
        weekValueTextView.text = integerFormat.format(practiceStats.runsInLastSevenDays)
        masteredValueTextView.text = getString(
            R.string.home_stat_mastered_value, practiceStats.masteredExerciseCount, practiceStats.exerciseCount
        )
        masteryProgressIndicator.max = practiceStats.exerciseCount.coerceAtLeast(1)
        masteryProgressIndicator.setProgressCompat(practiceStats.masteredExerciseCount, true)
        masteryProgressIndicator.contentDescription = getString(
            R.string.home_mastery_progress_description, practiceStats.masteredExerciseCount, practiceStats.exerciseCount
        )
    }

    private companion object {
        const val DETAIL_SEPARATOR = " · "
    }
}
