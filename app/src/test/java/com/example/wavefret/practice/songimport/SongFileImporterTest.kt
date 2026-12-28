package com.example.wavefret.practice.songimport

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.practice.TabNote
import com.example.wavefret.practice.TabTextParser
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream

class SongFileImporterTest {

    private val tuning = BassTunings.STANDARD
    private val positionFinder = FretboardPositionFinder(tuning)
    private val songFileImporter = SongFileImporter(
        songFileFormatDetector = SongFileFormatDetector(),
        songImporter = SongImporter(AsciiTabParser(tuning), TabTextParser(tuning)),
        musicXmlFileReader = MusicXmlFileReader(),
        musicXmlBassParser = MusicXmlBassParser(tuning, positionFinder),
        midiFileParser = MidiFileParser(),
        guitarProFileParser = GuitarProFileParser(),
        noteEventsLessonBuilder = NoteEventsLessonBuilder(tuning, positionFinder)
    )

    private val oneNoteMidi: ByteArray = ByteArrayOutputStream().apply {
        write("MThd".toByteArray()); write(byteArrayOf(0, 0, 0, 6, 0, 0, 0, 1, 0x01, 0xE0.toByte()))
        val track = byteArrayOf(0, 0x90.toByte(), 33, 100, 0x83.toByte(), 0x60, 0x80.toByte(), 33, 0, 0, 0xFF.toByte(), 0x2F, 0)
        write("MTrk".toByteArray()); write(byteArrayOf(0, 0, 0, track.size.toByte())); write(track)
    }.toByteArray()

    @Test
    fun midiFileBecomesATimedLessonNamedAfterTheFile() {
        val outcome = songFileImporter.import("Billie Jean.mid", "audio/midi", oneNoteMidi, titleOverride = "")

        val lesson = (outcome as SongImportOutcome.Imported).exercise
        assertEquals("Billie Jean", lesson.title)
        assertEquals(listOf(TabNote(1, 0)), lesson.notes)
        assertEquals(listOf(0L), lesson.noteOnsetsMillis)
    }

    @Test
    fun titleOverrideWins() {
        val outcome = songFileImporter.import("x.mid", null, oneNoteMidi, titleOverride = "My groove")

        assertEquals("My groove", (outcome as SongImportOutcome.Imported).exercise.title)
    }

    @Test
    fun asciiTabTextFileIsImported() {
        val outcome = songFileImporter.import("riff.txt", "text/plain", "G|-----|\nD|-----|\nA|--2--|\nE|-----|".toByteArray(), "")

        assertEquals(listOf(TabNote(1, 2)), (outcome as SongImportOutcome.Imported).exercise.notes)
    }

    /** Chat apps rename what they carry. */
    @Test
    fun aSharedSongKeepsItsOwnNameWhateverTheFileIsCalled() {
        fun titleOf(text: String) = (songFileImporter.import("DOC-0042.txt", "text/plain", text.toByteArray(), "") as SongImportOutcome.Imported).exercise.title

        assertEquals("Our song", titleOf("title: Our song\nE0 A0"))
        assertEquals("a file without a title is called like the file", "DOC-0042", titleOf("E0 A0"))
        assertEquals("DOC-0042", titleOf("G|-----|\nD|-----|\nA|--2--|\nE|-----|"))
    }

    @Test
    fun aTextFarLongerThanAnySongIsRefused() {
        val outcome = songFileImporter.import("x.txt", "text/plain", "E0 ".repeat(200_000).toByteArray(), "")

        assertEquals(SongImportOutcome.Failed(com.example.wavefret.practice.LessonProblem.UNSUPPORTED_FILE), outcome)
    }

    @Test
    fun audioIsHandedOnForTranscription() {
        val outcome = songFileImporter.import("song.mp3", "audio/mpeg", byteArrayOf(1, 2, 3), "")

        assertEquals(SongImportOutcome.NeedsAudioTranscription, outcome)
    }

    @Test
    fun pdfOrPhotoExplainsHowToConvertIt() {
        val outcome = songFileImporter.import("partitura.pdf", "application/pdf", "%PDF".toByteArray(), "")

        assertEquals(SongImportOutcome.NeedsTextRecognition, outcome)
    }

    @Test
    fun unreadableFileGivesAReason() {
        val outcome = songFileImporter.import("broken.mid", "audio/midi", "MThd-broken".toByteArray(), "")

        assertEquals(SongImportOutcome.Failed(LessonProblem.NO_BASS_NOTES), outcome)
    }

    @Test
    fun oldGuitarProFilesAreExplained() {
        val outcome = songFileImporter.import("song.gp5", null, byteArrayOf(0x18), "")

        assertEquals(SongImportOutcome.Failed(LessonProblem.OLD_GUITAR_PRO), outcome)
    }

    @Test
    fun aTextFileThatIsNoTabSaysSo() {
        val outcome = songFileImporter.import("lyrics.txt", "text/plain", "Am G C F, sing along".toByteArray(), "")

        assertEquals(SongImportOutcome.Failed(LessonProblem.NO_TAB_IN_TEXT), outcome)
    }

    @Test
    fun otherFilesAreNotSupported() {
        val outcome = songFileImporter.import("letter.docx", null, byteArrayOf(0x18, 0x02), "")

        assertEquals(SongImportOutcome.Failed(LessonProblem.UNSUPPORTED_FILE), outcome)
    }
}
