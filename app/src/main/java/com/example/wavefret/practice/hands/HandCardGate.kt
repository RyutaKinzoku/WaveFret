package com.example.wavefret.practice.hands

import android.app.Activity
import com.example.wavefret.common.player.ExperiencePreference

/**
 * Puts at most one hand card in front of a screen where the player plays.
 *
 * @param activity The screen. Type: Activity
 * @property hasOffered True once the screen had its chance, such as before the phone was turned. Type: Boolean
 */
class HandCardGate(private val activity: Activity, private var hasOffered: Boolean) {

    /**
     * The screen must not listen when this opens a card: a string touched
     * while reading would start something behind it.
     *
     * @param needs What is about to be played. Type: HandNeeds
     * @return Whether a card opened; the screen comes back once it is closed. Type: Boolean
     */
    fun open(needs: HandNeeds): Boolean {
        if (hasOffered) return false
        hasOffered = true
        if (ExperiencePreference(activity).experience.isExperienced) return false
        val card = HandCard.nextFor(needs, HandCardStore(activity).seen) ?: return false
        activity.startActivity(HandCardActivity.intentFor(activity, card))
        return true
    }
}
