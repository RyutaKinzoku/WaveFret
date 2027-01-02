package com.example.wavefret.common.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.view.View
import androidx.core.net.toUri
import com.example.wavefret.R

/**
 * Opens a web page outside WaveFret, in the browser or the app that handles it.
 *
 * @receiver Screen it is opened from. Type: Activity
 * @param address Full address of the page. Type: String
 * @param rootView Where to say that nothing on the phone can open it. Type: View
 * @return Unit
 */
fun Activity.openWebPage(address: String, rootView: View) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, address.toUri()))
    } catch (nothingOpensWebPages: ActivityNotFoundException) {
        messageOn(rootView, R.string.no_browser).show()
    }
}
