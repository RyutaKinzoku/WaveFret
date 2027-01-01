package com.example.wavefret.common.ui

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import com.example.wavefret.R
import com.example.wavefret.common.appearance.AppearancePreferencesStore
import com.example.wavefret.common.appearance.TextSize
import com.example.wavefret.common.audio.Chime
import com.example.wavefret.common.audio.ChimePlayer
import com.example.wavefret.common.music.DailyTuningCheck
import com.example.wavefret.common.player.PlayedNotes
import com.example.wavefret.common.storage.ExternalAppStorageDirectoryProvider
import com.example.wavefret.common.time.LocalDay

/**
 * Base screen that applies the player's in-app text size on top of the
 * phone's font size, and redraws itself when the size was changed in
 * Settings while it was in the background. It also gives every screen the
 * same sounds for "right".
 *
 * Android framework glue; the scale rule lives in the tested [TextSize].
 */
open class WaveFretActivity : AppCompatActivity() {

    private var appliedTextSize: TextSize = TextSize.DEFAULT
    private var chimePlayer: ChimePlayer? = null

    /**
     * @param newBase Context the activity is attached to. Type: Context
     * @return Unit
     */
    override fun attachBaseContext(newBase: Context) {
        appliedTextSize = AppearancePreferencesStore(newBase).textSize
        val configuration = Configuration(newBase.resources.configuration)
        configuration.fontScale = appliedTextSize.fontScaleFor(systemFontScaleOf(newBase))
        super.attachBaseContext(newBase.createConfigurationContext(configuration))
    }

    /**
     * @return Unit
     */
    override fun onResume() {
        super.onResume()
        if (AppearancePreferencesStore(this).textSize != appliedTextSize) recreate()
    }

    /** Silences a chime left sounding. */
    override fun onPause() {
        super.onPause()
        chimePlayer?.release()
        chimePlayer = null
    }

    /**
     * Tells the player by ear that something went right, if the screen is in front.
     *
     * @param chime Which signal. Type: Chime
     * @return Unit
     */
    protected fun chime(chime: Chime) {
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        (chimePlayer ?: ChimePlayer().also { chimePlayer = it }).play(chime)
    }

    /**
     * Adds what was just played to the day, and says so once it is enough for the day to count.
     *
     * @param notes Right notes; see [PlayedNotes.PER_ANSWER] for an answer. Type: Int
     * @return Unit
     */
    protected fun countPlayed(notes: Int) {
        if (notes <= 0) return
        val hasMadeTheDayCount = PlayedNotes(ExternalAppStorageDirectoryProvider(this)).add(LocalDay.of(System.currentTimeMillis()), notes)
        if (hasMadeTheDayCount) Toast.makeText(this, R.string.today_counts, Toast.LENGTH_SHORT).show()
    }

    /**
     * Opens a screen where the player plays, after the day's look at the
     * open strings if that hasn't been done.
     *
     * @param screen What to open. Type: Intent
     * @param first A screen that comes before it and leads on when it closes, or null for none. Type: Intent?
     * @return Unit
     */
    protected fun startPlaying(screen: Intent, first: Intent? = null) {
        val tuner = if (DailyTuningCheck(this).isDue(LocalDay.of(System.currentTimeMillis()))) DailyTuningCheck.tunerIntent(this) else null
        // Each screen is only created once the one on top of it closes, so no two share the microphone
        startActivities(listOfNotNull(screen, first, tuner).toTypedArray())
    }

    /**
     * @param context Context whose application holds the phone's own configuration. Type: Context
     * @return The phone's font scale, unaffected by WaveFret's text size. Type: Float
     */
    private fun systemFontScaleOf(context: Context): Float {
        return context.applicationContext?.resources?.configuration?.fontScale
            ?: context.resources.configuration.fontScale
    }
}
