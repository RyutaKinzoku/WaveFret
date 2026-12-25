package com.example.wavefret.practice.jam

import com.example.wavefret.common.storage.AppStorageDirectoryProvider
import java.io.File
import java.util.Properties

/**
 * Keeps the [JamProfile] in a small readable file in app storage.
 *
 * @property appStorageDirectoryProvider Root of the app's storage. Type: AppStorageDirectoryProvider
 */
class JamProfileRepository(private val appStorageDirectoryProvider: AppStorageDirectoryProvider) {

    /** @return The saved profile; anything missing or unreadable is as for a new player. Type: JamProfile */
    fun load(): JamProfile {
        val file = file()
        if (!file.exists()) return JamProfile()
        val saved = Properties().apply { file.reader().use(::load) }
        val level = saved.getProperty(LEVEL)?.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 1.0
        return JamProfile(
            level = level,
            bestLevel = maxOf(level, saved.getProperty(BEST_LEVEL)?.toDoubleOrNull() ?: level),
            bestRun = saved.getProperty(BEST_RUN)?.toIntOrNull() ?: 0,
            setsPlayed = saved.getProperty(SETS_PLAYED)?.toIntOrNull() ?: 0,
            delaySeconds = saved.stringPropertyNames().filter { it.startsWith(DELAY_PREFIX) }
                .mapNotNull { key -> saved.getProperty(key).toDoubleOrNull()?.let { key.removePrefix(DELAY_PREFIX) to it } }.toMap()
        )
    }

    /**
     * @param profile Profile to keep. Type: JamProfile
     * @return Unit
     */
    fun save(profile: JamProfile) {
        val toSave = Properties().apply {
            setProperty(LEVEL, profile.level.toString())
            setProperty(BEST_LEVEL, profile.bestLevel.toString())
            setProperty(BEST_RUN, profile.bestRun.toString())
            setProperty(SETS_PLAYED, profile.setsPlayed.toString())
            profile.delaySeconds.forEach { (route, seconds) -> setProperty(DELAY_PREFIX + route, seconds.toString()) }
        }
        file().writer().use { toSave.store(it, null) }
    }

    /** @return The profile's file. Type: File */
    private fun file(): File = File(appStorageDirectoryProvider.baseDirectoryPath(), FILE_NAME)

    private companion object {
        const val FILE_NAME = "jam_profile.properties"
        const val LEVEL = "level"
        const val BEST_LEVEL = "bestLevel"
        const val BEST_RUN = "bestRun"
        const val SETS_PLAYED = "setsPlayed"
        const val DELAY_PREFIX = "delay."
    }
}
