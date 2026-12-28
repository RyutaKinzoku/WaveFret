package com.example.wavefret.practice.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.pdf.PdfDocument
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.FileProvider
import com.example.wavefret.R
import com.example.wavefret.common.audio.AacFileWriter
import com.example.wavefret.common.audio.PluckedStringSynthesizer
import com.example.wavefret.common.audio.songSoundOf
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.LessonPlaybackSchedule
import com.example.wavefret.practice.PlayedOrder
import com.example.wavefret.practice.ScheduledNote
import com.example.wavefret.practice.toSynthNote
import com.example.wavefret.recording.RecordingSharer
import java.io.File
import java.io.IOException

/**
 * What a song can be sent as.
 *
 * @property label Whom it is for. Type: Int
 * @property explanation What they do with it. Type: Int
 * @property icon Its picture. Type: Int
 * @property extension What its file's name ends with. Type: String
 * @property mimeType Its type for other apps. Type: String
 */
enum class SongFormat(
    @param:StringRes val label: Int, @param:StringRes val explanation: Int, @param:DrawableRes val icon: Int, val extension: String, val mimeType: String
) {
    /** WaveFret's own text, which another WaveFret adds to its library. */
    WAVEFRET(R.string.share_song_wavefret, R.string.share_song_wavefret_body, R.drawable.ic_library_music, ".wavefret.txt", "text/plain"),

    /** A printed sheet with staff and tab. */
    PDF(R.string.share_song_pdf, R.string.share_song_pdf_body, R.drawable.ic_image, ".pdf", "application/pdf"),

    /** The song played by the synthesized bass, repeats included. */
    AUDIO(R.string.share_song_audio, R.string.share_song_audio_body, R.drawable.ic_hear, ".m4a", "audio/mp4")
}

/**
 * Writes a song to a file and opens Android's share sheet for it. Nothing is
 * sent until the player picks an app there.
 *
 * @param context Context whose cache holds the files. Type: Context
 */
class SongSharer(private val context: Context) {

    /**
     * Writes the file, so not for the main thread. Audio takes a few seconds and can be cancelled.
     *
     * @param song Song to send. Type: Exercise
     * @param format What to send it as. Type: SongFormat
     * @return An intent that asks which app to send it with. Type: Intent
     * @throws IOException If the phone has no room for the file.
     */
    @Throws(IOException::class)
    suspend fun intentFor(song: Exercise, format: SongFormat): Intent {
        val file = File(File(context.cacheDir, FOLDER_NAME).apply { mkdirs() }, SharedSong.fileNameOf(song.title) + format.extension)
        when (format) {
            SongFormat.WAVEFRET -> file.writeText(SharedSong.textOf(song))
            SongFormat.PDF -> writePdf(song, file)
            SongFormat.AUDIO -> writeAudio(song, file)
        }
        val contentUri = FileProvider.getUriForFile(context, context.packageName + RecordingSharer.AUTHORITY_SUFFIX, file)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = format.mimeType
            putExtra(Intent.EXTRA_STREAM, contentUri)
            clipData = ClipData.newRawUri(file.name, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, context.getString(R.string.share_song_title))
    }

    /**
     * @param song Song to print. Type: Exercise
     * @param file Where to. Type: File
     * @return Unit
     */
    private fun writePdf(song: Exercise, file: File) {
        val painter = SheetPainter(context, song)
        val document = PdfDocument()
        try {
            repeat(painter.pageCount) { index ->
                val page = document.startPage(PdfDocument.PageInfo.Builder(SheetPainter.PAGE_WIDTH, SheetPainter.PAGE_HEIGHT, index + 1).create())
                painter.drawPage(page.canvas, index)
                document.finishPage(page)
            }
            file.outputStream().use(document::writeTo)
        } finally {
            document.close()
        }
    }

    /**
     * @param song Song to play. Type: Exercise
     * @param file Where to. Type: File
     * @return Unit
     */
    private suspend fun writeAudio(song: Exercise, file: File) {
        val notes = LessonPlaybackSchedule().schedule(PlayedOrder(song).lesson).map(ScheduledNote::toSynthNote)
        AacFileWriter(SAMPLE_RATE).write(songSoundOf(notes, PluckedStringSynthesizer(), SAMPLE_RATE), file)
    }

    private companion object {
        const val SAMPLE_RATE = 44_100

        /** Also named in `recording_file_paths.xml`. */
        const val FOLDER_NAME = "shared"
    }
}
