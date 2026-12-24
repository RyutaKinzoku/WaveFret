package com.example.wavefret.practice.progression

import com.example.wavefret.practice.songsearch.SongToLearn

/** Which songs the library shows. */
enum class SongSource {
    /** Built-in exercises and imported songs together. */
    ALL,

    /** Only songs the player added. */
    MY_SONGS,

    /** Only exercises shipped with the app. */
    BUILT_IN,

    /** Only the song path's songs not yet in the library. */
    TO_LEARN
}

/** How the library orders songs. */
enum class SongSortOrder {
    EASIEST_FIRST,
    HARDEST_FIRST,
    TITLE
}

/**
 * What the song library is currently showing: a source filter, a search
 * over titles and a sort order, defaulting to everything, easiest first.
 *
 * @property searchText Text a title must contain, ignoring case and surrounding spaces. Type: String
 * @property source Which songs to include. Type: SongSource
 * @property sortOrder How to order them. Type: SongSortOrder
 */
data class SongLibraryQuery(
    val searchText: String = "",
    val source: SongSource = SongSource.ALL,
    val sortOrder: SongSortOrder = SongSortOrder.EASIEST_FIRST
) {

    /**
     * @param libraryItems Every song in the library. Type: List<ExercisePickerItem>
     * @param shownTitle A stored title in the player's language. Type: (String) -> String
     * @return The songs matching this query, in its order. Type: List<ExercisePickerItem>
     */
    fun apply(libraryItems: List<ExercisePickerItem>, shownTitle: (String) -> String = { it }): List<ExercisePickerItem> {
        val normalizedSearchText = searchText.trim()
        val matchingItems = libraryItems.filter { libraryItem ->
            val isFromSource = when (source) {
                SongSource.ALL -> true
                SongSource.MY_SONGS -> libraryItem.isImported
                SongSource.BUILT_IN -> !libraryItem.isImported
                SongSource.TO_LEARN -> false
            }
            isFromSource && shownTitle(libraryItem.exercise.title).contains(normalizedSearchText, ignoreCase = true)
        }
        return when (sortOrder) {
            SongSortOrder.EASIEST_FIRST -> matchingItems.sortedBy { it.difficultyScore }
            SongSortOrder.HARDEST_FIRST -> matchingItems.sortedByDescending { it.difficultyScore }
            SongSortOrder.TITLE -> matchingItems.sortedBy { shownTitle(it.exercise.title).lowercase() }
        }
    }

    /**
     * Songs of the path still to learn: shown under All and To learn, in
     * teaching order, matching the search by title or artist, and left out
     * once a lesson with the same title is in the library.
     *
     * @param songsToLearn The song path. Type: List<SongToLearn>
     * @param libraryItems Every lesson in the library. Type: List<ExercisePickerItem>
     * @return The songs to list after the lessons. Type: List<SongToLearn>
     */
    fun songsToLearnShown(songsToLearn: List<SongToLearn>, libraryItems: List<ExercisePickerItem>): List<SongToLearn> {
        if (source != SongSource.ALL && source != SongSource.TO_LEARN) return emptyList()
        val savedTitles = libraryItems.map { titleKey(it.exercise.title) }.toSet()
        val normalizedSearchText = searchText.trim()
        return songsToLearn.filter { song ->
            titleKey(song.title) !in savedTitles &&
                (song.title.contains(normalizedSearchText, ignoreCase = true) || song.artist.contains(normalizedSearchText, ignoreCase = true))
        }
    }

    /**
     * @param title A song title. Type: String
     * @return The title for comparing: lower case, spaces trimmed and collapsed. Type: String
     */
    private fun titleKey(title: String): String = title.trim().lowercase().split(WHITESPACE).joinToString(" ")

    private companion object {
        val WHITESPACE = Regex("\\s+")
    }
}
