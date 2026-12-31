package com.example.wavefret.practice.hands

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.example.wavefret.R
import com.example.wavefret.practice.FingerNumbers
import com.example.wavefret.practice.TabNote

/**
 * What a piece asks of the hands.
 *
 * @property isFretted Whether a string is pressed. Type: Boolean
 * @property hasFingers Whether the tab suggests fingers. Type: Boolean
 * @property usesSeveralStrings Whether other strings have to be kept quiet. Type: Boolean
 */
data class HandNeeds(val isFretted: Boolean, val hasFingers: Boolean, val usesSeveralStrings: Boolean) {

    companion object {
        /** The jam is played on frets and several strings, without a tab. Type: HandNeeds */
        val OF_THE_JAM = HandNeeds(isFretted = true, hasFingers = false, usesSeveralStrings = true)

        /**
         * @param notes Notes of a piece. Type: List<TabNote>
         * @return What they ask of the hands. Type: HandNeeds
         */
        fun of(notes: List<TabNote>): HandNeeds {
            val tones = notes.flatMap { it.allTones }
            return HandNeeds(
                isFretted = tones.any { it.fret > 0 },
                hasFingers = FingerNumbers.of(notes).any { it != null },
                usesSeveralStrings = tones.distinctBy { it.stringIndex }.size > 1
            )
        }
    }
}

/**
 * One thing about the hands, which the app can't hear and so can only show.
 * They are in the order they are taught.
 *
 * @property picture What it looks like. Type: Int
 * @property title Its name. Type: Int
 * @property body What to do. Type: Int
 * @property reminder The same in a few words, for later. Type: Int
 * @property caption What the picture shows, where that isn't plain, or null. Type: Int?
 * @property isNeeded Whether a piece calls for it. Type: (HandNeeds) -> Boolean
 */
enum class HandCard(
    @param:DrawableRes val picture: Int, @param:StringRes val title: Int, @param:StringRes val body: Int, @param:StringRes val reminder: Int,
    @param:StringRes val caption: Int?, private val isNeeded: (HandNeeds) -> Boolean
) {
    HOLD(R.drawable.hand_hold, R.string.hand_hold_title, R.string.hand_hold_body, R.string.hand_hold_reminder, null, { true }),
    PLUCK(R.drawable.hand_pluck, R.string.hand_pluck_title, R.string.hand_pluck_body, R.string.hand_pluck_reminder, R.string.hand_strings_caption, { true }),
    FRET(R.drawable.hand_fret, R.string.hand_fret_title, R.string.hand_fret_body, R.string.hand_fret_reminder, R.string.hand_fret_caption, { it.isFretted }),
    FINGERS(R.drawable.hand_fingers, R.string.hand_fingers_title, R.string.hand_fingers_body, R.string.hand_fingers_reminder, null, { it.hasFingers }),
    MUTE(R.drawable.hand_mute, R.string.hand_mute_title, R.string.hand_mute_body, R.string.hand_mute_reminder, R.string.hand_strings_caption, { it.usesSeveralStrings });

    companion object {

        /**
         * @param needs What is about to be played. Type: HandNeeds
         * @param seen Cards already shown. Type: Set<HandCard>
         * @return The card to show before it, or null for none. Type: HandCard?
         */
        fun nextFor(needs: HandNeeds, seen: Set<HandCard>): HandCard? = entries.firstOrNull { it !in seen && it.isNeeded(needs) }

        /**
         * @param today Local day number. Type: Long
         * @param needs What is about to be played. Type: HandNeeds
         * @param seen Cards already shown. Type: Set<HandCard>
         * @return The one to be reminded of today, or null before any. Type: HandCard?
         */
        fun reminderOn(today: Long, needs: HandNeeds, seen: Set<HandCard>): HandCard? =
            entries.filter { it in seen && it.isNeeded(needs) }.let { it.getOrNull(today.mod(it.size.coerceAtLeast(1))) }
    }
}
