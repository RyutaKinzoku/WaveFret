package com.example.wavefret.common.time

import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Real DateFormatter that writes dates the way the given language does.
 *
 * @param locale Language and region to write for. Type: Locale
 */
class SystemDateFormatter(locale: Locale) : DateFormatter {

    private val day = DateFormat.getDateInstance(DateFormat.MEDIUM, locale)
    private val time = SimpleDateFormat("HH:mm", locale)

    /**
     * @param epochMillis Timestamp to format, in epoch milliseconds. Type: Long
     * @return Formatted date/time string, e.g. "Jan 1, 2024 10:00". Type: String
     */
    override fun format(epochMillis: Long): String = Date(epochMillis).let { "${day.format(it)} ${time.format(it)}" }
}
