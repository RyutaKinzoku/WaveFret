package com.example.wavefret.practice

import android.content.Context
import androidx.core.content.edit
import com.example.wavefret.R
import com.google.android.material.button.MaterialButton

/**
 * Remembers whether the player reads lessons as tab or as notes on a staff.
 *
 * Thin SharedPreferences wrapper, shared by every screen that shows a lesson.
 *
 * @param context Context used to open the preferences. Type: Context
 */
class NotationPreference(context: Context) {

    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    /** Whether lessons are shown on a staff; tab until the player changes it. Type: Boolean */
    var showsStaff: Boolean
        get() = preferences.getBoolean(SHOWS_STAFF_KEY, false)
        set(value) = preferences.edit { putBoolean(SHOWS_STAFF_KEY, value) }

    companion object {
        private const val PREFERENCES_NAME = "notation"
        private const val SHOWS_STAFF_KEY = "shows_staff"

        /**
         * Makes a button switch a lesson between tab and staff. Only the
         * drawing changes, so it can be used while playing.
         *
         * @param button Names the other way of writing it. Type: MaterialButton
         * @param tabStaffView Shows the lesson. Type: TabStaffView
         * @param onChanged Called after each switch. Type: () -> Unit
         * @return Unit
         */
        fun bindSwitch(button: MaterialButton, tabStaffView: TabStaffView, onChanged: () -> Unit = {}) {
            val preference = NotationPreference(button.context)

            /** Shows the lesson as chosen, and on the button what a tap would give. */
            fun show() {
                tabStaffView.showsStaff = preference.showsStaff
                button.setText(if (preference.showsStaff) R.string.notation_show_tab else R.string.notation_show_staff)
            }
            button.setOnClickListener {
                preference.showsStaff = !preference.showsStaff
                show()
                onChanged()
            }
            show()
        }
    }
}
