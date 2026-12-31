package com.example.wavefret.backup

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.common.appearance.AppearancePreferencesStore
import com.example.wavefret.common.appearance.TextSize
import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.common.player.ExperiencePreference
import com.example.wavefret.common.player.PlayedNotes
import com.example.wavefret.common.player.PlayerExperience
import com.example.wavefret.common.storage.AppStorageDirectoryProvider
import com.example.wavefret.practice.ClickDelayStore
import com.example.wavefret.practice.LetterMemory
import com.example.wavefret.practice.TabTextParser
import com.example.wavefret.practice.TabTextWriter
import com.example.wavefret.practice.daily.Gig
import com.example.wavefret.practice.daily.GigRepository
import com.example.wavefret.practice.jam.JamProfile
import com.example.wavefret.practice.jam.JamProfileRepository
import com.example.wavefret.practice.playalong.LessonAudioStore
import com.example.wavefret.practice.progression.PracticeMode
import com.example.wavefret.practice.progression.PracticeResult
import com.example.wavefret.practice.progression.PracticeResultsRepository
import com.example.wavefret.practice.reminder.ReminderPreferencesStore
import com.example.wavefret.practice.showpiece.Setlist
import com.example.wavefret.practice.showpiece.SetlistRepository
import com.example.wavefret.practice.showpiece.Showpiece
import com.example.wavefret.practice.songimport.ImportedExercisesRepository
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Everything a player has made or earned moves to another WaveFret, or nothing changes at all. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ProgressBackupTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var oldApp: File
    private lateinit var newApp: File

    /** The phone switched itself off: nothing after it runs, not even clean-up. */
    private class PowerCut : Error()

    @Before
    fun setUp() {
        oldApp = folder.newFolder("old")
        newApp = folder.newFolder("new")
    }

    private fun storage(root: File) = object : AppStorageDirectoryProvider {
        override fun baseDirectoryPath(): String = root.path
    }

    private fun backup(root: File, onStep: () -> Unit = {}) = ProgressBackup(context, storage(root), onStep)
    private fun songs(root: File) = ImportedExercisesRepository(storage(root), TabTextWriter(), TabTextParser(BassTunings.STANDARD))
    private fun tab(title: String, source: String = "") =
        TabTextParser(BassTunings.STANDARD).parse("title: $title\ntempo: 90\n${source}E0 E3 A2")

    private fun play(root: File, songTitle: String, percent: Int) {
        songs(root).save(tab(songTitle))
        PracticeResultsRepository(storage(root)).record(PracticeResult(songTitle, PracticeMode.TEMPO, percent, 9, 1, DAY_MILLIS * 20_000))
        PlayedNotes(storage(root)).add(day = 19_990, notes = 50)
        SetlistRepository(storage(root)).save(Setlist(listOf(Showpiece(songTitle, stepsDone = 2, memorizedPhrases = setOf(0, 1)))))
        JamProfileRepository(storage(root)).save(JamProfile(level = percent / 10.0, bestRun = percent))
        GigRepository(storage(root)).save(Gig("Party", 20_100, 20_000, listOf(songTitle)))
        LessonAudioStore(storage(root)).store("a.mp3", songTitle.byteInputStream())
    }

    private fun prefer(textSize: TextSize, experience: PlayerExperience) {
        AppearancePreferencesStore(context).textSize = textSize
        ExperiencePreference(context).experience = experience
    }

    /** Everything a player would notice, read through the app's own classes. */
    private fun seen(root: File): List<Any?> = listOf(
        songs(root).listExercises(), PracticeResultsRepository(storage(root)).listResults(), PlayedNotes(storage(root)).countedDays,
        SetlistRepository(storage(root)).load(), JamProfileRepository(storage(root)).load(), GigRepository(storage(root)).load(),
        File(root, "lesson_audio").listFiles().orEmpty().map { it.name to it.readText() }.toSet(),
        AppearancePreferencesStore(context).textSize, ExperiencePreference(context).experience
    )

    private fun saved(root: File): ByteArray = ByteArrayOutputStream().also { backup(root).save(it, SAVED_AT) }.toByteArray()

    private fun zip(vararg entries: Pair<String, String>): ByteArray = ByteArrayOutputStream().also { bytes ->
        ZipOutputStream(bytes).use { zip -> entries.forEach { (name, text) -> zip.putNextEntry(ZipEntry(name)); zip.write(text.toByteArray()) } }
    }.toByteArray()

    private fun reasonFor(bytes: ByteArray): UnreadableProgressException.Reason =
        assertThrows(UnreadableProgressException::class.java) { backup(newApp).stage(bytes.inputStream()) }.reason

    @Test
    fun everythingMovesToAnotherApp() {
        play(oldApp, "My song", 90)
        prefer(TextSize.LARGE, PlayerExperience.KNOWS_SONGS)
        LetterMemory(context).onRight("G", 19_999)
        LetterMemory(context).onRight("G", 20_000)
        val before = seen(oldApp)
        val file = saved(oldApp)
        context.getSharedPreferences("note_letters", Context.MODE_PRIVATE).edit(commit = true) { clear() }
        prefer(TextSize.SMALL, PlayerExperience.NEW)

        val summary = backup(newApp).stage(file.inputStream())
        backup(newApp).restoreStaged()

        assertEquals(ProgressSummary(SAVED_AT, songs = 1, daysPlayed = 2), summary)
        assertEquals(before, seen(newApp))
        assertTrue(LetterMemory(context).isKnown("G"))
        assertFalse("Nothing is left behind", File(newApp, "restore").exists())
    }

    @Test
    fun whatTheFileDoesNotHaveIsCleared() {
        val file = saved(oldApp)
        play(newApp, "Newer song", 40)
        prefer(TextSize.LARGE, PlayerExperience.PLAYED_FOR_YEARS)

        backup(newApp).stage(file.inputStream())
        backup(newApp).restoreStaged()

        assertEquals(emptyList<Any>(), songs(newApp).listExercises())
        assertEquals(emptyList<Any>(), PracticeResultsRepository(storage(newApp)).listResults())
        assertEquals(TextSize.DEFAULT, AppearancePreferencesStore(context).textSize)
    }

    @Test
    fun lookingAtAFileChangesNothing() {
        play(oldApp, "My song", 90)
        play(newApp, "Newer song", 40)
        val before = seen(newApp)

        backup(newApp).stage(saved(oldApp).inputStream())
        assertEquals(before, seen(newApp))
        backup(newApp).recover()

        assertEquals(before, seen(newApp))
        assertFalse(File(newApp, "restore").exists())
    }

    @Test
    fun recordingsAndThePhonesOwnMeasurementsStayWhereTheyAre() {
        File(oldApp, "recordings").mkdirs()
        File(oldApp, "recordings/take.m4a").writeText("old take")
        File(newApp, "recordings").mkdirs()
        File(newApp, "recordings/take.m4a").writeText("new take")
        val clickDelay = context.getSharedPreferences("click_delay", Context.MODE_PRIVATE)
        clickDelay.edit(commit = true) { putLong("speaker", 40) }
        val file = saved(oldApp)
        clickDelay.edit(commit = true) { putLong("speaker", 90) }
        ReminderPreferencesStore(context).isOn = true

        backup(newApp).stage(file.inputStream())
        backup(newApp).restoreStaged()

        assertEquals("new take", File(newApp, "recordings/take.m4a").readText())
        assertEquals(90, clickDelay.getLong("speaker", 0))
        assertTrue(ReminderPreferencesStore(context).isOn)
    }

    @Test
    fun aPowerCutAtAnyStepLeavesTheOldProgressOrTheNew() {
        play(oldApp, "My song", 90)
        prefer(TextSize.LARGE, PlayerExperience.KNOWS_SONGS)
        val file = saved(oldApp)
        val whole = seen(oldApp)
        val outcomes = mutableSetOf<Boolean>()
        var cutAt = 0
        while (true) {
            val app = folder.newFolder()
            songs(app).save(tab("Newer song"))
            JamProfileRepository(storage(app)).save(JamProfile(level = 4.0))
            prefer(TextSize.SMALL, PlayerExperience.NEW)
            val before = seen(app)
            backup(app).stage(file.inputStream())
            var step = 0
            val finished = runCatching { backup(app) { if (step++ == cutAt) throw PowerCut() }.restoreStaged() }.isSuccess
            // The phone may die again while it puts things right
            for (secondCut in 0..RECOVERY_STEPS) {
                var recoveryStep = 0
                if (runCatching { backup(app) { if (recoveryStep++ == secondCut) throw PowerCut() }.recover() }.isSuccess) break
            }
            backup(app).recover()
            val after = seen(app)
            assertTrue("Cut at step $cutAt: $after", after == before || after == whole)
            assertFalse(File(app, "restore").exists())
            outcomes += after == whole
            if (finished) break
            cutAt++
        }
        assertTrue("Only $cutAt steps were tried", cutAt > 15)
        assertEquals(setOf(true, false), outcomes)
    }

    @Test
    fun aFailureHalfwayPutsEverythingBack() {
        play(oldApp, "My song", 90)
        play(newApp, "Newer song", 40)
        val before = seen(newApp)
        backup(newApp).stage(saved(oldApp).inputStream())
        var step = 0

        assertThrows(java.io.IOException::class.java) { backup(newApp) { if (step++ == 12) throw java.io.IOException("Disk") }.restoreStaged() }

        assertEquals(before, seen(newApp))
    }

    @Test
    fun aDamagedFileIsRefusedWhereverItIsCut() {
        play(oldApp, "My song", 90)
        play(newApp, "Newer song", 40)
        val before = seen(newApp)
        val file = saved(oldApp)
        val indexStart = file.asList().windowed(4).indexOf(listOf<Byte>(0x50, 0x4B, 0x01, 0x02))

        for (length in 0 until file.size - 1 step 97) {
            val reason = runCatching { backup(newApp).stage(file.copyOf(length).inputStream()) }.exceptionOrNull()
            // The index at the end repeats what was already read, so losing part of it loses nothing
            if (reason == null) assertTrue("Accepted at $length, before $indexStart", length >= indexStart)
            else assertTrue("$reason", reason is UnreadableProgressException)
        }
        val name = "files/practice_results.tsv".toByteArray().asList()
        val inTheResults = file.asList().windowed(name.size).indexOf(name) + name.size + 5
        val flipped = file.copyOf().also { it[inTheResults] = (it[inTheResults] + 1).toByte() }
        assertEquals(UnreadableProgressException.Reason.DAMAGED, reasonFor(flipped))
        assertEquals(before, seen(newApp))
    }

    @Test
    fun otherFilesAreRefused() {
        assertEquals(UnreadableProgressException.Reason.NOT_PROGRESS, reasonFor("Not a zip".toByteArray()))
        assertEquals(UnreadableProgressException.Reason.NOT_PROGRESS, reasonFor(ByteArray(0)))
        assertEquals(UnreadableProgressException.Reason.NOT_PROGRESS, reasonFor(zip("photo.txt" to "hi")))
        assertEquals(UnreadableProgressException.Reason.NEWER, reasonFor(zip(MANIFEST to "2\n5\n0\n")))
        assertEquals(UnreadableProgressException.Reason.NEWER, reasonFor(zip(MANIFEST to "1\n5\n1\n", "files/later_store.tsv" to "x")))
        assertEquals(UnreadableProgressException.Reason.DAMAGED, reasonFor(zip(MANIFEST to "1\n5\n2\n", "files/gig.tsv" to "x")))
        assertEquals(UnreadableProgressException.Reason.DAMAGED, reasonFor(zip(MANIFEST to "one")))
        assertEquals(UnreadableProgressException.Reason.DAMAGED, reasonFor(zip(MANIFEST to "1\n5\n1\n", "preferences/player" to "no tabs")))
    }

    @Test
    fun aFileCannotWriteOutsideItsPlace() {
        for (name in listOf("../evil.txt", "files/../../evil.txt", "files/imported_tabs/../../evil", "files/imported_tabs/..", "/evil", "files/imported_tabs/a/b", "files/imported_tabs/")) {
            assertThrows(name, UnreadableProgressException::class.java) {
                backup(newApp).stage(zip(MANIFEST to "1\n5\n1\n", name to "evil").inputStream())
            }
        }
        assertTrue(folder.root.walk().none { "evil" in it.name })
    }

    @Test
    fun everyKindOfPreferenceSurvives() {
        val preferences = context.getSharedPreferences("reading", Context.MODE_PRIVATE)
        preferences.edit(commit = true) {
            putBoolean("yes", true); putInt("int", 3); putLong("long", 3); putFloat("float", 0.5f)
            putString("text\t", "a\tb\nñ♯"); putStringSet("set", setOf("a,b", "", "c"))
        }
        val before = preferences.all
        val file = saved(oldApp)
        preferences.edit(commit = true) { clear().putInt("other", 1) }

        backup(newApp).stage(file.inputStream())
        backup(newApp).restoreStaged()

        assertEquals(before, preferences.all)
        assertEquals(3L, preferences.getLong("long", 0))
    }

    /** Written by 0.49.0, with a song made from a video: later versions must still open it. */
    @Test
    fun aFileFromTheFirstVersionStillOpens() {
        val bytes = requireNotNull(javaClass.getResourceAsStream("/progress-0.49.0.zip")).readBytes()

        assertEquals(2, backup(newApp).stage(bytes.inputStream()).songs)
        backup(newApp).restoreStaged()

        assertEquals(listOf("From a video", "Written here"), songs(newApp).listExercises().map { it.title })
        assertEquals(1, SetlistRepository(storage(newApp)).load().pieces.size)
        assertArrayEquals(arrayOf(90), PracticeResultsRepository(storage(newApp)).listResults().map { it.scorePercent }.toTypedArray())
    }

    /** A new store must be added to the backup, or left out on purpose. */
    @Test
    fun everyPlaceTheAppSavesToIsKnown() {
        val names = File("src/main/java").walk().filter { it.extension == "kt" }.flatMap { file ->
            Regex("const val (PREFERENCES_NAME|FILE_NAME|FOLDER_NAME) = \"([^\"]+)\"").findAll(file.readText()).map { it.groupValues[2] }
        }.toSet()
        val opened = File("src/main/java").walk().filter { it.extension == "kt" }.flatMap { file ->
            Regex("getSharedPreferences\\(([^,]+),").findAll(file.readText()).map { it.groupValues[1] }
        }.toSet() - setOf("PREFERENCES_NAME", "FILE_NAME", "name")

        assertEquals(emptySet<String>(), opened)
        assertEquals(names, ProgressContents.run { (FILES + FOLDERS + PREFERENCES + LEFT_OUT).toSet() })
    }

    private companion object {
        const val DAY_MILLIS = 86_400_000L
        const val SAVED_AT = 1_798_600_000_000L
        const val MANIFEST = "wavefret-progress.txt"
        const val RECOVERY_STEPS = 40
    }
}
