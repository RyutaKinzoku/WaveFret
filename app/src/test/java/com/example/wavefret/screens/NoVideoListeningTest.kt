package com.example.wavefret.screens

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Looper
import android.view.View
import android.widget.EditText
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.wavefret.R
import com.example.wavefret.practice.SongLibraryActivity
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/** WaveFret never plays, hears or looks at someone else's video: searching for one opens YouTube itself. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class NoVideoListeningTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun theAppAsksForNothingItNoLongerUses() {
        val asked = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty().filter { it.startsWith("android.permission.") }.toSet()

        assertEquals(
            setOf("RECORD_AUDIO", "CAMERA", "INTERNET", "ACCESS_NETWORK_STATE", "POST_NOTIFICATIONS", "RECEIVE_BOOT_COMPLETED")
                .map { "android.permission.$it" }.toSet(),
            asked
        )
    }

    @Test
    fun searchingForABassCoverOpensYouTube() {
        ActivityScenario.launch<SongLibraryActivity>(Intent(context, SongLibraryActivity::class.java)).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<EditText>(R.id.songLibrarySearchEditText).setText("Blister in the Sun")
                shadowOf(Looper.getMainLooper()).idle()
                activity.findViewById<View>(R.id.songLibraryFindButton).performClick()
                shadowOf(Looper.getMainLooper()).idle()
                ShadowDialog.getLatestDialog().findViewById<View>(R.id.findSongYouTubeButton).performClick()
                shadowOf(Looper.getMainLooper()).idle()

                val opened = shadowOf(activity).nextStartedActivity
                assertEquals(Intent.ACTION_VIEW, opened.action)
                assertEquals("https://www.youtube.com/results?search_query=Blister+in+the+Sun+bass+cover", opened.dataString)
            }
        }
    }
}
