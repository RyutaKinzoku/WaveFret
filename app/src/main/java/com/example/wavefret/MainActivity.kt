package com.example.wavefret

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.wavefret.common.player.SoreHandsNote
import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.common.ui.WaveFretActivity
import com.example.wavefret.common.ui.applySystemBarPadding
import com.example.wavefret.common.ui.messageOn
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.ShownNames
import com.example.wavefret.practice.SongLibraryActivity
import com.example.wavefret.practice.daily.DailyPart
import com.example.wavefret.practice.daily.DailySet
import com.example.wavefret.practice.daily.DailyTexts
import com.example.wavefret.practice.daily.DayState
import com.example.wavefret.practice.daily.GigActivity
import com.example.wavefret.practice.daily.GigProgress
import com.example.wavefret.practice.daily.Today
import com.example.wavefret.practice.jam.JamProfile
import com.example.wavefret.practice.jam.JamTexts
import com.example.wavefret.practice.jam.Mineral
import com.example.wavefret.practice.jam.MineralGem
import com.example.wavefret.practice.jam.MineralsActivity
import com.example.wavefret.practice.labelResourceFor
import com.example.wavefret.practice.neck.DailyNeckRound
import com.example.wavefret.practice.neck.NeckActivity
import com.example.wavefret.practice.progression.DifficultyScorer
import com.example.wavefret.practice.progression.PracticeStats
import com.example.wavefret.practice.reminder.HabitActivity
import com.example.wavefret.practice.reminder.ReminderPreferencesStore
import com.example.wavefret.practice.showpiece.PartyRiffs
import com.example.wavefret.practice.showpiece.RiffOpener
import com.example.wavefret.practice.showpiece.Setlist
import com.example.wavefret.practice.showpiece.SetlistActivity
import com.example.wavefret.practice.showpiece.ShowStep
import com.example.wavefret.recording.RecorderActivity
import com.example.wavefret.settings.SettingsActivity
import com.example.wavefret.skills.SkillsActivity
import com.example.wavefret.tuner.TunerActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import java.text.NumberFormat

/**
 * Home: one tap from music. Today's practice is the primary action in the
 * thumb zone; above it are progress at a glance (streak, runs this week,
 * riffs ready to play), the next lesson, the player's songs and the tools.
 *
 * Android framework glue — the numbers come from the tested
 * [PracticeStatsCalculator] and [com.example.wavefret.practice.progression.ExerciseProgression]
 * — so it is verified manually on-device.
 */
class MainActivity : WaveFretActivity() {

    private val appContainer = AppContainer(this)
    private val difficultyScorer = DifficultyScorer()

    private lateinit var greetingTextView: TextView
    private lateinit var streakValueTextView: TextView
    private lateinit var weekValueTextView: TextView
    private lateinit var continueLabelTextView: TextView
    private lateinit var continueTitleTextView: TextView
    private lateinit var continueDetailTextView: TextView
    private lateinit var practiceButton: Button

    private var recommendedExerciseTitle: String? = null
    private var riffToOpen: String? = null

    /**
     * @param savedInstanceState Previously saved state, or null on first creation. Type: Bundle?
     * @return Unit
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        findViewById<android.view.View>(R.id.homeScrollView).applySystemBarPadding(applyTop = true, applyBottom = false)
        findViewById<android.view.View>(R.id.homeDailyContainer).applySystemBarPadding(applyTop = false, applyBottom = true)

        greetingTextView = findViewById(R.id.homeGreetingTextView)
        streakValueTextView = findViewById(R.id.homeStreakValueTextView)
        weekValueTextView = findViewById(R.id.homeWeekValueTextView)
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
        findViewById<MaterialCardView>(R.id.homeSkillsCard).setOnClickListener {
            startActivity(Intent(this, SkillsActivity::class.java))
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
        findViewById<Button>(R.id.homeRiffButton).setOnClickListener { riffToOpen?.let(::openRiff) }
        findViewById<View>(R.id.homeMineralRow).setOnClickListener {
            startActivity(Intent(this, MineralsActivity::class.java))
        }
        findViewById<View>(R.id.homeGigCard).setOnClickListener {
            startActivity(Intent(this, GigActivity::class.java))
        }
        practiceButton.setOnClickListener {
            startPlaying(PracticeActivity.intentFor(this, recommendedExerciseTitle))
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
        val today = appContainer.today()
        val practiceStats = today.stats
        renderProgress(practiceStats)
        val day = today.set
        renderDay(today)
        renderGig(LocalDay.of(nowMillis), exercises)
        renderSetlist(appContainer.setlistRepository.load(), exercises, day)
        renderJam(appContainer.jamProfileRepository.load())
        offerReminderOnce(today)
        if (SoreHandsNote(this).isShownOn(LocalDay.of(nowMillis))) {
            findViewById<TextView>(R.id.homeDailyDetailTextView).apply { text = getString(R.string.sore_hands_after, text, getString(R.string.sore_hands)) }
        }

        val recommendedExercise = appContainer.exerciseProgression.recommendNext(exercises, results, LocalDay.of(nowMillis))
        recommendedExerciseTitle = recommendedExercise?.title
        if (recommendedExercise == null) {
            val isEverythingPassed = appContainer.exerciseProgression.isEverythingPassed(exercises, results, LocalDay.of(nowMillis))
            continueLabelTextView.setText(if (isEverythingPassed) R.string.home_continue_label_all_mastered else R.string.home_continue_label_enough)
            continueTitleTextView.setText(if (isEverythingPassed) R.string.home_continue_all_mastered_body else R.string.home_continue_enough_body)
            continueDetailTextView.isVisible = false
            practiceButton.setText(R.string.home_open_practice_button)
        } else {
            continueLabelTextView.setText(
                if (practiceStats.isNewPlayer) R.string.home_continue_label_new else R.string.home_continue_label
            )
            continueTitleTextView.text = ShownNames.of(resources, recommendedExercise.title)
            continueDetailTextView.isVisible = true
            continueDetailTextView.text = listOf(
                getString(labelResourceFor(difficultyScorer.score(recommendedExercise).level)),
                getString(R.string.practice_exercise_tempo, recommendedExercise.tempoBpm),
                resources.getQuantityString(
                    R.plurals.practice_exercise_notes, recommendedExercise.noteCount, recommendedExercise.noteCount
                )
            ).joinToString(DETAIL_SEPARATOR)
            practiceButton.text = getString(R.string.home_practice_button, ShownNames.of(resources, recommendedExercise.title))
        }
    }

    /**
     * Says how the streak is kept, where someone worried about it looks.
     *
     * @param practiceStats The streak as it stands. Type: PracticeStats
     * @return Unit
     */
    private fun explainStreak(practiceStats: PracticeStats) {
        val dayOff = when {
            practiceStats.currentStreakDays == 0 -> getString(R.string.streak_rule_ended)
            practiceStats.isDayOffLeft -> getString(R.string.streak_rule_day_off_left)
            else -> getString(R.string.streak_rule_day_off_used)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.streak_rule_title)
            .setMessage(listOf(getString(R.string.streak_rule_counts), getString(R.string.streak_rule_day_off, dayOff), getString(R.string.streak_rule_not)).joinToString("\n\n"))
            .setPositiveButton(R.string.streak_rule_play) { _, _ -> findViewById<View>(R.id.homeDailyButton).performClick() }
            .setNegativeButton(R.string.streak_rule_close, null)
            .show()
    }

    /**
     * Once a day counts, tells the player that there is a reminder, one time only.
     *
     * @param today Today at a glance. Type: Today
     * @return Unit
     */
    private fun offerReminderOnce(today: Today) {
        val reminder = ReminderPreferencesStore(this)
        if (reminder.isOn || reminder.wasOffered || today.state == DayState.NOTHING_YET) return
        reminder.wasOffered = true
        // Above the button that starts the day, whose place is only known once the screen is laid out
        findViewById<View>(R.id.homeDailyContainer).doOnLayout { dayPanel ->
            messageOn(dayPanel, R.string.reminder_offer).setDuration(OFFER_MILLIS)
                .setAnchorView(dayPanel)
                .setAction(R.string.reminder_offer_button) { startActivity(Intent(this, HabitActivity::class.java)) }
                .show()
        }
    }

    /**
     * Shows the mineral being worked on, or how the jam works to someone new.
     *
     * @param profile What the jam remembers about the player. Type: JamProfile
     * @return Unit
     */
    private fun renderJam(profile: JamProfile) {
        val minerals = profile.minerals
        val current = minerals.current
        findViewById<ImageView>(R.id.homeMineralImageView).setImageDrawable(MineralGem.of(this, current ?: Mineral.entries.last(), minerals))
        findViewById<TextView>(R.id.homeJamTitleTextView).text = JamTexts.placeOf(resources, minerals)
        findViewById<TextView>(R.id.homeJamDetailTextView).text = when {
            current == null || profile.setsPlayed == 0 -> getString(R.string.home_jam_body)
            else -> getString(R.string.home_jam_detail, minerals.percent, getString(JamTexts.nameOf(current.skill)))
        }
    }

    /**
     * Shows how far today's practice is and what comes next. Every part can
     * also be opened on its own, in any order.
     *
     * @param today Today at a glance. Type: Today
     * @return Unit
     */
    private fun renderDay(today: Today) {
        val day = today.set
        STEP_BUTTONS.forEach { (part, step) ->
            val (buttonId, nameId) = step
            val isDone = part in day.done
            val name = getString(if (part == DailyPart.NEW && day.isRehearsal) R.string.daily_step_rehearsal else nameId)
            findViewById<MaterialButton>(buttonId).apply {
                text = name
                setIconResource(if (isDone) R.drawable.ic_check_circle else R.drawable.ic_circle)
                contentDescription = getString(if (isDone) R.string.daily_step_done else R.string.daily_step_to_do, name)
                setOnClickListener { startPlaying(DailyTexts.intentFor(this@MainActivity, day, part)) }
                isEnabled = part == DailyPart.JAM || day.pieceFor(part) != null
            }
        }
        val next = day.next
        findViewById<TextView>(R.id.homeDailyDetailTextView).text = when {
            next == null -> resources.getQuantityString(R.plurals.daily_full, today.fullDays, today.fullDays)
            // Said while the streak is new; before the first day there is nothing to keep yet
            today.state == DayState.NOTHING_YET && today.stats.daysPlayed in 1..DAYS_TO_EXPLAIN_THE_STREAK ->
                getString(R.string.daily_about_streak, DailyTexts.nameOf(resources, day, next))
            today.state == DayState.NOTHING_YET -> getString(R.string.daily_about, DailyTexts.nameOf(resources, day, next))
            else -> getString(R.string.daily_next_sentence, DailyTexts.nameOf(resources, day, next))
        }
        findViewById<Button>(R.id.homeDailyButton).apply {
            setText(if (next == null) R.string.home_jam_button else if (day.done.isEmpty()) R.string.daily_start else R.string.daily_keep_going)
            setOnClickListener {
                // Not on the first day, which starts with music, and not once the day is done
                val startsWithNotes = next != null && today.stats.daysPlayed > 0 &&
                    DailyNeckRound(this@MainActivity).isDue(LocalDay.of(appContainer.clock.currentTimeMillis()))
                val notes = if (startsWithNotes) NeckActivity.dailyIntent(this@MainActivity) else null
                startPlaying(DailyTexts.intentFor(this@MainActivity, day, next ?: DailyPart.JAM), first = notes)
            }
        }
    }

    /**
     * @param today Local day number of now. Type: Long
     * @param lessons Every lesson. Type: List<Exercise>
     * @return Unit
     */
    private fun renderGig(today: Long, lessons: List<Exercise>) {
        val gig = appContainer.gigRepository.load()?.takeUnless { it.isOver(today) }
        val daysLeft = gig?.daysLeft(today)?.toInt() ?: 0
        val progress = gig?.let { GigProgress(it.titles, lessons, appContainer::showpieceNamed) }
        val songs = progress?.songs.orEmpty()
        findViewById<TextView>(R.id.homeGigTitleTextView).text = when {
            gig == null -> getString(R.string.gig_title)
            daysLeft == 0 -> getString(R.string.gig_today, gig.name)
            else -> resources.getQuantityString(R.plurals.gig_days_left, daysLeft, daysLeft, gig.name)
        }
        findViewById<TextView>(R.id.homeGigDetailTextView).text = when {
            gig == null -> getString(R.string.gig_home_body)
            gig.isRehearsal(today) -> getString(R.string.gig_rehearsal_body)
            else -> resources.getQuantityString(R.plurals.gig_songs_ready, songs.size, songs.count { it.piece.isReady }, songs.size)
        }
        val percent = progress?.percent
        findViewById<View>(R.id.homeGigProgressRow).isVisible = percent != null
        findViewById<LinearProgressIndicator>(R.id.percentBarIndicator).progress = percent ?: 0
        findViewById<TextView>(R.id.percentBarTextView).text = percent?.let { getString(R.string.gig_percent, it) }
    }

    /**
     * Opens a riff's next step without going through the list.
     *
     * @param title The riff. Type: String
     * @return Unit
     */
    private fun openRiff(title: String) = RiffOpener(this, lifecycleScope, ::startPlaying).open(title)

    /**
     * Says what the player can already play for someone, and what is next.
     *
     * @param setlist The player's riffs. Type: Setlist
     * @param lessons Every lesson. Type: List<Exercise>
     * @param day Today's practice. Type: DailySet
     * @return Unit
     */
    private fun renderSetlist(setlist: Setlist, lessons: List<Exercise>, day: DailySet) {
        val today = LocalDay.of(appContainer.clock.currentTimeMillis())
        val usual = setlist.riffToOpen(lessons.associateBy { it.title }, today, day.pieceFor(DailyPart.WARM_UP)?.title)
        val isDueToday = usual != null && setlist.dueOn(today)?.title == usual
        // The card and the big button below must not send the player to different riffs.
        val newToday = day.pieceFor(DailyPart.NEW)?.takeIf { it.isRiff }?.title
        val openable = if (isDueToday) usual else newToday ?: usual
        riffToOpen = openable
        findViewById<Button>(R.id.homeRiffButton).apply {
            isVisible = openable != null
            if (openable != null) text = getString(
                when {
                    setlist.pieces.isEmpty() && newToday == PartyRiffs.all.first().title -> R.string.home_riff_learn
                    isDueToday -> R.string.home_riff_again
                    else -> R.string.home_riff_continue
                },
                ShownNames.of(resources, openable)
            )
        }
        val readyCount = setlist.ready.size
        val next = openable?.takeUnless { isDueToday }?.let { appContainer.showpieceNamed(it) } ?: setlist.next
        findViewById<TextView>(R.id.homeRiffsValueTextView).text = NumberFormat.getIntegerInstance().format(readyCount)
        findViewById<TextView>(R.id.homeSetlistTitleTextView).text =
            if (readyCount == 0) getString(R.string.home_setlist_none_yet)
            else resources.getQuantityString(R.plurals.home_setlist_ready, readyCount, readyCount)
        findViewById<TextView>(R.id.homeSetlistDetailTextView).text =
            if (setlist.pieces.isEmpty()) getString(R.string.setlist_first_riff_body)
            else if (isDueToday) getString(R.string.home_setlist_due)
            else if (next == null) getString(R.string.home_setlist_choose)
            else getString(R.string.home_setlist_next, ShownNames.of(resources, next.title), next.attempt().step.ordinal + 1, ShowStep.entries.size)
    }

    /**
     * @param practiceStats Numbers to show. Type: PracticeStats
     * @return Unit
     */
    private fun renderProgress(practiceStats: PracticeStats) {
        greetingTextView.text = when {
            practiceStats.isNewPlayer -> getString(R.string.home_greeting_new)
            practiceStats.currentStreakDays > 1 && practiceStats.isLastChance && practiceStats.wasRestDayCovered ->
                getString(R.string.home_greeting_rest_day_last_chance, practiceStats.currentStreakDays)
            practiceStats.currentStreakDays > 1 && practiceStats.isLastChance ->
                getString(R.string.home_greeting_last_chance, practiceStats.currentStreakDays)
            practiceStats.currentStreakDays > 1 && practiceStats.wasRestDayCovered ->
                getString(R.string.home_greeting_rest_day, practiceStats.currentStreakDays)
            practiceStats.currentStreakDays > 1 -> getString(R.string.home_greeting_streak, practiceStats.currentStreakDays)
            practiceStats.currentStreakDays == 0 ->
                resources.getQuantityString(R.plurals.home_greeting_days_played, practiceStats.daysPlayed, practiceStats.daysPlayed)
            else -> getString(R.string.home_greeting_returning)
        }
        // A row of zeros is no welcome: progress appears once there is some.
        val hasProgress = !practiceStats.isNewPlayer || appContainer.setlistRepository.load().ready.isNotEmpty()
        findViewById<View>(R.id.homeProgressGroup).isVisible = hasProgress
        val integerFormat = NumberFormat.getIntegerInstance()
        // A streak that ended is not shown as a zero: the days played are never lost
        val hasStreak = practiceStats.currentStreakDays > 0
        streakValueTextView.text = integerFormat.format(if (hasStreak) practiceStats.currentStreakDays else practiceStats.daysPlayed)
        findViewById<TextView>(R.id.homeStreakLabelTextView).setText(if (hasStreak) R.string.home_stat_streak else R.string.home_stat_days_played)
        findViewById<View>(R.id.homeStreakStat).apply {
            contentDescription = if (hasStreak) getString(R.string.streak_describe, practiceStats.currentStreakDays)
            else resources.getQuantityString(R.plurals.streak_describe_none, practiceStats.daysPlayed, practiceStats.daysPlayed)
            setOnClickListener { explainStreak(practiceStats) }
        }
        weekValueTextView.text = integerFormat.format(practiceStats.runsInLastSevenDays)
    }

    private companion object {
        const val OFFER_MILLIS = 10_000
        const val DAYS_TO_EXPLAIN_THE_STREAK = 3
        const val DETAIL_SEPARATOR = " · "
        val STEP_BUTTONS = mapOf(
            DailyPart.WARM_UP to (R.id.homeWarmUpStepButton to R.string.daily_step_warm_up),
            DailyPart.NEW to (R.id.homeNewStepButton to R.string.daily_step_new),
            DailyPart.JAM to (R.id.homeJamStepButton to R.string.daily_step_jam)
        )
    }
}
