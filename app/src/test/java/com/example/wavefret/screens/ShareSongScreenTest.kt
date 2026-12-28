package com.example.wavefret.screens

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.R
import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.LessonEditorActivity
import com.example.wavefret.practice.Notation
import com.example.wavefret.practice.PracticeActivity
import com.example.wavefret.practice.SongLibraryActivity
import com.example.wavefret.practice.TabTextParser
import com.example.wavefret.practice.share.SheetPainter
import com.example.wavefret.practice.share.SongFormat
import com.example.wavefret.practice.share.SongSharer
import com.google.android.material.appbar.MaterialToolbar
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File

/** A song leaves the phone as a file for WaveFret or as a sheet for anyone. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi", shadows = [PdfOnPaper::class])
class ShareSongScreenTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val song = TabTextParser(BassTunings.STANDARD).parse(
        """
        title: My song
        tempo: 80
        key: 1
        A5+D5+G4 /A17+D17+G16 A5 ^A7 E3
        A3 D0 D2 G0 E1
        beats: 1 3 0.5 0.5 5 0.3333333333333333 0.3333333333333333 0.3333333333333333 1.5 2
        rests: 0 0 0.5+1+2 0 0 0 0 0 0 0.5 2
        bar: 4
        """.trimIndent()
    )
    private val longSong = song.repeated(30)

    /** Each test has its own folders, but the provider remembers the first ones. */
    @Before
    fun forgetTheFoldersOfTheLastTest() {
        val remembered = FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }
        (remembered.get(null) as MutableMap<*, *>).clear()
    }

    private fun Exercise.repeated(times: Int) = copy(
        notes = List(times) { notes }.flatten(),
        rhythm = requireNotNull(rhythm).let { whole ->
            whole.with(List(times) { whole.noteBeats }.flatten(), List(times) { whole.rests.dropLast(1) }.flatten() + listOf(whole.rests.last()))
        }
    )

    private fun pictureOf(painter: SheetPainter, page: Int): Bitmap {
        val picture = Bitmap.createBitmap(SheetPainter.PAGE_WIDTH * 2, SheetPainter.PAGE_HEIGHT * 2, Bitmap.Config.ARGB_8888)
        picture.eraseColor(Color.WHITE)
        painter.drawPage(Canvas(picture).apply { scale(2f, 2f) }, page)
        return picture
    }

    private fun save(picture: Bitmap, name: String) =
        File("build/screenshots").apply { mkdirs() }.resolve("$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }

    @Test
    fun theSheetIsDarkOnWhiteEvenAtNightAndStaysInsideItsMargins() {
        val painter = SheetPainter(application, song)
        val picture = pictureOf(painter, 0)
        save(picture, "sheet_short")

        assertEquals(1, painter.pageCount)
        val inked = (0 until picture.height step 2).flatMap { y -> (0 until picture.width step 2).filter { Color.luminance(picture.getPixel(it, y)) < 0.3f }.map { x -> x to y } }
        assertTrue("something is written", inked.size > 500)
        assertTrue(inked.all { (x, y) -> x in 60..picture.width - 60 && y in 60..picture.height - 60 })
    }

    @Test
    fun aLongSongTakesSeveralPages() {
        val painter = SheetPainter(application, longSong)
        repeat(minOf(2, painter.pageCount)) { save(pictureOf(painter, it), "sheet_long_${it + 1}") }

        assertTrue("${painter.pageCount}", painter.pageCount in 2..8)
    }

    private fun sent(format: SongFormat, sentSong: Exercise = song): Pair<Intent, Uri> {
        val send = requireNotNull(IntentCompat.getParcelableExtra(runBlocking { SongSharer(application).intentFor(sentSong, format) }, Intent.EXTRA_INTENT, Intent::class.java))
        return send to requireNotNull(IntentCompat.getParcelableExtra(send, Intent.EXTRA_STREAM, Uri::class.java))
    }

    @Test
    fun thePdfIsAPdf() {
        val (send, file) = sent(SongFormat.PDF, longSong)

        assertEquals("application/pdf", send.type)
        assertEquals("My song.pdf", file.lastPathSegment)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        val bytes = requireNotNull(application.contentResolver.openInputStream(file)).use { it.readBytes() }
        assertEquals(listOf("%PDF") + (1..SheetPainter(application, longSong).pageCount).map { "page $it" }, bytes.decodeToString().lines())
    }

    /** Without a phone's encoder the samples pass through as they are, two bytes each. */
    @Test
    fun theAudioIsTheWholeSongWithItsRepeats() {
        fun secondsOf(sentSong: Exercise): Double {
            val (send, file) = sent(SongFormat.AUDIO, sentSong)
            assertEquals("audio/mp4", send.type)
            assertEquals("My song.m4a", file.lastPathSegment)
            return requireNotNull(application.contentResolver.openInputStream(file)).use { it.readBytes().size } / 2.0 / 44_100
        }
        val fourBars = TabTextParser(BassTunings.STANDARD).parse(
            "title: My song\ntempo: 240\nE0 A0 D0 G0 E1 A1\nbeats: 4 4 4 2 1 1\nrests: 0 0 0 0 1 0 1\nbar: 4"
        )
        assertEquals("the notes and the rests between them", 17 * 0.25, secondsOf(fourBars), 0.8)
        val repeated = fourBars.copy(notes = fourBars.notes.mapIndexed { index, note -> if (index == 0) note.copy(notation = Notation(repeatTimes = 5)) else note })
        assertEquals("the first bar four times more", 4 * 1.0, secondsOf(repeated) - secondsOf(fourBars), 0.05)
    }

    /** Editing a song from Practice left the old copy underneath, whose Share button did nothing. */
    @Test
    fun aSongChangedMeanwhileIsShownAndSharedAsItIsNow() {
        val songs = AppContainer(application).importedExercisesRepository
        songs.save(song)
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentFor(application, song.title)).use { scenario ->
            scenario.moveToState(Lifecycle.State.CREATED)
            songs.save(longSong)
            scenario.moveToState(Lifecycle.State.RESUMED)
            scenario.onActivity { activity ->
                assertTrue("${longSong.noteCount} notes" in activity.findViewById<TextView>(R.id.practiceExerciseDetailTextView).text)
                songs.delete(song.title)
                activity.findViewById<MaterialToolbar>(R.id.topAppBar).menu.performIdentifierAction(R.id.practiceShareMenuItem, 0)
                shadowOf(Looper.getMainLooper()).idle()
                assertNotNull("never silent", ShadowDialog.getLatestDialog())
            }
        }
    }

    @Test
    fun savingAnEditLeavesNoOldCopyOfTheSongUnderneath() {
        AppContainer(application).importedExercisesRepository.save(song)
        ActivityScenario.launch<LessonEditorActivity>(LessonEditorActivity.intentFor(application, song, song.title)).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<View>(R.id.lessonEditorSaveButton).performClick()
                val practice = shadowOf(activity).nextStartedActivity
                assertEquals(PracticeActivity::class.java.name, practice.component?.className)
                assertTrue(practice.flags and Intent.FLAG_ACTIVITY_CLEAR_TOP != 0)
            }
        }
    }

    @Test
    fun theWaveFretFileOpensInAnotherLibrary() {
        val (send, file) = sent(SongFormat.WAVEFRET)
        assertEquals("text/plain", send.type)
        assertEquals("My song.wavefret.txt", file.lastPathSegment)

        val open = Intent(application, SongLibraryActivity::class.java).setAction(Intent.ACTION_VIEW).setDataAndType(file, "text/plain")
        ActivityScenario.launch<SongLibraryActivity>(open).use { waitFor { AppContainer(application).importedExercisesRepository.listExercises().isNotEmpty() } }
        assertEquals(listOf(song), AppContainer(application).importedExercisesRepository.listExercises())
    }

    @Test
    fun anyFilesAppCanOpenASongWithWaveFret() {
        val open = Intent(Intent.ACTION_VIEW).addCategory(Intent.CATEGORY_DEFAULT).setDataAndType(Uri.parse("content://files/song.txt"), "text/plain")

        assertNotNull(application.packageManager.resolveActivity(open.setPackage(application.packageName), 0))
    }

    @Test
    fun theSongOfThePlayerHasAShareButtonThatAsksWhoItIsFor() {
        AppContainer(application).importedExercisesRepository.save(song)
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentFor(application, "Habanera")).use { scenario ->
            scenario.onActivity { assertFalse(it.findViewById<MaterialToolbar>(R.id.topAppBar).menu.findItem(R.id.practiceShareMenuItem).isVisible) }
        }
        ActivityScenario.launch<PracticeActivity>(PracticeActivity.intentFor(application, song.title)).use { scenario ->
            scenario.onActivity { activity ->
                val menu = activity.findViewById<MaterialToolbar>(R.id.topAppBar).menu
                shadowOf(Looper.getMainLooper()).idle()
                saveScreenshot(activity.window.decorView, "practice_own_song")
                assertTrue(menu.findItem(R.id.practiceShareMenuItem).isVisible)
                menu.performIdentifierAction(R.id.practiceShareMenuItem, 0)
                shadowOf(Looper.getMainLooper()).idle()
                val dialog = ShadowDialog.getLatestDialog() as androidx.appcompat.app.AlertDialog
                assertEquals(SongFormat.entries.size, dialog.listView.adapter.count)
                saveScreenshot(requireNotNull(dialog.window).decorView, "share_dialog")
                val row = dialog.listView.getChildAt(SongFormat.PDF.ordinal)
                assertFalse("a row that takes the tap itself never reaches the list", row.isClickable || row.isFocusable)
                dialog.listView.performItemClick(row, SongFormat.PDF.ordinal, 0)
                var started: Intent? = null
                waitFor { started = started ?: shadowOf(activity).nextStartedActivity; started != null }
                assertEquals(Intent.ACTION_CHOOSER, started?.action)
            }
        }
    }

    private fun waitFor(isDone: () -> Boolean) {
        repeat(200) {
            shadowOf(Looper.getMainLooper()).idle()
            if (isDone()) return
            Thread.sleep(20)
        }
        assertTrue("it never happened", isDone())
    }
}
