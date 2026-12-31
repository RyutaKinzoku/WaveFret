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
        if (!file.exists()) return Setlist()
        val lines = file.readLines()
        val pieces = lines.mapNotNull(::pieceOrNull)
        val joined = if (lines.firstOrNull() == HALVES_JOINED) pieces else withHalvesJoined(pieces)
        return Setlist(joined.distinctBy { it.title }.map(::afterKnownHalf))
    }

    /**
     * @param setlist List to keep. Type: Setlist
     * @return Unit
     */
    fun save(setlist: Setlist) {
        file().writeText(HALVES_JOINED + "\n" + setlist.pieces.joinToString("") { piece ->
            listOf(
                URLEncoder.encode(piece.title, Charsets.UTF_8.name()), piece.stepsDone,
                piece.firstPercent ?: NOTHING, piece.bestPercent ?: NOTHING, piece.roughRuns,
                piece.part?.first ?: NOTHING, piece.part?.last ?: NOTHING,
                piece.goodRuns, piece.daysFromMemory, piece.lastDayFromMemory ?: NOTHING, piece.lastDayPlayedAgain ?: NOTHING,
                piece.memorizedPhrases.sorted().joinToString(PASSAGE_SEPARATOR).ifEmpty { NOTHING },
                piece.comebacks
            ).joinToString(FIELD_SEPARATOR, postfix = "\n")
        })
    }

    /**
     * @param line One saved line. Type: String
     * @return Its riff, or null if the line is damaged. Type: Showpiece?
     */
    private fun pieceOrNull(line: String): Showpiece? {
        val fields = line.split(FIELD_SEPARATOR)
        if (fields.size !in KNOWN_FIELD_COUNTS) return null
        val firstNote = fields[5].toIntOrNull()
        val lastNote = fields[6].toIntOrNull()
        val stepsDone = fields[1].toIntOrNull()?.coerceIn(0, ShowStep.entries.size) ?: return null
        // Learning a riff counts as its first day; before 0.35 days were not saved
        val fewestDays = if (stepsDone == ShowStep.entries.size) 1 else 0
        return Showpiece(
            title = runCatching { URLDecoder.decode(fields[0], Charsets.UTF_8.name()) }.getOrNull() ?: return null,
            stepsDone = stepsDone,
            firstPercent = fields[2].toIntOrNull(),
            bestPercent = fields[3].toIntOrNull(),
            roughRuns = fields[4].toIntOrNull() ?: 0,
            part = if (firstNote != null && lastNote != null && firstNote in 0..lastNote) firstNote..lastNote else null,
            goodRuns = fields.getOrNull(7)?.toIntOrNull()?.coerceAtLeast(0) ?: 0,
            daysFromMemory = fields.getOrNull(8)?.toIntOrNull()?.coerceIn(fewestDays, Showpiece.DAYS_TO_STICK) ?: fewestDays,
            lastDayFromMemory = fields.getOrNull(9)?.toLongOrNull(),
            lastDayPlayedAgain = fields.getOrNull(10)?.toLongOrNull(),
            memorizedPhrases = fields.getOrNull(11).orEmpty().split(PASSAGE_SEPARATOR).mapNotNull(String::toIntOrNull).toSet(),
            comebacks = fields.getOrNull(12)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        )
    }

    /**
     * Up to version 0.38 Las Mañanitas came as two lessons. What was learned
     * of them carries over: a known first half leads on to the second, and
     * two known halves leave only the whole song from memory.
     *
     * @param pieces Riffs as saved then. Type: List<Showpiece>
     * @return Them with the song listed once. Type: List<Showpiece>
     */
    private fun withHalvesJoined(pieces: List<Showpiece>): List<Showpiece> {
        val first = pieces.find { it.title == JOINED_TITLE }
        val second = pieces.find { it.title == SECOND_HALF_TITLE }
        val joined = when {
            first == null || first.part != null -> first ?: Showpiece(JOINED_TITLE)
            !first.isReady -> first.copy(part = FIRST_HALF)
            second?.isReady == true -> Showpiece(JOINED_TITLE, stepsDone = ShowStep.FROM_MEMORY.ordinal)
            else -> (second ?: Showpiece(JOINED_TITLE)).copy(title = JOINED_TITLE, part = SECOND_HALF)
        }
        return pieces.map { if (it.title == JOINED_TITLE || it.title == SECOND_HALF_TITLE) joined else it }
    }

    /**
     * @param piece A riff. Type: Showpiece
     * @return Las Mañanitas moved on once the half being learned is known: to the second half, then to
     *   the whole song from memory. Anything else as it is. Type: Showpiece
     */
    private fun afterKnownHalf(piece: Showpiece): Showpiece = when {
        piece.title != JOINED_TITLE || !piece.isReady -> piece
        piece.part == FIRST_HALF -> Showpiece(JOINED_TITLE, part = SECOND_HALF)
        piece.part == SECOND_HALF -> Showpiece(JOINED_TITLE, stepsDone = ShowStep.FROM_MEMORY.ordinal)
        else -> piece
    }

    /** @return The list's file. Type: File */
    private fun file(): File = File(appStorageDirectoryProvider.baseDirectoryPath(), FILE_NAME)

    private companion object {
        const val FILE_NAME = "setlist.tsv"
        const val FIELD_SEPARATOR = "\t"
        const val PASSAGE_SEPARATOR = ","

        /** Lists saved up to version 0.34, up to 0.47, up to 0.50, and now. */
        val KNOWN_FIELD_COUNTS = setOf(7, 11, 12, 13)
        const val NOTHING = "-"

        /** First line of lists saved since version 0.39. */
        const val HALVES_JOINED = "#0.39"
        const val JOINED_TITLE = "Las Mañanitas"
        const val SECOND_HALF_TITLE = "Las Mañanitas, second half"
        val FIRST_HALF = 0..29
        val SECOND_HALF = 30..59
    }
}
