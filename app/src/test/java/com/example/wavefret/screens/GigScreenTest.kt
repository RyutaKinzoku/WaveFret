package com.example.wavefret.screens

import android.app.Application
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.MainActivity
import com.example.wavefret.R
import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.TabNote
import com.example.wavefret.practice.daily.Gig
import com.example.wavefret.practice.daily.GigActivity
import com.example.wavefret.practice.showpiece.Setlist
import com.example.wavefret.practice.showpiece.Showpiece
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/** The date's own screen: practising its songs, and changing or forgetting it without losing anything by accident. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class GigScreenTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val container = AppContainer(application)
    private val today = LocalDay.of(System.currentTimeMillis())
    private val party = Gig("Party", today + 40, today, listOf("Ode to Joy", "Celebration waltz"))

    private fun onDate(planned: Gig? = party, check: (GigActivity) -> Unit) {
        container.gigRepository.save(planned)
        ActivityScenario.launch(GigActivity::class.java).use { it.onActivity(check) }
    }

    private fun settle() = shadowOf(Looper.getMainLooper()).idle()

    private fun GigActivity.view(id: Int) = findViewById<View>(id)

    private fun GigActivity.goBack() {
        onBackPressedDispatcher.onBackPressed()
        settle()
    }

    private fun dialog() = ShadowDialog.getLatestDialog() as AlertDialog

    @Test
    fun aSongIsPractisedFromHere() = onDate { activity ->
        activity.findViewById<ViewGroup>(R.id.gigSongsGroup).getChildAt(1).performClick()
        val opened = generateSequence { shadowOf(activity).nextStartedActivity }.toList()
        assertEquals("Celebration waltz", opened.firstNotNullOf { it.getStringExtra("com.example.wavefret.practice.EXERCISE_TITLE") })
    }

    /** Progress is kept on the player's list, so a song practised from here has to be on it. */
    @Test
    fun aSongPractisedFromHereJoinsThePlayersRiffs() = onDate { activity ->
        assertNull(container.setlistRepository.load().pieceNamed("Celebration waltz"))
        activity.findViewById<ViewGroup>(R.id.gigSongsGroup).getChildAt(1).performClick()
        assertNotNull(container.setlistRepository.load().pieceNamed("Celebration waltz"))
    }

    @Test
    fun aLongSongAsksForItsPartFirst() {
        container.importedExercisesRepository.save(Exercise("Long song", BassTunings.STANDARD, 80, List(100) { TabNote(it % 4, it % 5) }))
        onDate(party.copy(titles = listOf("Long song"))) { activity ->
            activity.findViewById<ViewGroup>(R.id.gigSongsGroup).getChildAt(0).performClick()
            settle()
            assertNull(shadowOf(activity).nextStartedActivity)
            dialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            settle()
            assertNotNull(shadowOf(activity).nextStartedActivity)
            assertNotNull(container.setlistRepository.load().pieceNamed("Long song")?.part)
        }
    }

    /** A song the player has made longer since is still the song they were learning. */
    @Test
    fun learningTheWholeOfALongSongKeepsItsProgress() {
        container.importedExercisesRepository.save(Exercise("Long song", BassTunings.STANDARD, 80, List(100) { TabNote(it % 4, it % 5) }))
        container.setlistRepository.save(Setlist(listOf(Showpiece("Long song", stepsDone = 2, goodRuns = 1))))
        onDate(party.copy(titles = listOf("Long song"))) { activity ->
            activity.findViewById<ViewGroup>(R.id.gigSongsGroup).getChildAt(0).performClick()
            settle()
            dialog().getButton(AlertDialog.BUTTON_NEUTRAL).performClick()
            settle()
            assertEquals(Showpiece("Long song", stepsDone = 2, goodRuns = 1, part = 0 until 100), container.setlistRepository.load().pieceNamed("Long song"))
        }
    }

    @Test
    fun aForgottenDateComesBack() = onDate { activity ->
        activity.view(R.id.gigRemoveButton).performClick()
        settle()
        assertNull(container.gigRepository.load())
        assertFalse("nothing left to forget", activity.view(R.id.gigRemoveButton).isVisible)
        saveScreenshot(activity.window.decorView, "gig_forgotten_dark")

        activity.view(com.google.android.material.R.id.snackbar_action).performClick()
        assertEquals(party, container.gigRepository.load())
        assertEquals("Party", activity.findViewById<EditText>(R.id.gigNameEditText).text.toString())
        assertEquals(2, activity.findViewById<ViewGroup>(R.id.gigSongsGroup).childCount)
    }

    @Test
    fun saveIsOfferedOnlyForAChange() = onDate { activity ->
        assertFalse(activity.view(R.id.gigSaveButton).isVisible)
        activity.findViewById<EditText>(R.id.gigNameEditText).setText("Concert")
        assertTrue(activity.view(R.id.gigSaveButton).isVisible)
        activity.findViewById<EditText>(R.id.gigNameEditText).setText("Party")
        assertFalse(activity.view(R.id.gigSaveButton).isVisible)
    }

    @Test
    fun leavingAsksAboutAChangeNotSaved() = onDate { activity ->
        activity.chooseDay(today + 50)
        activity.goBack()
        assertFalse(activity.isFinishing)
        dialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        settle()
        assertTrue(activity.isFinishing)
        assertEquals(today + 50, container.gigRepository.load()?.day)
    }

    @Test
    fun leavingWithoutAChangeAsksNothing() = onDate { activity ->
        activity.goBack()
        assertNull(ShadowDialog.getLatestDialog())
        assertTrue(activity.isFinishing)
    }

    /** The heading promises the order in which they are learned, so the player has to be able to choose it. */
    @Test
    fun songsAreLearnedInTheOrderTheyArePicked() = onDate(party.copy(titles = listOf("Celebration waltz"))) { activity ->
        activity.view(R.id.gigSongsButton).performClick()
        settle()
        val list = dialog().listView
        fun pick(title: String) = (0 until list.count).first { list.adapter.getItem(it).toString() == title }.let { list.performItemClick(list, it, it.toLong()) }
        pick("Ode to Joy")
        pick("Happy Birthday")
        dialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        settle()
        activity.view(R.id.gigSaveButton).performClick()
        assertEquals(listOf("Celebration waltz", "Ode to Joy", "Happy Birthday"), container.gigRepository.load()?.titles)
    }

    /** What the screen is for is only news before there is a date. */
    @Test
    fun aPlannedDateShowsItsSongsInsteadOfTheExplanation() {
        onDate { assertFalse(it.view(R.id.gigBodyTextView).isVisible) }
        onDate(planned = null) { assertTrue(it.view(R.id.gigBodyTextView).isVisible) }
    }

    @Test
    fun homeCountsOnlyTheSongsThereAre() {
        container.gigRepository.save(party.copy(titles = party.titles + "Deleted song"))
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { assertEquals("0 of 2 songs ready from memory", it.findViewById<TextView>(R.id.homeGigDetailTextView).text.toString()) }
        }
        assertNotNull(container.gigRepository.load())
    }
}
