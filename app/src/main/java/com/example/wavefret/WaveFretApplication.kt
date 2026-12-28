package com.example.wavefret

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.example.wavefret.common.appearance.AppearancePreferencesStore
import com.example.wavefret.common.appearance.applyThemeMode
import com.example.wavefret.practice.reminder.TodayWidget

/**
 * Applies the player's chosen theme before the first screen is drawn, and
 * keeps the home screen widget up to date with every screen left.
 *
 * Android framework glue, verified on-device.
 */
class WaveFretApplication : Application() {

    /**
     * @return Unit
     */
    override fun onCreate() {
        super.onCreate()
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
}
