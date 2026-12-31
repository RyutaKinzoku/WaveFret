package com.example.wavefret.backup

import android.content.Context
import android.content.SharedPreferences
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Turns saved preferences into text and back, keeping each value's type:
 * a number saved as a Long must not come back as an Int. One value per
 * line: name, type and value.
 *
 * @param context Context used to open the preferences. Type: Context
 */
class PreferencesText(private val context: Context) {

    /**
     * @param name Preferences to write out. Type: String
     * @return Their values as text. Type: String
     */
    fun read(name: String): String = open(name).all.entries.joinToString("") { (key, value) ->
        val (type, text) = when (value) {
            is Boolean -> BOOLEAN to value.toString()
            is Int -> INT to value.toString()
            is Long -> LONG to value.toString()
            is Float -> FLOAT to value.toString()
            is Set<*> -> SET to value.joinToString(ITEM_SEPARATOR) { ITEM_START + encode(it.toString()) }
            else -> STRING to encode(value.toString())
        }
        listOf(encode(key), type, text).joinToString(FIELD_SEPARATOR) + "\n"
    }

    /**
     * @param text Text to check. Type: String
     * @return Unit
     * @throws IllegalArgumentException If [read] could not have written it.
     */
    fun check(text: String) = text.lineSequence().filter { it.isNotEmpty() }.forEach { valueOf(it) }

    /**
     * Replaces every value of the preferences.
     *
     * @param name Preferences to replace. Type: String
     * @param text Their new values, as [read] wrote them. Type: String
     * @return Unit
     * @throws IOException If the phone could not save them.
     */
    @Throws(IOException::class)
    fun replace(name: String, text: String) {
        val editor = open(name).edit().clear()
        text.lineSequence().filter { it.isNotEmpty() }.map(::valueOf).forEach { (key, value) -> editor.put(key, value) }
        if (!editor.commit()) throw IOException("Preferences $name were not saved")
    }

    /**
     * @param line One value as [read] wrote it. Type: String
     * @return Its name and the value in its own type. Type: Pair<String, Any>
     * @throws IllegalArgumentException If it is not one.
     */
    private fun valueOf(line: String): Pair<String, Any> {
        val fields = line.split(FIELD_SEPARATOR)
        require(fields.size == FIELD_COUNT) { "Not a preference: $line" }
        val (key, type, text) = fields
        return decode(key) to when (type) {
            BOOLEAN -> text.toBooleanStrict()
            INT -> text.toInt()
            LONG -> text.toLong()
            FLOAT -> text.toFloat()
            STRING -> decode(text)
            SET -> text.split(ITEM_SEPARATOR).filter { it.isNotEmpty() }.map { decode(it.removePrefix(ITEM_START)) }.toSet()
            else -> throw IllegalArgumentException("Unknown preference type $type")
        }
    }

    /**
     * @param key Name of the value. Type: String
     * @param value Value in its own type. Type: Any
     * @return Unit
     */
    private fun SharedPreferences.Editor.put(key: String, value: Any) {
        when (value) {
            is Boolean -> putBoolean(key, value)
            is Int -> putInt(key, value)
            is Long -> putLong(key, value)
            is Float -> putFloat(key, value)
            is Set<*> -> putStringSet(key, value.map { it.toString() }.toSet())
            else -> putString(key, value.toString())
        }
    }

    /**
     * @param name Preferences to open. Type: String
     * @return Them. Type: SharedPreferences
     */
    private fun open(name: String): SharedPreferences = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    /**
     * @param text Any text. Type: String
     * @return It without separators. Type: String
     */
    private fun encode(text: String): String = URLEncoder.encode(text, Charsets.UTF_8.name())

    /**
     * @param text Text from [encode]. Type: String
     * @return The original. Type: String
     */
    private fun decode(text: String): String = URLDecoder.decode(text, Charsets.UTF_8.name())

    private companion object {
        const val FIELD_SEPARATOR = "\t"
        const val FIELD_COUNT = 3
        const val ITEM_SEPARATOR = ","

        /** Lets a set hold empty text. */
        const val ITEM_START = "="
        const val BOOLEAN = "boolean"
        const val INT = "int"
        const val LONG = "long"
        const val FLOAT = "float"
        const val STRING = "string"
        const val SET = "set"
    }
}
