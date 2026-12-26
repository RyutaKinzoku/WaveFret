package com.example.wavefret.screens

import android.Manifest
import android.app.Application
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAudioRecord

/** A microphone in a silent room. Robolectric's own delivers sound endlessly fast, which no phone does. */
internal object QuietMicrophone {

    private const val SAMPLES_PER_MILLISECOND = 44

    private val silence = object : ShadowAudioRecord.AudioRecordSource {
        override fun readInShortArray(audioData: ShortArray, offsetInShorts: Int, sizeInShorts: Int, isBlocking: Boolean): Int {
            Thread.sleep((sizeInShorts / SAMPLES_PER_MILLISECOND).toLong())
            return sizeInShorts
        }
    }

    /**
     * Lets the app use this microphone.
     *
     * @param application The app under test. Type: Application
     * @return Unit
     */
    fun allowIn(application: Application) {
        ShadowAudioRecord.setSourceProvider { silence }
        shadowOf(application).grantPermissions(Manifest.permission.RECORD_AUDIO)
    }
}
