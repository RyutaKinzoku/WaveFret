package com.example.wavefret.practice.showpiece

import com.example.wavefret.common.storage.AppStorageDirectoryProvider
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Keeps the [Setlist] in a tab-separated file in app storage, one riff per
 * line in the player's order. Titles are URL-encoded so nothing in them can
 * break the format.
 *
 * @property appStorageDirectoryProvider Root of the app's storage. Type: AppStorageDirectoryProvider
 */
class SetlistRepository(private val appStorageDirectoryProvider: AppStorageDirectoryProvider) {

    /** @return The saved list; unreadable lines are skipped. Type: Setlist */
    fun load(): Setlist {
        val file = file()
        return Setlist(if (file.exists()) file.readLines().mapNotNull(::pieceOrNull).distinctBy { it.title } else emptyList())
    }

    /**
     * @param setlist List to keep. Type: Setlist
     * @return Unit
     */
    fun save(setlist: Setlist) {
        file().writeText(setlist.pieces.joinToString("") { piece ->
            listOf(
                URLEncoder.encode(piece.title, Charsets.UTF_8.name()), piece.stepsDone,
                piece.firstPercent ?: NOTHING, piece.bestPercent ?: NOTHING, piece.roughRuns
            ).joinToString(FIELD_SEPARATOR, postfix = "\n")
        })
    }

    /**
     * @param line One saved line. Type: String
     * @return Its riff, or null if the line is damaged. Type: Showpiece?
     */
    private fun pieceOrNull(line: String): Showpiece? {
        val fields = line.split(FIELD_SEPARATOR)
        if (fields.size != FIELD_COUNT) return null
        return Showpiece(
            title = runCatching { URLDecoder.decode(fields[0], Charsets.UTF_8.name()) }.getOrNull() ?: return null,
            stepsDone = fields[1].toIntOrNull()?.coerceIn(0, ShowStep.entries.size) ?: return null,
            firstPercent = fields[2].toIntOrNull(),
            bestPercent = fields[3].toIntOrNull(),
            roughRuns = fields[4].toIntOrNull() ?: 0
        )
    }

    /** @return The list's file. Type: File */
    private fun file(): File = File(appStorageDirectoryProvider.baseDirectoryPath(), FILE_NAME)

    private companion object {
        const val FILE_NAME = "setlist.tsv"
        const val FIELD_SEPARATOR = "\t"
        const val FIELD_COUNT = 5
        const val NOTHING = "-"
    }
}
