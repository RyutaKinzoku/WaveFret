package com.example.wavefret.common.ui

import android.view.View
import androidx.annotation.StringRes
import com.google.android.material.snackbar.BaseTransientBottomBar
import com.google.android.material.snackbar.Snackbar

/** More lines than any message needs, also with the largest text on a small phone. */
private const val MOST_LINES = 12

/** Reading time of each character, for someone reading slowly. */
private const val MILLIS_PER_CHARACTER = 70

/** Shortest time on screen, as long as Material's own long messages. */
private const val SHORTEST_MILLIS = 2_750

/**
 * Prepares a message at the bottom of the screen that shows every word and
 * stays long enough to read it. Android cuts a toast, and Material a plain
 * snackbar, after two lines.
 *
 * @param view Any view in the screen's layout. Type: View
 * @param text What to say. Type: CharSequence
 * @return The message, to show as it is or with an action. Type: Snackbar
 */
fun messageOn(view: View, text: CharSequence): Snackbar =
    Snackbar.make(view, text, BaseTransientBottomBar.LENGTH_LONG)
        .setTextMaxLines(MOST_LINES)
        .setDuration(maxOf(SHORTEST_MILLIS, text.length * MILLIS_PER_CHARACTER))

/**
 * @param view Any view in the screen's layout. Type: View
 * @param textResource What to say. Type: Int
 * @return The message, to show as it is or with an action. Type: Snackbar
 */
fun messageOn(view: View, @StringRes textResource: Int): Snackbar = messageOn(view, view.resources.getText(textResource))
