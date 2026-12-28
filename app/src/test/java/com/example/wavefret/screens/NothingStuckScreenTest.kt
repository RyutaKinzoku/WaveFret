package com.example.wavefret.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.widget.EditText
import android.widget.TextView
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.core.widget.NestedScrollView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.R
import com.example.wavefret.common.appearance.AppearancePreferencesStore
import com.example.wavefret.common.appearance.TextSize
import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.eartraining.EarTrainingActivity
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.LessonEditorActivity
import com.example.wavefret.practice.LessonMediaSource
import com.example.wavefret.practice.SongLibraryActivity
import com.example.wavefret.practice.TabNote
import com.example.wavefret.practice.playalong.ListenActivity
import com.example.wavefret.practice.playalong.PlayAlongActivity
import com.example.wavefret.practice.songsearch.SongFinderActivity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.time.Duration

/** No screen leaves the player stuck: nothing out of reach, untrue, or loading forever. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
class NothingStuckScreenTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun settle() = shadowOf(Looper.getMainLooper()).idle()

    private fun <T : Activity> on(intent: Intent, check: (T) -> Unit) {
        ActivityScenario.launch<T>(intent).use { scenario ->
            scenario.onActivity {
                settle()
                check(it)
            }
        }
    }

    private fun Activity.view(id: Int): View = findViewById(id)
    private fun Activity.text(id: Int): String = findViewById<TextView>(id).text.toString()

    // Adding a song

    @Test
    @Config(qualifiers = "es-rMX-w360dp-h640dp-notnight-xxhdpi")
    fun everyWayToAddASongCanBeReachedWithTheLargestText() {
        AppearancePreferencesStore(context).textSize = TextSize.entries.last()
        on<SongLibraryActivity>(Intent(context, SongLibraryActivity::class.java)) { activity ->
            activity.view(R.id.songLibraryAddSongButton).performClick()
            settle()
            val sheet = ShadowDialog.getLatestDialog()
            val lastOption = sheet.findViewById<View>(R.id.addSongSheetMusicOption)
            val options = lastOption.parent as ViewGroup
            val smallestTarget = 48 * context.resources.displayMetrics.density

            assertTrue("no option is squeezed", options.children.filter { it.isClickable }.all { it.height >= smallestTarget })
            val scroller = generateSequence(lastOption.parent) { it.parent }.filterIsInstance<NestedScrollView>().first()
            scroller.scrollTo(0, lastOption.bottom)
            assertTrue("the last one scrolls into view", lastOption.bottom <= scroller.scrollY + scroller.height)
            saveScreenshot(sheet.window!!.decorView, "add_song_es_large_scrolled")
        }
    }

    @Test
    @Config(qualifiers = "es-rMX-w360dp-h640dp-notnight-xxhdpi")
    fun theNoteEditorsButtonsKeepTheirSizeWithTheLargestText() {
        AppearancePreferencesStore(context).textSize = TextSize.entries.last()
        val lesson = Exercise("My riff", BassTunings.STANDARD, 110, listOf(TabNote(1, 0), TabNote(1, 3)))
        on<LessonEditorActivity>(LessonEditorActivity.intentFor(context, lesson, null)) { activity ->
            activity.showNoteEditor(0)
            settle()
            val sheet = ShadowDialog.getLatestDialog()
            val insertButton = sheet.findViewById<View>(R.id.editNoteInsertButton)
            saveScreenshot(sheet.window!!.decorView, "edit_note_es_large")

            assertTrue("${insertButton.height}", insertButton.height >= 48 * context.resources.displayMetrics.density)
        }
    }

    // Searching the library

    @Test
    fun aSearchWithNoMatchSaysSoAndOffersToFindTheSong() {
        on<SongLibraryActivity>(Intent(context, SongLibraryActivity::class.java)) { activity ->
            activity.findViewById<EditText>(R.id.songLibrarySearchEditText).setText(" Blister in the Sun ")
            settle()
            saveScreenshot(activity.window.decorView, "library_no_match_dark")

            assertEquals(
                activity.getString(R.string.song_library_no_match_title, "Blister in the Sun"), activity.text(R.id.songLibraryEmptyTitleTextView)
            )
            activity.view(R.id.songLibraryFindButton).performClick()
            settle()
            val nameField = ShadowDialog.getLatestDialog().findViewById<EditText>(R.id.findSongNameEditText)
            assertEquals("Blister in the Sun", nameField.text.toString())
        }
    }

    @Test
    fun aPlayerWithNoSongsOfTheirOwnIsStillToldHowToAddOne() {
        on<SongLibraryActivity>(Intent(context, SongLibraryActivity::class.java)) { activity ->
            activity.view(R.id.songLibraryMySongsChip).performClick()
            settle()

            assertEquals(activity.getString(R.string.song_library_empty_title), activity.text(R.id.songLibraryEmptyTitleTextView))
            assertFalse(activity.view(R.id.songLibraryFindButton).isVisible)
        }
    }

    // Songs from YouTube with no internet

    /** What the player's page calls when something happens. */
    private fun Activity.playerSays(event: String) {
        val bridge = shadowOf(findViewById<WebView>(R.id.songMediaWebView)).getJavascriptInterface("WaveFret")
        bridge.javaClass.getMethod(event).apply { isAccessible = true }.invoke(bridge)
        settle()
    }

    private fun checkAFailedLoadCanBeRetried(activity: Activity, statusId: Int, startId: Int) {
        val loading = activity.getString(R.string.play_along_loading)
        val failed = activity.getString(R.string.play_along_load_failed)
        val retry = activity.view(R.id.songMediaRetryButton)
        assertEquals(loading, activity.text(statusId))
        assertFalse(retry.isVisible)

        activity.playerSays("onLoadFailed")
        assertEquals("a failed load says so", failed, activity.text(statusId))
        assertTrue(retry.isShown)

        retry.performClick()
        settle()
        assertEquals(loading, activity.text(statusId))
        assertFalse(retry.isVisible)

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(1))
        assertEquals("so does one that never ends", failed, activity.text(statusId))
        assertFalse(activity.view(startId).isEnabled)

        activity.playerSays("onReady")
        assertTrue("a late one still works", activity.view(startId).isEnabled)
        assertFalse(retry.isVisible)
    }

    @Test
    fun playAlongSaysWhenTheSongDoesNotLoad() {
        val lesson = Exercise(
            title = "My cover", tuning = BassTunings.STANDARD, tempoBpm = 110, notes = listOf(TabNote(1, 0), TabNote(1, 3)),
            noteOnsetsMillis = listOf(1_000L, 1_300L), mediaSource = LessonMediaSource.YouTubeVideo("rY0WxgSXdEE")
        )
        AppContainer(context).importedExercisesRepository.save(lesson)
        on<PlayAlongActivity>(PlayAlongActivity.intentFor(context, lesson.title)) { activity ->
            checkAFailedLoadCanBeRetried(activity, R.id.playAlongFeedbackTextView, R.id.playAlongStartButton)
            activity.playerSays("onLoadFailed")
            saveScreenshot(activity.window.decorView, "play_along_offline_dark")
        }
    }

    /** Stopping a play-along keeps what was played, once, also after starting the song again. */
    @Test
    fun aPlayAlongStoppedEarlyCountsForTheDay() {
        val container = AppContainer(context)
        val lesson = Exercise(
            title = "Along", tuning = BassTunings.STANDARD, tempoBpm = 60, notes = listOf(TabNote(1, 0), TabNote(1, 3)),
            noteOnsetsMillis = listOf(1_000L, 1_300L), mediaSource = LessonMediaSource.YouTubeVideo("rY0WxgSXdEE")
        )
        container.importedExercisesRepository.save(lesson)
        on<PlayAlongActivity>(PlayAlongActivity.intentFor(context, lesson.title)) { activity ->
            for (hits in listOf(7, 7, 9, 0, 4)) activity.countHits(hits)
            assertEquals(13, container.playedNotes.notesOn(com.example.wavefret.common.time.LocalDay.of(System.currentTimeMillis())))
        }
    }

    @Test
    fun listenSaysWhenTheVideoDoesNotLoad() {
        on<ListenActivity>(ListenActivity.intentFor(context, "rY0WxgSXdEE")) { activity ->
            checkAFailedLoadCanBeRetried(activity, R.id.listenStatusTextView, R.id.listenToggleButton)
        }
    }

    @Test
    fun aSongThatLoadedInTimeIsNotCalledFailedLater() {
        on<ListenActivity>(ListenActivity.intentFor(context, "rY0WxgSXdEE")) { activity ->
            activity.playerSays("onReady")
            val ready = activity.text(R.id.listenStatusTextView)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(1))

            assertEquals(ready, activity.text(R.id.listenStatusTextView))
        }
    }

    // Finding a song with no internet

    private fun request(isPage: Boolean) = object : WebResourceRequest {
        override fun getUrl(): Uri = Uri.parse("https://example.com/")
        override fun isForMainFrame() = isPage
        override fun isRedirect() = false
        override fun hasGesture() = false
        override fun getMethod() = "GET"
        override fun getRequestHeaders() = emptyMap<String, String>()
    }

    private val noInternet: WebResourceError? = null

    @Test
    fun theFinderSaysWhenAPageDoesNotLoadAndTriesAgain() {
        on<SongFinderActivity>(SongFinderActivity.intentFor(context, "My song", SongFinderActivity.SearchKind.TAB)) { activity ->
            val webView = activity.findViewById<WebView>(R.id.songFinderWebView)
            val client = shadowOf(webView).webViewClient
            val useButton = activity.view(R.id.songFinderUseButton)
            val errorPanel = activity.view(R.id.songFinderErrorPanel)
            assertFalse("there is no page to use yet", useButton.isEnabled)

            client.onPageStarted(webView, "https://example.com/", null)
            client.onReceivedError(webView, request(isPage = false), noInternet)
            client.onPageCommitVisible(webView, "https://example.com/")
            assertTrue("a missing picture doesn't matter", useButton.isEnabled)
            assertFalse(errorPanel.isVisible)

            client.onPageStarted(webView, "https://example.com/", null)
            client.onReceivedError(webView, request(isPage = true), noInternet)
            client.onPageFinished(webView, "https://example.com/")
            settle()
            saveScreenshot(activity.window.decorView, "song_finder_offline_dark")
            assertTrue(errorPanel.isShown)
            assertFalse(useButton.isEnabled)

            activity.view(R.id.songFinderRetryButton).performClick()
            assertFalse(errorPanel.isVisible)
            assertEquals(1, shadowOf(webView).reloadInvocations)
            client.onPageFinished(webView, "https://example.com/")
            assertTrue(useButton.isEnabled)
        }
    }

    // Ear training

    @Test
    fun aNoteCanBeNamedOnlyOnceItHasBeenHeard() {
        on<EarTrainingActivity>(Intent(context, EarTrainingActivity::class.java)) { activity ->
            val choices = activity.findViewById<ViewGroup>(R.id.earTrainingChoiceGroup)
            val hint = activity.view(R.id.earTrainingListeningTextView)
            assertTrue("no answers yet", choices.children.none { it.isEnabled })
            assertTrue("and the screen says why", hint.isShown)

            runBlocking { activity.onQuestionHeard() }
            assertTrue(choices.children.all { it.isEnabled })
            assertFalse(hint.isShown)

            choices.getChildAt(0).performClick()
            assertTrue(activity.view(R.id.earTrainingNextButton).isShown)
            runBlocking { activity.onQuestionHeard() }
            assertTrue("one answer per note", choices.children.none { it.isEnabled })
        }
    }
}
