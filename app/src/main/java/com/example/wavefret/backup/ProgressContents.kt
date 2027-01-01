package com.example.wavefret.backup

/**
 * What a progress file holds, by the names the app's stores save under. A
 * test fails when a store is missing here, so a new one is either added or
 * left out on purpose.
 */
object ProgressContents {

    /** Results, played days, riffs being learned, minerals and the date being prepared for. Type: List<String> */
    val FILES = listOf("practice_results.tsv", "played_notes.tsv", "setlist.tsv", "jam_profile.properties", "gig.tsv")

    /** The player's own songs, and the audio they play along to. Type: List<String> */
    val FOLDERS = listOf("imported_tabs", "lesson_audio")

    /** Choices and small memories. Type: List<String> */
    val PREFERENCES = listOf("appearance", "player", "note_letters", "reading", "notation", "accompany", "tuning_check", "hand_cards", "neck")

    /**
     * Not moved: this phone's sound delay, the reminder (its alarm and permission belong to the phone),
     * a note shown for one day, and files made only to be sent. Type: List<String>
     */
    val LEFT_OUT = listOf("click_delay", "reminder", "sore_hands", "shared")
}
