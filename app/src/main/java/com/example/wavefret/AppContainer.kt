package com.example.wavefret

import android.content.Context
import androidx.core.os.ConfigurationCompat
import com.example.wavefret.common.music.BassTunings
import com.example.wavefret.common.permission.MicrophonePermissionManager
import com.example.wavefret.common.permission.SystemPermissionChecker
import com.example.wavefret.common.player.PlayedNotes
import com.example.wavefret.common.storage.AppStorageDirectoryProvider
import com.example.wavefret.common.storage.ExternalAppStorageDirectoryProvider
import com.example.wavefret.common.time.Clock
import com.example.wavefret.common.time.DateFormatter
import com.example.wavefret.common.time.DurationFormatter
import com.example.wavefret.common.time.LocalDay
import com.example.wavefret.common.time.SystemClock
import com.example.wavefret.common.time.SystemDateFormatter
import com.example.wavefret.practice.BuiltInExercises
import com.example.wavefret.practice.Exercise
import com.example.wavefret.practice.PlayedOrder
import com.example.wavefret.practice.TabTextParser
import com.example.wavefret.practice.TabTextWriter
import com.example.wavefret.practice.daily.DailySet
import com.example.wavefret.practice.daily.DailySetPlanner
import com.example.wavefret.practice.daily.DailyStep
import com.example.wavefret.practice.daily.GigRepository
import com.example.wavefret.practice.daily.Today
import com.example.wavefret.practice.jam.JamProfileRepository
import com.example.wavefret.practice.progression.DifficultyScorer
import com.example.wavefret.practice.progression.ExerciseProgression
import com.example.wavefret.practice.progression.PracticeResultsRepository
import com.example.wavefret.practice.progression.PracticeStatsCalculator
import com.example.wavefret.practice.showpiece.SetlistRepository
import com.example.wavefret.practice.showpiece.Showpiece
import com.example.wavefret.practice.songimport.ImportedExercisesRepository
import java.util.Locale
import java.util.TimeZone

/**
 * Composition root: builds the app's shared dependencies exactly once per
 * screen, so Activities depend on this container instead of each
 * constructing infrastructure themselves.
 *
 * @property context Context used to build Android-backed dependencies. Type: Context
 */
class AppContainer(private val context: Context) {

    /** Shared microphone permission policy, used by any feature needing RECORD_AUDIO. Type: MicrophonePermissionManager */
    val microphonePermissionManager: MicrophonePermissionManager by lazy {
        MicrophonePermissionManager(SystemPermissionChecker(context))
    }

    /** Shared clock, used anywhere a timestamp is needed. Type: Clock */
    val clock: Clock by lazy { SystemClock() }

    /** Shared date formatter, used anywhere a timestamp is displayed. Type: DateFormatter */
    val dateFormatter: DateFormatter by lazy {
        SystemDateFormatter(ConfigurationCompat.getLocales(context.resources.configuration)[0] ?: Locale.getDefault())
    }

    /** Shared duration formatter, used anywhere a length of time is displayed. Type: DurationFormatter */
    val durationFormatter: DurationFormatter by lazy { DurationFormatter() }

    /** Shared app storage location, used by any feature that reads or writes files. Type: AppStorageDirectoryProvider */
    val appStorageDirectoryProvider: AppStorageDirectoryProvider by lazy {
        ExternalAppStorageDirectoryProvider(context)
    }

    /** Parser for WaveFret tab text in standard tuning. Type: TabTextParser */
    val tabTextParser: TabTextParser by lazy { TabTextParser(BassTunings.STANDARD) }

    /** Exercises shipped with the app. Type: BuiltInExercises */
    val builtInExercises: BuiltInExercises by lazy { BuiltInExercises(tabTextParser) }

    /** Songs the player imported. Type: ImportedExercisesRepository */
    val importedExercisesRepository: ImportedExercisesRepository by lazy {
        ImportedExercisesRepository(appStorageDirectoryProvider, TabTextWriter(), tabTextParser)
    }

    /** History of completed practice runs. Type: PracticeResultsRepository */
    val practiceResultsRepository: PracticeResultsRepository by lazy {
        PracticeResultsRepository(appStorageDirectoryProvider)
    }

    /** What was played on each day outside finished runs. Type: PlayedNotes */
    val playedNotes: PlayedNotes by lazy { PlayedNotes(appStorageDirectoryProvider) }

    /** What the jam remembers about the player and phone. Type: JamProfileRepository */
    val jamProfileRepository: JamProfileRepository by lazy { JamProfileRepository(appStorageDirectoryProvider) }

    /** Riffs the player is learning to play for people. Type: SetlistRepository */
    val setlistRepository: SetlistRepository by lazy { SetlistRepository(appStorageDirectoryProvider) }

    /**
     * @param title Title of a lesson. Type: String
     * @return It as a riff that joins the player's list now. Type: Showpiece
     */
    fun newShowpiece(title: String): Showpiece = Showpiece.startedFrom(title, practiceResultsRepository.listResults())

    /**
     * @param title Title of a lesson. Type: String
     * @return Its place in the player's list, or as it would join it. Type: Showpiece
     */
    fun showpieceNamed(title: String): Showpiece = setlistRepository.load().pieceNamed(title) ?: newShowpiece(title)

    /** The date the player prepares for. Type: GigRepository */
    val gigRepository: GigRepository by lazy { GigRepository(appStorageDirectoryProvider) }

    /** Decides what to play today. Type: DailySetPlanner */
    val dailySetPlanner: DailySetPlanner by lazy { DailySetPlanner(exerciseProgression) }

    /** @return Today's practice as it stands. Type: DailySet */
    fun dailySet(): DailySet = dailySetPlanner.plan(
        practiceResultsRepository.listResults(), LocalDay.of(clock.currentTimeMillis()), setlistRepository.load(), allExercises(), gigRepository.load()
    )

    /**
     * Compares the day with how it was before a run, and remembers it as a full one if the run ended it.
     *
     * @param before Today's practice before the run. Type: DailySet
     * @return What the run changed. Type: DailyStep
     */
    fun dailyStepSince(before: DailySet): DailyStep = DailyStep(before, dailySet()).also { step ->
        if (step.isDayDone) playedNotes.markFull(LocalDay.of(clock.currentTimeMillis()))
    }

    /** @return Today at a glance. Type: Today */
    fun today(): Today {
        val nowMillis = clock.currentTimeMillis()
        val set = dailySet()
        val stats = PracticeStatsCalculator().calculate(
            practiceResultsRepository.listResults(), nowMillis, TimeZone.getDefault().getOffset(nowMillis), playedNotes.countedDays
        )
        val fullDays = playedNotes.fullDays + if (set.isDone) setOf(LocalDay.of(nowMillis)) else emptySet()
        return Today(set, stats, fullDays.size)
    }

    /** Difficulty ordering, mastery and recommendations. Type: ExerciseProgression */
    val exerciseProgression: ExerciseProgression by lazy { ExerciseProgression(DifficultyScorer()) }

    /** @return Built-in exercises followed by imported songs, their repeats written out as they are played. Type: List<Exercise> */
    fun allExercises(): List<Exercise> = builtInExercises.all() + importedExercisesRepository.listExercises().map { PlayedOrder(it).lesson }

    /**
     * @param title One of the player's own songs. Type: String
     * @return It with its repeat signs, to edit or share, or null if there is none. Type: Exercise?
     */
    fun writtenSong(title: String): Exercise? = importedExercisesRepository.listExercises().lastOrNull { it.title == title }
}
