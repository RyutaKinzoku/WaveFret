package com.example.wavefret.backup

import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.wavefret.R
import com.example.wavefret.common.appearance.AppearancePreferencesStore
import com.example.wavefret.common.appearance.applyThemeMode
import com.example.wavefret.common.storage.ExternalAppStorageDirectoryProvider
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.FileNotFoundException
import java.io.IOException
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The two buttons that save progress to a file and restore it. The player
 * chooses the place in the phone's own file screen, so WaveFret needs no
 * permission. A file is only called saved after reading it back, and
 * nothing is replaced before a yes.
 *
 * Create it with its screen, as it registers for the file screen's answers.
 *
 * @property activity Screen with the buttons. Type: AppCompatActivity
 */
class ProgressPanel(private val activity: AppCompatActivity) {

    private val backup by lazy { ProgressBackup(activity.applicationContext, ExternalAppStorageDirectoryProvider(activity.applicationContext)) }
    private val placeLauncher = activity.registerForActivityResult(ActivityResultContracts.CreateDocument(FILE_TYPE)) { place -> place?.let(::save) }
    private val fileLauncher = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { file -> file?.let(::askToRestore) }

    /**
     * @param saveButton Saves the progress. Type: View
     * @param restoreButton Restores it. Type: View
     * @return Unit
     */
    fun bind(saveButton: View, restoreButton: View) {
        saveButton.setOnClickListener { placeLauncher.launch("WaveFret ${SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())}.zip") }
        // Some file apps don't know what a zip is, so every file can be chosen
        restoreButton.setOnClickListener { fileLauncher.launch(arrayOf("*/*")) }
    }

    /**
     * @param place Where the player wants the file. Type: Uri
     * @return Unit
     */
    private fun save(place: Uri) = work(R.string.progress_saving, R.string.progress_save_failed) {
        val resolver = activity.contentResolver
        val nowMillis = System.currentTimeMillis()
        val summary = onDisk {
            backup.save(resolver.openOutputStream(place, "wt") ?: throw FileNotFoundException(), nowMillis)
            val readBack = (resolver.openInputStream(place) ?: throw FileNotFoundException()).use(backup::stage)
            backup.recover()
            if (readBack != backup.current(nowMillis)) throw IOException("The file holds something else")
            readBack
        }
        say(R.string.progress_saved_title, activity.getString(R.string.progress_saved_body, contentsOf(summary)))
    }

    /**
     * @param file The file the player chose. Type: Uri
     * @return Unit
     */
    private fun askToRestore(file: Uri) = work(R.string.progress_reading, R.string.progress_read_failed) {
        val nowMillis = System.currentTimeMillis()
        val (chosen, current) = onDisk {
            (activity.contentResolver.openInputStream(file) ?: throw FileNotFoundException()).use(backup::stage) to backup.current(nowMillis)
        }
        val savedAt = DateFormat.getDateTimeInstance(DateFormat.LONG, DateFormat.SHORT).format(Date(chosen.savedAtMillis))
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.progress_restore_question)
            .setMessage(activity.getString(R.string.progress_restore_body, savedAt, contentsOf(chosen), contentsOf(current)))
            .setPositiveButton(R.string.progress_restore_yes) { _, _ -> restore() }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /**
     * Replaces the progress and starts again from Home, so that no open screen still shows the old one.
     *
     * @return Unit
     */
    private fun restore() = work(R.string.progress_restoring, R.string.progress_restore_failed) {
        withContext(NonCancellable) { onDisk { backup.restoreStaged() } }
        applyThemeMode(AppearancePreferencesStore(activity).themeMode)
        Toast.makeText(activity, R.string.progress_restored, Toast.LENGTH_LONG).show()
        val home = Intent().setClassName(activity, HOME_SCREEN)
        activity.startActivity(home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        activity.finish()
    }

    /**
     * Does some work behind a message that covers the screen, and explains it if it fails.
     *
     * @param message What is being done. Type: Int
     * @param failure What to say if it can't be. Type: Int
     * @param action The work. Type: suspend () -> Unit
     * @return Unit
     */
    private fun work(@StringRes message: Int, @StringRes failure: Int, action: suspend () -> Unit) {
        val waiting = MaterialAlertDialogBuilder(activity).setMessage(message).setCancelable(false).show()
        activity.lifecycleScope.launch {
            try {
                action()
            } catch (unreadable: UnreadableProgressException) {
                say(R.string.progress_failed_title, activity.getString(explanationOf(unreadable.reason)))
            } catch (notDone: IOException) {
                say(R.string.progress_failed_title, activity.getString(failure))
            } catch (noAccess: SecurityException) {
                say(R.string.progress_failed_title, activity.getString(failure))
            } finally {
                waiting.dismiss()
            }
        }
    }

    /**
     * @param action Reads or writes files; never beside another, even from a screen already left. Type: () -> T
     * @return What it gives. Type: T
     */
    private suspend fun <T> onDisk(action: () -> T): T = oneAtATime.withLock { withContext(Dispatchers.IO) { action() } }

    /**
     * @param title What happened. Type: Int
     * @param message More about it. Type: String
     * @return Unit
     */
    private fun say(@StringRes title: Int, message: String) {
        MaterialAlertDialogBuilder(activity).setTitle(title).setMessage(message).setPositiveButton(android.R.string.ok, null).show()
    }

    /**
     * @param summary Some progress. Type: ProgressSummary
     * @return Its songs and days, to recognise it by. Type: String
     */
    private fun contentsOf(summary: ProgressSummary): String = activity.getString(R.string.progress_contents, summary.songs, summary.daysPlayed)

    /**
     * @param reason Why a file was refused. Type: UnreadableProgressException.Reason
     * @return The words for it. Type: Int
     */
    @StringRes
    private fun explanationOf(reason: UnreadableProgressException.Reason): Int = when (reason) {
        UnreadableProgressException.Reason.NOT_PROGRESS -> R.string.progress_not_ours
        UnreadableProgressException.Reason.DAMAGED -> R.string.progress_damaged
        UnreadableProgressException.Reason.NEWER -> R.string.progress_newer
    }

    private companion object {
        const val FILE_TYPE = "application/zip"
        const val HOME_SCREEN = "com.example.wavefret.MainActivity"
        val oneAtATime = Mutex()
    }
}
