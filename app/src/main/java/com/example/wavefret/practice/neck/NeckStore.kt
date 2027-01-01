package com.example.wavefret.practice.neck

import android.content.Context
import androidx.core.content.edit
import com.example.wavefret.practice.TabNote

/**
 * Remembers what the player knows of the neck.
 *
 * @param context Any context. Type: Context
 */
class NeckStore(context: Context) {

    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    /** @return Every place shown so far; what can't be read is left out. Type: Map<TabNote, PlaceMemory> */
    fun load(): Map<TabNote, PlaceMemory> = NeckLevel.entries.flatMap { it.places }.mapNotNull { place ->
        val fields = (preferences.all[keyOf(place)] as? String)?.split(SEPARATOR)?.takeIf { it.size == FIELD_COUNT } ?: return@mapNotNull null
        val found = fields[0].toIntOrNull() ?: return@mapNotNull null
        val named = fields[1].toIntOrNull() ?: return@mapNotNull null
        place to PlaceMemory(found, named, fields[2].toBoolean())
    }.toMap()

    /**
     * @param memory What the player knows. Type: Map<TabNote, PlaceMemory>
     * @return Unit
     */
    fun save(memory: Map<TabNote, PlaceMemory>) = preferences.edit {
        memory.forEach { (place, known) -> putString(keyOf(place), listOf(known.found, known.named, known.isWeak).joinToString(SEPARATOR)) }
    }

    /**
     * @param place A place. Type: TabNote
     * @return What it is saved under. Type: String
     */
    private fun keyOf(place: TabNote): String = "place_${place.stringIndex}_${place.fret}"

    companion object {
        /** Type: String */
        const val PREFERENCES_NAME = "neck"
        private const val SEPARATOR = ","
        private const val FIELD_COUNT = 3
    }
}
