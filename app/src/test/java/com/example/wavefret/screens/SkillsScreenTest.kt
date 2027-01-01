package com.example.wavefret.screens

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.AppContainer
import com.example.wavefret.R
import com.example.wavefret.common.audio.Chime
import com.example.wavefret.common.audio.ChimePlayer
import com.example.wavefret.common.audio.PluckedStringSynthesizer
import com.example.wavefret.common.music.DailyTuningCheck
import com.example.wavefret.common.music.NoteMapper
import com.example.wavefret.common.player.PlayedNotes
import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.practice.accompany.AccompanyActivity
import com.example.wavefret.practice.accompany.FollowActivity
import com.example.wavefret.practice.accompany.GuitarProgressions
import com.example.wavefret.practice.chords.ChordsActivity
import com.example.wavefret.practice.chords.NameChordActivity
import com.example.wavefret.practice.reading.ReadingActivity
import com.example.wavefret.skills.SkillsActivity
import com.google.android.material.chip.Chip
import com.google.android.material.textfield.TextInputLayout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Reading, chords and playing with a guitarist, each from its own screen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class SkillsScreenTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()

    private inline fun <reified A : Activity> on(intent: Intent = Intent(application, A::class.java), noinline check: (A) -> Unit) {
        ActivityScenario.launch<A>(intent).use { it.onActivity(check) }
    }

    private fun Activity.text(id: Int) = findViewById<TextView>(id).text.toString()
    private fun Activity.click(id: Int) = findViewById<View>(id).performClick()
    private fun Activity.chip(groupId: Int, label: String) =
        findViewById<ViewGroup>(groupId).let { group -> (0 until group.childCount).map { group.getChildAt(it) as Chip }.first { it.text == label } }

    private val chimes = mutableListOf<Chime>()

    @Before
    fun hearChimes() { ChimePlayer.onPlay = { chimes += it } }

    @Before
    fun tuneFirst() = DailyTuningCheck(application).markDone(LocalDay.of(System.currentTimeMillis()))

    @After
    fun stopHearingChimes() { ChimePlayer.onPlay = {} }

    private fun settle() = shadowOf(Looper.getMainLooper()).idle()

    @Test
    fun everySkillOpensItsScreen() = on<SkillsActivity> { activity ->
        settle()
        saveScreenshot(activity.window.decorView, "skills_dark")
        for (row in listOf(R.id.skillNeck, R.id.skillAccompany, R.id.skillChords, R.id.skillNameChord, R.id.skillReading, R.id.skillEarTraining)) {
            activity.click(row)
            assertTrue(shadowOf(activity).nextStartedActivity != null)
        }
    }

    @Test
    fun aReadNoteLeadsToTheNextOneByItself() = on<ReadingActivity> { activity ->
        settle()
        saveScreenshot(activity.window.decorView, "reading_dark")
        fun play(midi: Int) = repeat(5) { activity.onPitch(NoteMapper.frequencyOf(midi)) }
        for (midi in listOf(28, 33, 38, 43)) play(midi)

        assertTrue(activity.text(R.id.readingFeedbackTextView), activity.text(R.id.readingFeedbackTextView).startsWith("Yes!"))
        assertEquals("wrong notes are silent", listOf(Chime.RIGHT), chimes)
        settle()
        saveScreenshot(activity.window.decorView, "reading_right_dark")
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(4))
        assertFalse(activity.text(R.id.readingFeedbackTextView).startsWith("Yes!"))
    }

    @Test
    fun aStringOutOfTuneIsNotCalledAWrongNote() = on<ReadingActivity> { activity ->
        settle()
        val midi = NoteMapper.frequencyOf(listOf(28, 33, 38, 43)[activity.shownNote.notes.single().stringIndex])

        repeat(6) { activity.onPitch(midi * 0.974) }

        assertTrue(activity.text(R.id.readingFeedbackTextView), "too low" in activity.text(R.id.readingFeedbackTextView))
        assertTrue("the tuner is one tap away", activity.findViewById<View>(R.id.readingTunerButton).isVisible)
        assertEquals(emptyList<Chime>(), chimes)
        repeat(6) { activity.onPitch(midi) }
        assertTrue("and the note still counts at the first try: " + activity.text(R.id.readingStreakTextView), "1/8" in activity.text(R.id.readingStreakTextView))
    }

    @Test
    fun theChordScreenSaysWhichNoteIsMissing() = on<ChordsActivity> { activity ->
        fun play(vararg midis: Int) {
            val sound = PluckedStringSynthesizer().pluckTogether(midis.map(NoteMapper::frequencyOf), 8192, 44100)
            repeat(3) { activity.onSound(sound.copyOfRange(4096, 8192).map { it * 0.3f }.toFloatArray(), 44100) }
        }
        play(31)
        assertTrue(activity.text(R.id.chordsResultTextView), activity.text(R.id.chordsResultTextView).contains("can't hear D"))
        settle()
        saveScreenshot(activity.window.decorView, "chords_dark")
        play(31, 38)
        assertEquals("That's the whole chord!", activity.text(R.id.chordsResultTextView))
        play(31, 38)
        play(31)
        assertEquals("only the whole chord chimes, and only once", listOf(Chime.RIGHT), chimes)
        assertEquals("what was right stays on screen", "That's the whole chord!", activity.text(R.id.chordsResultTextView))

        activity.chip(R.id.chordsShapeChipGroup, "Major").performClick()
        activity.click(R.id.chordsNotationButton)
        settle()
        assertEquals("G, D, B · E3 + A5 + G4", activity.text(R.id.chordsNotesTextView))
        settle()
        saveScreenshot(activity.window.decorView, "chords_staff_dark")
    }

    @Test
    fun theChordLessonsAreOneTapFromTheTopAndSayWhatTheyTeach() = on<ChordsActivity> { activity ->
        val scroll = activity.findViewById<View>(R.id.chordsScrollView)
        settle()
        saveScreenshot(activity.window.decorView, "chords_top")
        assertEquals("See the 7 chord lessons", activity.text(R.id.chordsLessonsButton))
        activity.click(R.id.chordsLessonsButton)
        settle()
        assertTrue("it goes to them", scroll.scrollY > 0)
        saveScreenshot(activity.window.decorView, "chords_lessons")

        val first = activity.findViewById<android.view.ViewGroup>(R.id.chordsLessonsGroup).getChildAt(0) as TextView
        assertEquals("Two-note chords\nPluck two strings at once", first.text.toString())
    }

    @Test
    fun theChordCheckStopsListeningOnceTheChordIsRight() {
        shadowOf(application).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
        on<ChordsActivity> { activity ->
            activity.click(R.id.chordsCheckButton)
            assertEquals("Stop", activity.text(R.id.chordsCheckButton))
            val chord = PluckedStringSynthesizer().pluckTogether(listOf(31, 38).map(NoteMapper::frequencyOf), 8192, 44100)
            repeat(2) { activity.onSound(chord.copyOfRange(4096, 8192).map { it * 0.3f }.toFloatArray(), 44100) }

            assertEquals("Check mine", activity.text(R.id.chordsCheckButton))
            assertEquals("That's the whole chord!", activity.text(R.id.chordsResultTextView))
        }
    }

    @Test
    fun whateverIsPlayedGetsItsName() = on<NameChordActivity> { activity ->
        fun strum(vararg midis: Int) {
            val sound = PluckedStringSynthesizer().pluckTogether(midis.map(NoteMapper::frequencyOf), 88_200, 44_100)
            activity.onSound(null)
            for (from in 0..sound.size - 4096 step 2048) activity.onSound(sound.copyOfRange(from, from + 4096).map { it * 0.3f }.toFloatArray())
        }
        settle()
        saveScreenshot(activity.window.decorView, "name_chord_start")
        strum(31, 38, 47)
        assertEquals("G", activity.text(R.id.nameChordNameTextView))
        assertEquals("Notes: G, D, B", activity.text(R.id.nameChordNotesTextView))
        settle()
        saveScreenshot(activity.window.decorView, "name_chord_dark")
        strum(33)
        assertEquals("A", activity.text(R.id.nameChordNameTextView))
        assertEquals("That's one note. Pluck two or more strings to make a chord.", activity.text(R.id.nameChordNotesTextView))
        assertTrue("naming is not answering", chimes.isEmpty())
        activity.showChord(emptyList())
        assertEquals("?", activity.text(R.id.nameChordNameTextView))
        assertEquals("I couldn't tell that one. Let it ring, or play it somewhere quieter.", activity.text(R.id.nameChordNotesTextView))
    }

    @Test
    fun namedChordsCountForTheDay() = on<NameChordActivity> { activity ->
        val today = LocalDay.of(System.currentTimeMillis())
        fun played() = AppContainer(application).playedNotes.notesOn(today)
        val before = played()
        activity.showChord(listOf(31, 38))
        assertEquals(before + PlayedNotes.PER_ANSWER, played())
        activity.showChord(listOf(31, 38))
        activity.showChord(listOf(33))
        activity.showChord(emptyList())
        assertEquals("the same one again, one note or nothing clear adds nothing", before + PlayedNotes.PER_ANSWER, played())
    }

    @Test
    @Config(qualifiers = "es-rES-w411dp-h891dp-notnight-xxhdpi", fontScale = 1.5f)
    fun namingAChordFitsInLargeSpanish() = on<NameChordActivity> { activity ->
        activity.showChord(listOf(31, 37, 44))
        settle()
        saveScreenshot(activity.window.decorView, "name_chord_es_large")
    }

    @Test
    fun chordsWithACapoBecomeABassLine() = on<AccompanyActivity> { activity ->
        settle()
        saveScreenshot(activity.window.decorView, "accompany_dark")
        activity.findViewById<TextView>(R.id.accompanyChordsEditText).text = "Do Sol Lam Fa"
        activity.chip(R.id.accompanyCapoChipGroup, "2").performClick()
        activity.click(R.id.accompanyWriteButton)

        val lesson = AppContainer(application).importedExercisesRepository.listExercises().single()
        assertEquals("Bass line: D A Bm G", lesson.title)
        assertEquals("D is the first root", 38, listOf(28, 33, 38, 43)[lesson.notes.first().stringIndex] + lesson.notes.first().fret)
    }

    @Test
    fun aWordThatIsNotAChordIsPointedOut() = on<AccompanyActivity> { activity ->
        activity.findViewById<TextView>(R.id.accompanyChordsEditText).text = "C hello"
        activity.click(R.id.accompanyFollowButton)

        assertNull(shadowOf(activity).nextStartedActivity)
        assertTrue(activity.findViewById<TextInputLayout>(R.id.accompanyChordsLayout).error.toString().contains("hello"))
    }

    @Test
    fun theNextChordAlwaysShows() {
        lateinit var follow: Intent
        on<AccompanyActivity> { activity ->
            activity.click(R.id.accompanyFollowButton)
            follow = shadowOf(activity).nextStartedActivity
        }
        on<FollowActivity>(follow) { activity ->
            activity.show(3.2)
            assertEquals("G", activity.text(R.id.followNowTextView))
            assertEquals("Next: D", activity.text(R.id.followNextTextView).substringBefore(" ("))
            assertTrue("and where it is", "string" in activity.text(R.id.followNextTextView) || "·" in activity.text(R.id.followNextTextView))
            settle()
        saveScreenshot(activity.window.decorView, "follow_dark")

            for (bar in 0 until 16) activity.run.onNote(activity.run.chords[bar].bassPitchClass + 24, (bar + 1) * 3.0)
            activity.showResult()
            assertEquals(listOf(Chime.ALL_DONE), chimes)
            assertTrue(activity.findViewById<View>(R.id.followFasterButton).isVisible)
            settle()
        saveScreenshot(activity.window.decorView, "follow_result_dark")
        }
    }

    /** The names of the chords, not their degrees: a beginner can read them. */
    @Test
    fun commonProgressionsAreWrittenAsChords() = on<AccompanyActivity> { activity ->
        activity.chip(R.id.accompanyProgressionChipGroup, "Am G F E").performClick()
        assertEquals("Am G F E", activity.text(R.id.accompanyChordsEditText))
        activity.chip(R.id.accompanyKeyChipGroup, "Em").performClick()
        assertEquals("Em D C B", activity.text(R.id.accompanyChordsEditText))
        activity.chip(R.id.accompanyNamesChipGroup, "Do Re Mi").performClick()
        assertEquals("Mim Re Do Si", activity.text(R.id.accompanyChordsEditText))
        activity.chip(R.id.accompanyProgressionChipGroup, "Sol Re Mim Do").performClick()
        assertEquals("Sol Re Mim Do", activity.text(R.id.accompanyChordsEditText))
    }

    @Test
    fun theNotesAreFoundBeforeTheyGoByInTime() {
        shadowOf(application).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
        val chords = GuitarProgressions.ALL.first().inKey(GuitarProgressions.KEYS.first())
        on<FollowActivity>(FollowActivity.intentFor(application, chords, 4, 80, isSurprise = true)) { activity ->
            activity.click(R.id.followStartButton)
            settle()
            val wanted = activity.finding.chords
            assertEquals(wanted[0].name(latin = false), activity.text(R.id.followNowTextView))
            assertTrue(activity.findViewById<View>(R.id.followSkipButton).isVisible)
            saveScreenshot(activity.window.decorView, "follow_find")

            activity.onNoteWhileFinding(wanted[0].bassPitchClass + 25)
            assertEquals("another note changes nothing", 0, activity.finding.foundCount)
            activity.onNoteWhileFinding(wanted[0].bassPitchClass + 24)
            assertEquals(listOf(Chime.RIGHT), chimes)
            assertEquals(wanted[1].name(latin = false), activity.text(R.id.followNowTextView))

            activity.click(R.id.followSkipButton)
            // The microphone closes on another thread
            for (attempt in 1..100) if (activity.needsFinding) { settle(); Thread.sleep(20) }
            assertFalse("the guitar starts at once", activity.needsFinding)
            assertFalse(activity.findViewById<View>(R.id.followSkipButton).isVisible)
            assertEquals("Stop", activity.text(R.id.followStartButton))
        }
    }

    @Test
    fun aHardRunGoesBackToTheNotesAndSlowsDown() {
        val chords = GuitarProgressions.ALL.first().inKey(GuitarProgressions.KEYS.first())
        on<FollowActivity>(FollowActivity.intentFor(application, chords, 4, 80, isSurprise = true)) { activity ->
            activity.showResult()

            assertTrue(activity.text(R.id.followStatusTextView), "70 BPM" in activity.text(R.id.followStatusTextView))
            assertTrue(activity.needsFinding)
        }
    }

    @Test
    fun followingCanBeStoppedAndStartedAgain() {
        shadowOf(application).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
        val chords = GuitarProgressions.ALL.first().inKey(GuitarProgressions.KEYS.first())
        on<FollowActivity>(FollowActivity.intentFor(application, chords, 4, 80, isSurprise = true)) { activity ->
            repeat(2) {
                activity.click(R.id.followStartButton)
                settle()
                assertEquals("Stop", activity.text(R.id.followStartButton))
                activity.click(R.id.followStartButton)
                settle()
                assertEquals("Start", activity.text(R.id.followStartButton))
            }
            assertTrue(activity.findViewById<View>(R.id.followOtherChordsButton).isVisible)
        }
    }

    /** Spanish, a small phone and text half as big again. */
    @Test
    @Config(qualifiers = "es-rMX-w360dp-h640dp-notnight-xhdpi", fontScale = 1.5f)
    fun everythingFitsASmallPhoneWithLargeText() {
        on<ReadingActivity> { settle(); saveScreenshot(it.window.decorView, "reading_es_large") }
        on<ChordsActivity> { settle(); saveScreenshot(it.window.decorView, "chords_es_large") }
        on<AccompanyActivity> { activity ->
            settle()
            saveScreenshot(activity.window.decorView, "accompany_es_large")
            activity.click(R.id.accompanyFollowButton)
            on<FollowActivity>(shadowOf(activity).nextStartedActivity) { settle(); saveScreenshot(it.window.decorView, "follow_es_large") }
        }
    }

    /** Four strings at once were never recognised, and nothing said why. */
    @Test
    fun theChordScreenSaysWhichStringsToPluck() = on<ChordsActivity> { activity ->
        activity.chip(R.id.chordsRootChipGroup, "A").performClick()
        assertEquals("A, E · A0 + D2", activity.text(R.id.chordsNotesTextView))
        val pluck = activity.text(R.id.chordsPluckTextView)
        assertEquals("Pluck A and D together, thumb on the lowest. Keep E and G quiet with a spare finger.", pluck)
        settle()
        saveScreenshot(activity.window.decorView, "chords_pluck")

        val all = PluckedStringSynthesizer().pluckTogether(listOf(28, 33, 38, 43).map(NoteMapper::frequencyOf), 44100, 44100)
        for (at in 4096..24000 step 2048) activity.onSound(all.copyOfRange(at, at + 4096).map { it * 0.3f }.toFloatArray(), 44100)
        val result = activity.text(R.id.chordsResultTextView)
        assertTrue(result, "only A and D" in result)
        assertEquals("the strings stay on screen", pluck, activity.text(R.id.chordsPluckTextView))
        assertEquals(emptyList<Chime>(), chimes)
    }
}
