package com.example.wavefret.common.player

import com.example.wavefret.common.storage.AppStorageDirectoryProvider
import java.io.File

/**
 * Remembers how much was played on each day outside finished runs: notes
 * read, chords, answers by ear, runs stopped early. Enough of it makes the
 * day count, whichever screen it was played on. It counts notes and not
 * minutes, so that nobody is punished for slow notes or rests.
 *
 * Days are numbered where the player was when they played, so travelling
 * later changes nothing.
 *
 * @property appStorageDirectoryProvider Root of the app's storage. Type: AppStorageDirectoryProvider
 */
class PlayedNotes(private val appStorageDirectoryProvider: AppStorageDirectoryProvider) {

    /**
     * @property notes Right notes played. Type: Int
     * @property isFull Whether every part of the day's practice was done. Type: Boolean
     */
    private data class PlayedDay(val notes: Int = 0, val isFull: Boolean = false)

    /** Local day numbers that count. Type: Set<Long> */
    val countedDays: Set<Long> get() = load().filterValues { it.isFull || it.notes >= NOTES_FOR_A_DAY }.keys

    /** Local day numbers on which all of the day's practice was done. Type: Set<Long> */
    val fullDays: Set<Long> get() = load().filterValues { it.isFull }.keys

    /**
     * @param day Local day number. Type: Long
     * @return Notes played on it outside finished runs. Type: Int
     */
    fun notesOn(day: Long): Int = load()[day]?.notes ?: 0

    /**
     * @param day Local day number. Type: Long
     * @param notes Right notes to add to it. Type: Int
     * @return True if they were the ones that made the day count. Type: Boolean
     */
    fun add(day: Long, notes: Int): Boolean {
        val days = load()
        val before = days[day] ?: PlayedDay()
        val after = before.copy(notes = before.notes + notes)
        save(days + (day to after))
        return before.notes < NOTES_FOR_A_DAY && after.notes >= NOTES_FOR_A_DAY
    }

    /**
     * @param day Local day number on which all of the day's practice was done. Type: Long
     * @return Unit
     */
    fun markFull(day: Long) {
        val days = load()
        val before = days[day] ?: PlayedDay()
        if (!before.isFull) save(days + (day to before.copy(isFull = true)))
    }

    /** @return What was played on each day; unreadable lines are skipped. Type: Map<Long, PlayedDay> */
    private fun load(): Map<Long, PlayedDay> {
        val file = file().takeIf { it.exists() } ?: return emptyMap()
        return file.readLines().mapNotNull { line ->
            val fields = line.split(FIELD_SEPARATOR)
            if (fields.size != FIELD_COUNT) return@mapNotNull null
            val day = fields[0].toLongOrNull() ?: return@mapNotNull null
            val notes = fields[1].toIntOrNull() ?: return@mapNotNull null
            day to PlayedDay(notes, fields[2].toBoolean())
        }.toMap()
    }

    /**
     * @param days What was played on each day. Type: Map<Long, PlayedDay>
     * @return Unit
     */
    private fun save(days: Map<Long, PlayedDay>) =
        file().writeText(days.entries.joinToString("") { (day, played) -> listOf(day, played.notes, played.isFull).joinToString(FIELD_SEPARATOR) + "\n" })

    /** @return The file. Type: File */
    private fun file(): File = File(appStorageDirectoryProvider.baseDirectoryPath(), FILE_NAME)

    companion object {

        /** What finding a note, a chord or an answer is worth: it takes longer than playing the next note of a song. Type: Int */
        const val PER_ANSWER = 2

        /** As much as a short lesson: about two minutes of a skill. */
        private const val NOTES_FOR_A_DAY = 20
        private const val FILE_NAME = "played_notes.tsv"
        private const val FIELD_SEPARATOR = "\t"
        private const val FIELD_COUNT = 3
    }
}
