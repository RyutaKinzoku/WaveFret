package com.example.wavefret.backup

import android.content.Context
import com.example.wavefret.common.storage.AppStorageDirectoryProvider
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Saves the player's progress as one zip file and restores it, in this
 * WaveFret or another. A restore changes everything or nothing: the file is
 * unpacked and checked beside the current progress first, which is moved
 * aside and only deleted once the new one is in place. If the phone dies
 * halfway, [recover] puts the old progress back.
 *
 * Reads and writes files, so not for the main thread, and one call at a time.
 *
 * @param context Context used for the preferences. Type: Context
 * @property storage Root of the app's storage. Type: AppStorageDirectoryProvider
 * @property onStep Called before each change on disk; tests stop it there. Type: () -> Unit
 */
class ProgressBackup(context: Context, private val storage: AppStorageDirectoryProvider, private val onStep: () -> Unit = {}) {

    private val preferencesText = PreferencesText(context)
    private val root: File get() = File(storage.baseDirectoryPath())
    private val work: File get() = File(root, WORK_FOLDER)

    /** The chosen file, unpacked. */
    private val incoming: File get() = File(work, "incoming")

    /** The current progress while it is being moved aside; nothing new is in place yet. */
    private val leaving: File get() = File(work, "leaving")

    /** All of the progress as it was; from now on the new one goes in. */
    private val previous: File get() = File(work, "previous")

    /**
     * @param output Where the file goes; closed at the end. Type: OutputStream
     * @param nowMillis Current wall-clock time. Type: Long
     * @return Unit
     * @throws IOException If it can't be written.
     */
    @Throws(IOException::class)
    fun save(output: OutputStream, nowMillis: Long) = ZipOutputStream(output).use { zip ->
        val files = ProgressContents.FILES.map { File(root, it) } +
            ProgressContents.FOLDERS.flatMap { folder -> File(root, folder).listFiles().orEmpty().sortedBy { it.name } }
        val existing = files.filter { it.isFile }
        zip.putNextEntry(ZipEntry(MANIFEST))
        zip.write("$FORMAT\n$nowMillis\n${existing.size + ProgressContents.PREFERENCES.size}\n".toByteArray())
        existing.forEach { file ->
            zip.putNextEntry(ZipEntry(FILES_PREFIX + file.relativeTo(root).invariantSeparatorsPath))
            file.inputStream().use { it.copyTo(zip) }
        }
        ProgressContents.PREFERENCES.forEach { name ->
            zip.putNextEntry(ZipEntry(PREFERENCES_PREFIX + name))
            zip.write(preferencesText.read(name).toByteArray())
        }
    }

    /**
     * Unpacks a file and checks all of it, without changing any progress.
     *
     * @param input The file; read to the end, not closed. Type: InputStream
     * @return What is in it. Type: ProgressSummary
     * @throws UnreadableProgressException If it can't be restored.
     * @throws IOException If the phone has no room for it.
     */
    @Throws(IOException::class)
    fun stage(input: InputStream): ProgressSummary {
        recover()
        try {
            return unpack(ZipInputStream(input))
        } catch (failure: IOException) {
            work.deleteRecursively()
            throw if (failure is ZipException || failure is EOFException) UnreadableProgressException(UnreadableProgressException.Reason.DAMAGED, failure) else failure
        } catch (malformed: IllegalArgumentException) {
            work.deleteRecursively()
            throw UnreadableProgressException(UnreadableProgressException.Reason.DAMAGED, malformed)
        }
    }

    /**
     * @return What the app holds now. Type: ProgressSummary
     * @param nowMillis Current wall-clock time. Type: Long
     */
    fun current(nowMillis: Long): ProgressSummary = ProgressSummary.of(storage, nowMillis)

    /**
     * Replaces the current progress with the one unpacked by [stage].
     *
     * @return Unit
     * @throws IOException If it failed; the old progress is back.
     */
    @Throws(IOException::class)
    fun restoreStaged() {
        check(incoming.isDirectory) { "Nothing to restore" }
        try {
            moveAside()
            movable.forEach { name -> move(File(incoming, FILES_PREFIX + name), File(root, name)) }
            putPreferences(incoming)
            // From this moment the new progress is the one that stays
            move(previous, File(work, "finished"))
        } catch (failure: IOException) {
            recover()
            throw failure
        }
        step { work.deleteRecursively() }
    }

    /**
     * Undoes a restore that never finished, and removes what it left. Call it when the app starts.
     *
     * @return Unit
     * @throws IOException If the phone refuses to move a file; calling it again carries on.
     */
    @Throws(IOException::class)
    fun recover() {
        if (!work.exists()) return
        if (leaving.exists()) movable.forEach { name -> move(File(leaving, FILES_PREFIX + name), File(root, name)) }
        if (previous.exists()) {
            val wasThere = File(previous, INVENTORY).readLines().toSet()
            movable.forEach { name ->
                val old = File(previous, FILES_PREFIX + name)
                // Listed but not here: an earlier try already put it back
                if (old.exists() || name !in wasThere) step { File(root, name).deleteRecursively() }
                move(old, File(root, name))
            }
            putPreferences(previous)
        }
        step { work.deleteRecursively() }
    }

    /**
     * Moves the current progress out of the way, with a list of what there was.
     *
     * @return Unit
     */
    private fun moveAside() {
        step { File(leaving, PREFERENCES_PREFIX).mkdirs() }
        ProgressContents.PREFERENCES.forEach { name -> step { File(leaving, PREFERENCES_PREFIX + name).writeText(preferencesText.read(name)) } }
        step { File(leaving, INVENTORY).writeText(movable.filter { File(root, it).exists() }.joinToString("\n")) }
        movable.forEach { name -> move(File(root, name), File(leaving, FILES_PREFIX + name)) }
        move(leaving, previous)
    }

    /**
     * @param folder [incoming] or [previous]. Type: File
     * @return Unit
     */
    private fun putPreferences(folder: File) = ProgressContents.PREFERENCES.forEach { name ->
        val file = File(folder, PREFERENCES_PREFIX + name)
        step { preferencesText.replace(name, if (file.exists()) file.readText() else "") }
    }

    /**
     * @param from What to move, if it exists. Type: File
     * @param to Its new place, on the same disk. Type: File
     * @return Unit
     */
    private fun move(from: File, to: File) {
        if (!from.exists()) return
        step {
            to.parentFile?.mkdirs()
            if (!from.renameTo(to)) throw IOException("Could not move ${from.name}")
        }
    }

    /**
     * @param change One change on disk. Type: () -> Unit
     * @return Unit
     */
    private inline fun step(change: () -> Unit) {
        onStep()
        change()
    }

    /**
     * @param zip The file. Type: ZipInputStream
     * @return What is in it. Type: ProgressSummary
     */
    private fun unpack(zip: ZipInputStream): ProgressSummary {
        val first = try {
            zip.nextEntry
        } catch (notAZip: ZipException) {
            null
        }
        if (first?.name != MANIFEST) throw UnreadableProgressException(UnreadableProgressException.Reason.NOT_PROGRESS)
        val fields = zip.readBytes().decodeToString().lines()
        if (fields[0].toInt() > FORMAT) throw UnreadableProgressException(UnreadableProgressException.Reason.NEWER)
        require(fields.size > 2) { "Short manifest" }
        incoming.mkdirs()
        var count = 0
        generateSequence { zip.nextEntry }.forEach { entry ->
            val target = placeFor(entry.name) ?: throw UnreadableProgressException(UnreadableProgressException.Reason.NEWER)
            require(!target.exists()) { "Twice: ${entry.name}" }
            target.parentFile?.mkdirs()
            target.outputStream().use { zip.copyTo(it) }
            if (entry.name.startsWith(PREFERENCES_PREFIX)) preferencesText.check(target.readText())
            count++
        }
        require(count == fields[2].toInt()) { "Only $count entries" }
        val unpacked = object : AppStorageDirectoryProvider {
            override fun baseDirectoryPath(): String = File(incoming, FILES_PREFIX).path
        }
        return ProgressSummary.of(unpacked, fields[1].toLong())
    }

    /**
     * Only names this app writes have a place, so no entry can land anywhere else.
     *
     * @param name Name inside the zip. Type: String
     * @return Where it is unpacked, or null if it isn't a known name. Type: File?
     */
    private fun placeFor(name: String): File? {
        val inFiles = name.removePrefix(FILES_PREFIX)
        val folder = inFiles.substringBefore('/')
        val leaf = inFiles.substringAfter('/', missingDelimiterValue = "")
        val isKnown = when {
            name.startsWith(PREFERENCES_PREFIX) -> name.removePrefix(PREFERENCES_PREFIX) in ProgressContents.PREFERENCES
            !name.startsWith(FILES_PREFIX) -> false
            inFiles in ProgressContents.FILES -> true
            else -> folder in ProgressContents.FOLDERS && leaf.isNotEmpty() && leaf != "." && leaf != ".." && leaf.none { it == '/' || it == '\\' }
        }
        return if (isKnown) File(incoming, name) else null
    }

    private companion object {

        /** Raise it when what a known name holds changes so much that an older app would misread it. */
        const val FORMAT = 1
        const val MANIFEST = "wavefret-progress.txt"
        const val INVENTORY = "inventory.txt"
        const val FILES_PREFIX = "files/"
        const val PREFERENCES_PREFIX = "preferences/"
        const val WORK_FOLDER = "restore"
        val movable = ProgressContents.FILES + ProgressContents.FOLDERS
    }
}
