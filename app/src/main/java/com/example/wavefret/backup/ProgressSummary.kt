package com.example.wavefret.backup

import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.common.player.PlayedNotes
import com.example.wavefret.common.storage.AppStorageDirectoryProvider
import com.example.wavefret.practice.TabTextParser
import com.example.wavefret.practice.TabTextWriter
import com.example.wavefret.practice.progression.PracticeResultsRepository
import com.example.wavefret.practice.progression.PracticeStatsCalculator
import com.example.wavefret.practice.songimport.ImportedExercisesRepository
import java.util.TimeZone

/**
 * What the player recognises some progress by.
 *
 * @property savedAtMillis When it was saved. Type: Long
 * @property songs The player's own songs in it. Type: Int
 * @property daysPlayed Different days with practice. Type: Int
 */
data class ProgressSummary(val savedAtMillis: Long, val songs: Int, val daysPlayed: Int) {

    companion object {

        /**
         * Counts with the app's own readers, so only what the app can open counts.
         *
         * @param storage Where the progress is. Type: AppStorageDirectoryProvider
         * @param savedAtMillis When it was saved. Type: Long
         * @return What is in it. Type: ProgressSummary
         */
        fun of(storage: AppStorageDirectoryProvider, savedAtMillis: Long): ProgressSummary {
            val stats = PracticeStatsCalculator().calculate(
                PracticeResultsRepository(storage).listResults(), savedAtMillis,
                TimeZone.getDefault().getOffset(savedAtMillis), PlayedNotes(storage).countedDays
            )
            val songs = ImportedExercisesRepository(storage, TabTextWriter(), TabTextParser(BassTunings.STANDARD)).listExercises()
            return ProgressSummary(savedAtMillis, songs.size, stats.daysPlayed)
        }
    }
}
