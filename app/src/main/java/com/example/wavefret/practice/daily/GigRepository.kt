package com.example.wavefret.practice.daily

import com.example.wavefret.common.storage.AppStorageDirectoryProvider
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Remembers the date the player prepares for, one at a time, in a small
 * file inside the app's own storage. Name and titles are URL-encoded, so
 * they may contain anything.
 *
 * @property appStorageDirectoryProvider Where the file goes. Type: AppStorageDirectoryProvider
 */
class GigRepository(private val appStorageDirectoryProvider: AppStorageDirectoryProvider) {

    /** @return The date being prepared for, or null if there is none. Type: Gig? */
    fun load(): Gig? {
        val fields = file().takeIf { it.exists() }?.readText()?.split(FIELD_SEPARATOR) ?: return null
        if (fields.size < FIELDS_BEFORE_TITLES) return null
        return try {
            Gig(decode(fields[0]), fields[1].toLong(), fields[2].toLong(), fields.drop(FIELDS_BEFORE_TITLES).map(::decode).map { it.removeSuffix(SECOND_HALF) }.distinct())
        } catch (damagedFile: IllegalArgumentException) {
            null
        }
    }

    /**
     * @param gig The date to prepare for, or null to forget it. Type: Gig?
     * @return Unit
     */
    fun save(gig: Gig?) {
        if (gig == null) {
            file().delete()
            return
        }
        file().writeText((listOf(encode(gig.name), gig.day, gig.startDay) + gig.titles.map(::encode)).joinToString(FIELD_SEPARATOR))
    }

    /**
     * @param text Any text. Type: String
     * @return It without separators. Type: String
     */
    private fun encode(text: String): String = URLEncoder.encode(text, Charsets.UTF_8.name())

    /**
     * @param text What [encode] made. Type: String
     * @return The original text. Type: String
     */
    private fun decode(text: String): String = URLDecoder.decode(text, Charsets.UTF_8.name())

    /** @return The file. Type: File */
    private fun file(): File = File(appStorageDirectoryProvider.baseDirectoryPath(), FILE_NAME)

    private companion object {
        const val FILE_NAME = "gig.tsv"
        const val FIELD_SEPARATOR = "\t"
        const val FIELDS_BEFORE_TITLES = 3

        /** Las Mañanitas came as two lessons up to version 0.38. */
        const val SECOND_HALF = ", second half"
    }
}
