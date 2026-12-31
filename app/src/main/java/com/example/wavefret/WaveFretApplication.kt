package com.example.wavefret

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import android.util.Log
import com.example.wavefret.backup.ProgressBackup
import com.example.wavefret.common.appearance.AppearancePreferencesStore
import com.example.wavefret.common.appearance.applyThemeMode
import com.example.wavefret.common.storage.ExternalAppStorageDirectoryProvider
import com.example.wavefret.practice.reminder.TodayWidget
import java.io.IOException

/**
 * Undoes a restore the phone interrupted, applies the player's chosen theme before the first screen is drawn, and
 * keeps the home screen widget up to date with every screen left.
 *
 * Android framework glue, verified on-device.
 */
open class WaveFretApplication : Application() {

    /**
     * @return Unit
     */
    override fun onCreate() {
        super.onCreate()
        undoUnfinishedRestore(this)
        applyThemeMode(AppearancePreferencesStore(this).themeMode)
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit

            /** Whatever was played, tuned or changed on the screen is saved by now. */
            override fun onActivityStopped(activity: Activity) = TodayWidget.refresh(this@WaveFretApplication)
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    companion object {

        /**
         * Puts the old progress back if the phone died during a restore, before anything reads it.
         *
         * @param context Any context. Type: Context
         * @return Unit
         */
        fun undoUnfinishedRestore(context: Context) {
            try {
                ProgressBackup(context, ExternalAppStorageDirectoryProvider(context)).recover()
            } catch (stillBusy: IOException) {
                Log.w("WaveFret", "The interrupted restore will be undone at the next start", stillBusy)
            }
        }
    }
}
