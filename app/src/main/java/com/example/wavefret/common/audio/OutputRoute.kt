package com.example.wavefret.common.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager

/**
 * How the player hears the phone. Each has its own delay, and only the
 * speaker can be heard by the microphone.
 */
enum class OutputRoute {
    SPEAKER,
    WIRED,
    WIRELESS;

    /** Name to remember it by. Type: String */
    val key: String get() = name.lowercase()

    companion object {
        // Older phones never report the newer types, so comparing against them is safe.
        @SuppressLint("InlinedApi")
        private val WIRED_TYPES = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_LINE_ANALOG
        )
        @SuppressLint("InlinedApi")
        private val WIRELESS_TYPES = setOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER)

        /**
         * @param context Any context. Type: Context
         * @return How the phone is playing sound now. Type: OutputRoute
         */
        fun current(context: Context): OutputRoute {
            val types = context.getSystemService(AudioManager::class.java).getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { it.type }
            return when {
                types.any { it in WIRELESS_TYPES } -> WIRELESS
                types.any { it in WIRED_TYPES } -> WIRED
                else -> SPEAKER
            }
        }
    }
}
