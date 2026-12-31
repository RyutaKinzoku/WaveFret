package com.example.wavefret.practice.daily

import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.annotation.VisibleForTesting
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.example.wavefret.AppContainer
import com.example.wavefret.R
import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.common.ui.WaveFretActivity
import com.example.wavefret.common.ui.applySystemBarPadding
import com.example.wavefret.practice.ShownNames
import com.example.wavefret.practice.showpiece.PartyRiffs
import com.example.wavefret.practice.showpiece.RiffOpener
import com.example.wavefret.practice.showpiece.ShowStep
import com.example.wavefret.practice.showpiece.ShowpieceTexts
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar
import java.text.DateFormat
import java.util.Date
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Plans a day to play for or with someone: what it is, when, and which
 * songs. The daily set does the rest.
 *
 * Android framework glue; verified in rendered screens and on-device.
 */
class GigActivity : WaveFretActivity() {

    private val appContainer = AppContainer(this)
    private val riffOpener by lazy { RiffOpener(this, lifecycleScope, ::startPlaying) }
    private val today by lazy { LocalDay.of(appContainer.clock.currentTimeMillis()) }
    private var planned: Gig? = null
    private lateinit var nameEditText: EditText
    private var day: Long? = null
    private var titles: List<String> = emptyList()

    /** The date as chosen on screen, or null while its day or songs are missing. Type: Gig? */
    private val chosen: Gig?
        get() = day?.takeIf { titles.isNotEmpty() }?.let {
            Gig(nameEditText.text.toString().trim().ifEmpty { getString(R.string.gig_default_name) }, it, planned?.startDay ?: today, titles)
        }

    private val askBeforeLeaving = object : OnBackPressedCallback(enabled = false) {
        override fun handleOnBackPressed() = askToSave()
    }

    /**
     * @param savedInstanceState Previously saved state, or null on first creation. Type: Bundle?
     * @return Unit
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_gig)
        findViewById<View>(R.id.gigRoot).applySystemBarPadding(applyTop = true, applyBottom = true)
        findViewById<MaterialToolbar>(R.id.topAppBar).apply {
            setTitle(R.string.gig_title)
            setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        }
        nameEditText = findViewById(R.id.gigNameEditText)
        planned = appContainer.gigRepository.load()?.takeUnless { it.isOver(today) }
        if (savedInstanceState == null) show(planned) else {
            day = savedInstanceState.getLong(STATE_DAY, NO_DAY).takeIf { it != NO_DAY }
            titles = savedInstanceState.getStringArrayList(STATE_TITLES).orEmpty()
        }
        findViewById<View>(R.id.gigDayButton).setOnClickListener { askForDay() }
        findViewById<View>(R.id.gigSongsButton).setOnClickListener { askForSongs() }
        findViewById<View>(R.id.gigSaveButton).setOnClickListener { save() }
        findViewById<View>(R.id.gigRemoveButton).setOnClickListener { forget() }
        nameEditText.doAfterTextChanged { renderSave() }
        onBackPressedDispatcher.addCallback(this, askBeforeLeaving)
    }

    /** Draws the songs again, which may just have been practised from here. */
    override fun onResume() {
        super.onResume()
        render()
    }

    /**
     * @param gig What to fill the screen with; null for a new date. Type: Gig?
     * @return Unit
     */
    private fun show(gig: Gig?) {
        nameEditText.setText(gig?.name)
        day = gig?.day
        titles = gig?.titles.orEmpty()
    }

    /** Forgets the date, with a way back while the player is still here. */
    private fun forget() {
        val forgotten = planned ?: return
        replacePlan(null)
        Snackbar.make(findViewById(R.id.gigRoot), R.string.gig_removed, Snackbar.LENGTH_LONG)
            .setAction(R.string.undo) { replacePlan(forgotten) }
            .show()
    }

    /**
     * @param gig The date to prepare for from now on, or null for none. Type: Gig?
     * @return Unit
     */
    private fun replacePlan(gig: Gig?) {
        appContainer.gigRepository.save(gig)
        planned = gig
        show(gig)
        render()
    }

    /** Leaving must not lose a change by accident. */
    private fun askToSave() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.gig_ask_to_save)
            .setPositiveButton(R.string.gig_save) { _, _ -> save() }
            .setNegativeButton(R.string.gig_leave_unsaved) { _, _ -> finish() }
            .show()
    }

    /**
     * @param outState Where to keep the choices not saved yet. Type: Bundle
     * @return Unit
     */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(STATE_DAY, day ?: NO_DAY)
        outState.putStringArrayList(STATE_TITLES, ArrayList(titles))
    }

    /** @return Unit */
    private fun askForDay() {
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.gig_choose_day)
            .setSelection(TimeUnit.DAYS.toMillis(day ?: today))
            .setCalendarConstraints(CalendarConstraints.Builder().setValidator(DateValidatorPointForward.from(TimeUnit.DAYS.toMillis(today))).build())
            .build()
        // The picker answers with midnight UTC of the day chosen, which is how local days are numbered too.
        picker.addOnPositiveButtonClickListener { chooseDay(TimeUnit.MILLISECONDS.toDays(it)) }
        picker.show(supportFragmentManager, DAY_PICKER_TAG)
    }

    /** @return Unit */
    private fun askForSongs() {
        val lessonTitles = appContainer.allExercises().map { it.title }.distinct()
        val tunes = PartyRiffs.all.map { it.title }.filter(lessonTitles::contains)
        val choices = tunes + (lessonTitles - tunes.toSet())
        // Kept in the order they are ticked, which is the order they are learned in
        val picked = titles.filter(choices::contains).toMutableList()
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.gig_choose_songs)
            .setMultiChoiceItems(choices.map { ShownNames.of(resources, it) }.toTypedArray(), BooleanArray(choices.size) { choices[it] in picked }) { _, index, isChecked ->
                if (isChecked) picked.add(choices[index]) else picked.remove(choices[index])
            }
            .setPositiveButton(R.string.gig_songs_chosen) { _, _ -> chooseSongs(picked) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /**
     * @param chosenDay Local day number. Type: Long
     * @return Unit
     */
    @VisibleForTesting
    internal fun chooseDay(chosenDay: Long) {
        day = chosenDay
        render()
    }

    /**
     * @param chosenTitles Titles of the songs, in the order to learn them. Type: List<String>
     * @return Unit
     */
    @VisibleForTesting
    internal fun chooseSongs(chosenTitles: List<String>) {
        titles = chosenTitles
        render()
    }

    /** @return Unit */
    private fun render() {
        val chosenDay = day
        findViewById<MaterialButton>(R.id.gigDayButton).text = if (chosenDay == null) getString(R.string.gig_choose_day) else dateOf(chosenDay, DateFormat.FULL)
        renderSongs()
        findViewById<View>(R.id.gigBodyTextView).isVisible = planned == null
        findViewById<View>(R.id.gigRemoveButton).isVisible = planned != null
        renderSave()
    }

    /** Offers to save only what isn't saved yet. */
    private fun renderSave() {
        val chosen = chosen
        findViewById<View>(R.id.gigSaveButton).apply {
            isVisible = planned == null || chosen != planned
            isEnabled = chosen != null
        }
        askBeforeLeaving.isEnabled = chosen != null && chosen != planned
    }

    /** Shows each chosen song with how far it is. */
    private fun renderSongs() {
        val songsGroup = findViewById<LinearLayout>(R.id.gigSongsGroup)
        songsGroup.removeAllViews()
        for (song in GigProgress(titles, appContainer.allExercises(), appContainer::showpieceNamed).songs) {
            val row = layoutInflater.inflate(R.layout.item_gig_song, songsGroup, false)
            row.findViewById<TextView>(R.id.gigSongTitleTextView).text = ShownNames.of(resources, song.title)
            row.findViewById<TextView>(R.id.percentBarTextView).text = getString(R.string.gig_percent, song.percent)
            row.findViewById<LinearProgressIndicator>(R.id.percentBarIndicator).progress = song.percent
            row.findViewById<TextView>(R.id.gigSongDetailTextView).text = detailOf(song)
            row.setOnClickListener { riffOpener.open(song.title) }
            songsGroup.addView(row)
        }
    }

    /**
     * @param song A chosen song. Type: GigProgress.Song
     * @return Its step, or when its turn comes. Type: String
     */
    private fun detailOf(song: GigProgress.Song): String {
        val step = song.piece.nextStep
        val firstDay = day?.let { Gig("", it, planned?.startDay ?: today, titles).firstDayOf(song.title) }
        return when {
            song.piece.isReady -> getString(R.string.gig_song_ready)
            step != null && song.percent > 0 -> getString(R.string.setlist_step, step.ordinal + 1, ShowStep.entries.size, getString(ShowpieceTexts.nameOf(step)))
            firstDay != null && firstDay > today -> getString(R.string.gig_song_starts, dateOf(firstDay, DateFormat.LONG))
            else -> getString(R.string.gig_song_not_started)
        }
    }

    /**
     * @param localDay Local day number. Type: Long
     * @param style One of DateFormat's styles. Type: Int
     * @return It as the player writes dates. Type: String
     */
    private fun dateOf(localDay: Long, style: Int): String =
        DateFormat.getDateInstance(style).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(TimeUnit.DAYS.toMillis(localDay)))

    /** @return Unit */
    private fun save() {
        appContainer.gigRepository.save(chosen ?: return)
        finish()
    }

    private companion object {
        const val STATE_DAY = "day"
        const val STATE_TITLES = "titles"
        const val NO_DAY = -1L
        const val DAY_PICKER_TAG = "day"
    }
}
